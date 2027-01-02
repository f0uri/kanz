/**
 * Kanz relay Worker.
 *
 * The app never holds a storage credential. It authenticates with a Google ID token,
 * this Worker verifies that token and talks to Telegram with a bot token that exists
 * only in Worker secrets. Everything it stores is already ciphertext from the phone.
 *
 * KV layout (all values are opaque blobs unless noted):
 *   key:<sub>        wrapped master key (passphrase wrapper and recovery wrapper)
 *   index_v2:<sub>   { version, value } - the encrypted library index and the counter beside it
 *   index:<sub>      the encrypted index as written before the counter existed (read, never written)
 *   meta:<sub>       { chatId, createdAt }
 *   link:<code>      { sub, expiresAt } while a Telegram link is pending
 *
 * The index counter is what keeps two phones on one account from overwriting each other: a
 * write states the version it was built on and is refused when the stored version moved on.
 */

export interface Env {
  VAULT: DurableObjectNamespace;
  GOOGLE_CLIENT_ID: string;
  TELEGRAM_BOT_TOKEN: string;
  TELEGRAM_WEBHOOK_SECRET: string;
}

const MAX_CHUNK_BYTES = 16 * 1024 * 1024;
const MAX_INDEX_BYTES = 20 * 1024 * 1024;
const INDEX_KEY = "index_v2";
const LEGACY_INDEX_KEY = "index";
const INDEX_VERSION_HEADER = "x-kanz-index-version";
const TOKENINFO = "https://oauth2.googleapis.com/tokeninfo?id_token=";
const TG = "https://api.telegram.org/bot";

type Authed = { sub: string };

function json(body: unknown, status = 200, extraHeaders: Record<string, string> = {}): Response {
  return new Response(JSON.stringify(body), {
    status,
    headers: { "content-type": "application/json; charset=utf-8", "cache-control": "no-store", ...extraHeaders },
  });
}

async function authenticate(req: Request, env: Env): Promise<Authed | Response> {
  if (!env.GOOGLE_CLIENT_ID) return json({ error: "worker_misconfigured" }, 500);
  const header = req.headers.get("authorization") ?? "";
  const token = header.startsWith("Bearer ") ? header.slice(7) : "";
  if (!token) return json({ error: "missing_token" }, 401);
  const res = await fetch(TOKENINFO + encodeURIComponent(token));
  if (!res.ok) return json({ error: "invalid_token" }, 401);
  const claims = (await res.json()) as { aud?: string; sub?: string; exp?: string };
  if (claims.aud !== env.GOOGLE_CLIENT_ID) return json({ error: "wrong_audience" }, 401);
  if (!claims.sub) return json({ error: "invalid_token" }, 401);
  const expires = Number(claims.exp ?? "0");
  if (!Number.isFinite(expires) || expires * 1000 < Date.now()) return json({ error: "expired_token" }, 401);
  return { sub: claims.sub };
}

type TelegramPayload = {
  ok: boolean;
  result?: unknown;
  description?: string;
  error_code?: number;
  parameters?: { retry_after?: number };
};

/** The Bot API asks for no more than one message per second in a single chat. */
const FLOOD_RETRIES = 2;
/** Longer than this and the app's request would time out before the retry could land. */
const MAX_FLOOD_WAIT_SECONDS = 25;

function sleep(ms: number): Promise<void> {
  return new Promise((resolve) => setTimeout(resolve, ms));
}

/**
 * Calls a Bot API method, sitting out flood control.
 *
 * A 429 carries the wait in parameters.retry_after (ResponseParameters: "the number of seconds
 * left to wait before the request can be repeated"). Without this, one document too many broke
 * the whole upload: the chunks already sent stayed in Telegram and the photo never reached the
 * index. A window longer than the client will wait is reported instead of slept through.
 */
export async function telegram(env: Env, method: string, body: FormData | Record<string, unknown>): Promise<any> {
  for (let attempt = 0; ; attempt++) {
    const res = await fetch(`${TG}${env.TELEGRAM_BOT_TOKEN}/${method}`, {
      method: "POST",
      body: body instanceof FormData ? body : JSON.stringify(body),
      headers: body instanceof FormData ? undefined : { "content-type": "application/json" },
    });
    const payload = (await res.json()) as TelegramPayload;
    if (payload.ok) return payload.result;

    const flooded = payload.error_code === 429 || res.status === 429;
    const retryAfter = payload.parameters?.retry_after;
    if (flooded && attempt < FLOOD_RETRIES) {
      if (typeof retryAfter !== "number" || !Number.isFinite(retryAfter) || retryAfter > MAX_FLOOD_WAIT_SECONDS) {
        throw new Error(`telegram_${method}_flood_wait: ${retryAfter ?? "unknown"}s`);
      }
      await sleep(Math.max(retryAfter, 1) * 1000);
      continue;
    }
    throw new Error(`telegram_${method}_failed: ${payload.description ?? res.status}`);
  }
}

