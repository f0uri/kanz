/**
 * Kanz relay Worker.
 *
 * The app never holds a storage credential. It authenticates with a Google ID token,
 * this Worker verifies that token and talks to Telegram with a bot token that exists
 * only in Worker secrets. Everything it stores is already ciphertext from the phone.
 *
 * KV layout (all values are opaque blobs unless noted):
 *   key:<sub>        wrapped master key (passphrase wrapper and recovery wrapper)
 *   index:<sub>      encrypted library index
 *   meta:<sub>       { chatId, createdAt }
 *   link:<code>      { sub, expiresAt } while a Telegram link is pending
 */

export interface Env {
  KANZ_KV: KVNamespace;
  GOOGLE_CLIENT_ID: string;
  TELEGRAM_BOT_TOKEN: string;
  TELEGRAM_WEBHOOK_SECRET: string;
}

const MAX_CHUNK_BYTES = 16 * 1024 * 1024;
const TOKENINFO = "https://oauth2.googleapis.com/tokeninfo?id_token=";
const TG = "https://api.telegram.org/bot";

type Authed = { sub: string };

function json(body: unknown, status = 200): Response {
  return new Response(JSON.stringify(body), {
    status,
    headers: { "content-type": "application/json; charset=utf-8", "cache-control": "no-store" },
  });
}

async function authenticate(req: Request, env: Env): Promise<Authed | Response> {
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

async function telegram(env: Env, method: string, body: FormData | Record<string, unknown>): Promise<any> {
  const res = await fetch(`${TG}${env.TELEGRAM_BOT_TOKEN}/${method}`, {
    method: "POST",
    body: body instanceof FormData ? body : JSON.stringify(body),
    headers: body instanceof FormData ? undefined : { "content-type": "application/json" },
  });
  const payload = (await res.json()) as { ok: boolean; result?: unknown; description?: string };
  if (!payload.ok) throw new Error(`telegram_${method}_failed: ${payload.description ?? res.status}`);
  return payload.result;
}

async function chatFor(env: Env, sub: string): Promise<number | null> {
  const raw = await env.KANZ_KV.get(`meta:${sub}`);
  if (!raw) return null;
  const meta = JSON.parse(raw) as { chatId?: number };
  return meta.chatId ?? null;
}

function randomCode(): string {
  const digits = new Uint32Array(1);
  crypto.getRandomValues(digits);
  return String(100000 + (digits[0]! % 900000));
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
        const pendingRaw = await env.KANZ_KV.get(`link:${code}`);
        if (pendingRaw) {
          const pending = JSON.parse(pendingRaw) as { sub: string; expiresAt: number };
          if (pending.expiresAt > Date.now()) {
            await env.KANZ_KV.put(`meta:${pending.sub}`, JSON.stringify({ chatId, createdAt: Date.now() }));
            await env.KANZ_KV.delete(`link:${code}`);
            await telegram(env, "sendMessage", {
              chat_id: chatId,
              text: "خزنة مربوطة. تقدر ترجع للتطبيق.",
            });
            return json({ ok: true });
          }
        }
        await telegram(env, "sendMessage", { chat_id: chatId, text: "الرمز ماشي صالح ولا فات وقتو." });
        return json({ ok: true });
      }
      return json({ ok: true });
    }

    const authed = await authenticate(req, env);
    if (authed instanceof Response) return authed;
    const sub = authed.sub;

    if (path === "/v1/link/start" && req.method === "POST") {
      const code = randomCode();
      await env.KANZ_KV.put(`link:${code}`, JSON.stringify({ sub, expiresAt: Date.now() + 10 * 60 * 1000 }), {
        expirationTtl: 600,
      });
      return json({ code, botHint: "send /start " + code });
    }

    if (path === "/v1/link/status" && req.method === "GET") {
      return json({ linked: (await chatFor(env, sub)) !== null });
    }

    if (path === "/v1/key") {
      if (req.method === "GET") {
        const blob = await env.KANZ_KV.get(`key:${sub}`);
        if (!blob) return json({ error: "no_key" }, 404);
        return new Response(blob, { headers: { "content-type": "application/octet-stream", "cache-control": "no-store" } });
      }
      if (req.method === "PUT") {
        const body = await req.arrayBuffer();
        if (body.byteLength === 0 || body.byteLength > 64 * 1024) return json({ error: "bad_key_blob" }, 400);
        await env.KANZ_KV.put(`key:${sub}`, body);
        return json({ ok: true, bytes: body.byteLength });
      }
    }

    if (path === "/v1/index") {
      if (req.method === "GET") {
        const blob = await env.KANZ_KV.get(`index:${sub}`);
        if (!blob) return json({ error: "no_index" }, 404);
        return new Response(blob, { headers: { "content-type": "application/octet-stream", "cache-control": "no-store" } });
      }
      if (req.method === "PUT") {
        const body = await req.arrayBuffer();
        if (body.byteLength === 0 || body.byteLength > 20 * 1024 * 1024) return json({ error: "bad_index_blob" }, 400);
        await env.KANZ_KV.put(`index:${sub}`, body);
        return json({ ok: true, bytes: body.byteLength });
      }
    }

    if (path === "/v1/chunk" && req.method === "POST") {
      const chatId = await chatFor(env, sub);
      if (chatId === null) return json({ error: "telegram_not_linked" }, 409);
      const form = await req.formData();
      const fileId = String(form.get("fileId") ?? "");
      const chunkIndex = String(form.get("chunkIndex") ?? "");
      const blob = form.get("blob");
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