type VaultOp =
  | { op: "get"; key: string }
  | { op: "put"; key: string; value: string }
  | { op: "indexGet" }
  | { op: "indexPut"; value: string; expectedVersion: number }
  | { op: "linkCreate"; code: string; sub: string; expiresAt: number }
  | { op: "linkResolve"; code: string; chatId: number };

type IndexState = { version: number; value: string | null };
type IndexEnvelope = { version: number; value: string };
type IndexWrite = { conflict: boolean; version: number };

function vaultStub(env: Env, sub: string): DurableObjectStub {
  return env.VAULT.get(env.VAULT.idFromName(sub));
}

async function vaultCall(env: Env, sub: string, op: VaultOp): Promise<Response> {
  return vaultStub(env, sub).fetch("https://vault.internal/op", {
    method: "POST",
    body: JSON.stringify(op),
  });
}

async function vaultGet(env: Env, sub: string, key: string): Promise<Response> {
  return vaultCall(env, sub, { op: "get", key });
}

async function vaultPut(env: Env, sub: string, key: string, value: string): Promise<void> {
  const res = await vaultCall(env, sub, { op: "put", key, value });
  if (!res.ok) throw new Error("vault_put_failed");
}

async function vaultIndexGet(env: Env, sub: string): Promise<IndexState> {
  const res = await vaultCall(env, sub, { op: "indexGet" });
  if (!res.ok) throw new Error("vault_index_get_failed");
  return (await res.json()) as IndexState;
}

async function vaultIndexPut(env: Env, sub: string, value: string, expectedVersion: number): Promise<IndexWrite> {
  const res = await vaultCall(env, sub, { op: "indexPut", value, expectedVersion });
  if (res.status !== 409 && !res.ok) throw new Error("vault_index_put_failed");
  return (await res.json()) as IndexWrite;
}

async function chatFor(env: Env, sub: string): Promise<number | null> {
  const res = await vaultGet(env, sub, "meta");
  if (res.status === 404) return null;
  const meta = (await res.json()) as { chatId?: number };
  return meta.chatId ?? null;
}

function randomCode(): string {
  const digits = new Uint32Array(1);
  crypto.getRandomValues(digits);
  return String(100000 + (digits[0]! % 900000));
}


function toBase64(bytes: ArrayBuffer): string {
  const view = new Uint8Array(bytes);
  let binary = "";
  const step = 0x8000;
  for (let index = 0; index < view.length; index += step) {
    binary += String.fromCharCode(...view.subarray(index, index + step));
  }
  return btoa(binary);
}

function fromBase64(value: string): Uint8Array {
  const binary = atob(value);
  const bytes = new Uint8Array(binary.length);
  for (let index = 0; index < binary.length; index++) bytes[index] = binary.charCodeAt(index);
  return bytes;
}

async function resolveLink(env: Env, code: string, chatId: number): Promise<boolean> {
  const index = await env.VAULT.get(env.VAULT.idFromName("link-index")).fetch("https://vault.internal/op", {
    method: "POST",
    body: JSON.stringify({ op: "linkResolve", code, chatId } satisfies VaultOp),
  });
  if (!index.ok) return false;
  const resolved = (await index.json()) as { sub?: string };
  if (!resolved.sub) return false;
  await vaultPut(env, resolved.sub, "meta", JSON.stringify({ chatId, createdAt: Date.now() }));
  return true;
}

/**
 * One Durable Object per Google account holds that account's small state: the wrapped
 * master key, the encrypted index, the Telegram chat binding, and pending link codes.
 * SQLite-backed, so it needs no KV namespace and no extra provisioning.
 */
export class VaultStore {
  private readonly sql: SqlStorage;

  constructor(state: DurableObjectState, _env: Env) {
    this.sql = state.storage.sql;
    this.sql.exec(`CREATE TABLE IF NOT EXISTS kv (k TEXT PRIMARY KEY, v TEXT NOT NULL, updated_at INTEGER NOT NULL)`);
    this.sql.exec(`CREATE TABLE IF NOT EXISTS links (code TEXT PRIMARY KEY, sub TEXT NOT NULL, expires_at INTEGER NOT NULL)`);
  }

  /** The index and its counter as stored, counting a pre-counter index as version 1. */
  private indexState(): IndexState {
    for (const row of this.sql.exec<{ v: string }>("SELECT v FROM kv WHERE k = ?", INDEX_KEY)) {
      try {
        const envelope = JSON.parse(row.v) as IndexEnvelope;
        if (typeof envelope.version === "number" && typeof envelope.value === "string") {
          return { version: envelope.version, value: envelope.value };
        }
      } catch {
        // Not an envelope, so fall through and treat what is stored as a legacy blob.
      }
    }
    for (const row of this.sql.exec<{ v: string }>("SELECT v FROM kv WHERE k = ?", LEGACY_INDEX_KEY)) {
      return { version: 1, value: row.v };
    }
    return { version: 0, value: null };
  }

  async fetch(req: Request): Promise<Response> {
    const op = (await req.json()) as VaultOp;
    if (op.op === "indexGet") {
      return json(this.indexState() satisfies IndexState);
    }
    if (op.op === "indexPut") {
      const current = this.indexState();
      if (op.expectedVersion !== current.version) {
        return json({ conflict: true, version: current.version } satisfies IndexWrite, 409);
      }
      const next = current.version + 1;
      const envelope: IndexEnvelope = { version: next, value: op.value };
      this.sql.exec("INSERT OR REPLACE INTO kv (k, v, updated_at) VALUES (?, ?, ?)", INDEX_KEY, JSON.stringify(envelope), Date.now());
      this.sql.exec("DELETE FROM kv WHERE k = ?", LEGACY_INDEX_KEY);
      return json({ conflict: false, version: next } satisfies IndexWrite);
    }
    if (op.op === "get") {
      for (const row of this.sql.exec<{ v: string }>("SELECT v FROM kv WHERE k = ?", op.key)) {
        return new Response(row.v, { headers: { "content-type": "text/plain" } });
      }
      return new Response("missing", { status: 404 });
    }
    if (op.op === "put") {
      this.sql.exec("INSERT OR REPLACE INTO kv (k, v, updated_at) VALUES (?, ?, ?)", op.key, op.value, Date.now());
      return json({ ok: true });
    }
    if (op.op === "linkCreate") {
      this.sql.exec("DELETE FROM links WHERE expires_at < ?", Date.now());
      this.sql.exec("INSERT OR REPLACE INTO links (code, sub, expires_at) VALUES (?, ?, ?)", op.code, op.sub, op.expiresAt);
      return json({ ok: true });
    }
    if (op.op === "linkResolve") {
      for (const row of this.sql.exec<{ sub: string; expires_at: number }>(
        "SELECT sub, expires_at FROM links WHERE code = ?",
        op.code,
      )) {
        if (row.expires_at < Date.now()) return json({ sub: null });
        this.sql.exec("DELETE FROM links WHERE code = ?", op.code);
        return json({ sub: row.sub });
      }
      return json({ sub: null });
    }
    return json({ error: "unknown_op" }, 400);
  }
}

export default {
  async fetch(req: Request, env: Env): Promise<Response> {
    const url = new URL(req.url);
    const path = url.pathname;

    if (path === "/health") return json({ ok: true });

    if (path === "/v1/telegram/webhook" && req.method === "POST") {
      if (req.headers.get("x-telegram-bot-api-secret-token") !== env.TELEGRAM_WEBHOOK_SECRET) {
        return json({ error: "forbidden" }, 403);
      }
      const update = (await req.json()) as { message?: { chat?: { id?: number }; text?: string } };
      const chatId = update.message?.chat?.id;
      const text = update.message?.text ?? "";
      const match = /^\/start\s+(\d{6})$/.exec(text.trim());
      if (chatId && match) {
        const code = match[1]!;
        const linked = await resolveLink(env, code, chatId);
        await telegram(env, "sendMessage", {
          chat_id: chatId,
          text: linked ? "خزنة مربوطة. تقدر ترجع للتطبيق." : "الرمز ماشي صالح ولا فات وقتو.",
        });
        return json({ ok: true });
      }
      return json({ ok: true });
    }

    const authed = await authenticate(req, env);
    if (authed instanceof Response) return authed;
    const sub = authed.sub;

    if (path === "/v1/link/start" && req.method === "POST") {
      const code = randomCode();
      const res = await env.VAULT.get(env.VAULT.idFromName("link-index")).fetch("https://vault.internal/op", {
        method: "POST",
        body: JSON.stringify({ op: "linkCreate", code, sub, expiresAt: Date.now() + 10 * 60 * 1000 } satisfies VaultOp),
      });
      if (!res.ok) return json({ error: "link_create_failed" }, 500);
      return json({ code, botHint: "send /start " + code });
    }

    if (path === "/v1/link/status" && req.method === "GET") {
      return json({ linked: (await chatFor(env, sub)) !== null });
    }

    if (path === "/v1/key") {
      if (req.method === "GET") {
        const res = await vaultGet(env, sub, "key");
        if (res.status === 404) return json({ error: "no_key" }, 404);
        const bytes = fromBase64(await res.text());
        return new Response(bytes, { headers: { "content-type": "application/octet-stream", "cache-control": "no-store" } });
      }
      if (req.method === "PUT") {
        const body = await req.arrayBuffer();
        if (body.byteLength === 0 || body.byteLength > 64 * 1024) return json({ error: "bad_key_blob" }, 400);
        await vaultPut(env, sub, "key", toBase64(body));
        return json({ ok: true, bytes: body.byteLength });
      }
    }

    if (path === "/v1/index") {
      if (req.method === "GET") {
        const state = await vaultIndexGet(env, sub);
        if (state.value === null) {
          return json(
            { error: "no_index", version: state.version },
            404,
            { [INDEX_VERSION_HEADER]: String(state.version) },
          );
        }
        return new Response(fromBase64(state.value), {
          headers: {
            "content-type": "application/octet-stream",
            "cache-control": "no-store",
            [INDEX_VERSION_HEADER]: String(state.version),
          },
        });
      }
      if (req.method === "PUT") {
        const rawVersion = req.headers.get(INDEX_VERSION_HEADER);
        if (rawVersion === null || !/^\d+$/.test(rawVersion.trim())) {
          return json({ error: "missing_index_version" }, 400);
        }
        const expectedVersion = Number(rawVersion.trim());
        if (!Number.isSafeInteger(expectedVersion)) return json({ error: "bad_index_version" }, 400);
        const body = await req.arrayBuffer();
        if (body.byteLength === 0 || body.byteLength > MAX_INDEX_BYTES) return json({ error: "bad_index_blob" }, 400);
        const written = await vaultIndexPut(env, sub, toBase64(body), expectedVersion);
        if (written.conflict) {
          return json(
            { error: "index_conflict", version: written.version },
            409,
            { [INDEX_VERSION_HEADER]: String(written.version) },
          );
        }
        return json(
          { ok: true, version: written.version, bytes: body.byteLength },
          200,
          { [INDEX_VERSION_HEADER]: String(written.version) },
        );
      }
    }

    if (path === "/v1/chunk" && req.method === "POST") {
      const chatId = await chatFor(env, sub);
      if (chatId === null) return json({ error: "telegram_not_linked" }, 409);
      const form = await req.formData();
      const fileId = String(form.get("fileId") ?? "");
      const chunkIndex = String(form.get("chunkIndex") ?? "");
      // workers-types declares FormData.get as string|null only; a file part arrives as a File at runtime.
      const blob: unknown = form.get("blob");
      if (!fileId || !chunkIndex || !(blob instanceof File)) return json({ error: "bad_request" }, 400);
      if (blob.size === 0 || blob.size > MAX_CHUNK_BYTES) return json({ error: "bad_chunk_size" }, 400);
      const outbound = new FormData();
      outbound.set("chat_id", String(chatId));
      outbound.set("disable_notification", "true");
      outbound.set("document", blob, `${fileId}.${chunkIndex}.bin`);
      const sent = await telegram(env, "sendDocument", outbound);
      return json({ telegramFileId: sent.document.file_id, bytes: blob.size });
    }

    if (path === "/v1/chunk" && req.method === "GET") {
      const telegramFileId = url.searchParams.get("file");
      if (!telegramFileId) return json({ error: "bad_request" }, 400);
      const file = (await telegram(env, "getFile", { file_id: telegramFileId })) as { file_path?: string };
      if (!file.file_path) return json({ error: "telegram_no_file_path" }, 502);
      const download = await fetch(`https://api.telegram.org/file/bot${env.TELEGRAM_BOT_TOKEN}/${file.file_path}`);
      if (!download.ok) return json({ error: "telegram_download_failed" }, 502);
      return new Response(download.body, {
        headers: { "content-type": "application/octet-stream", "cache-control": "no-store" },
      });
    }

    return json({ error: "not_found" }, 404);
  },
};
