import { afterEach, describe, expect, it, vi } from "vitest";
import { telegram, type Env } from "../src/index";

const env = { TELEGRAM_BOT_TOKEN: "test-token" } as unknown as Env;

type Stub = { status: number; body: unknown };

function stubFetch(responses: Stub[]): string[] {
  const calls: string[] = [];
  vi.stubGlobal(
    "fetch",
    vi.fn(async (input: RequestInfo | URL) => {
      calls.push(String(input));
      const next = responses.shift();
      if (!next) throw new Error("no stubbed response left");
      return new Response(JSON.stringify(next.body), { status: next.status });
    }),
  );
  return calls;
}

afterEach(() => {
  vi.useRealTimers();
  vi.unstubAllGlobals();
});

describe("telegram flood control", () => {
  it("waits the retry_after seconds and repeats the same call", async () => {
    vi.useFakeTimers();
    const calls = stubFetch([
      {
        status: 429,
        body: {
          ok: false,
          error_code: 429,
          description: "Too Many Requests: retry after 3",
          parameters: { retry_after: 3 },
        },
      },
      { status: 200, body: { ok: true, result: { message_id: 7 } } },
    ]);

    const pending = telegram(env, "sendDocument", { chat_id: 1 });
    await vi.advanceTimersByTimeAsync(3_000);

    await expect(pending).resolves.toEqual({ message_id: 7 });
    expect(calls).toHaveLength(2);
    expect(calls[0]).toContain("/sendDocument");
  });

  it("gives up after two retries", async () => {
    vi.useFakeTimers();
    const flood: Stub = { status: 429, body: { ok: false, error_code: 429, parameters: { retry_after: 1 } } };
    const calls = stubFetch([flood, flood, flood]);

    const pending = telegram(env, "sendDocument", {});
    const failed = expect(pending).rejects.toThrow(/telegram_sendDocument_failed|flood_wait/);
    await vi.advanceTimersByTimeAsync(5_000);

    await failed;
    expect(calls).toHaveLength(3);
  });

  it("does not retry an ordinary failure", async () => {
    const calls = stubFetch([
      { status: 400, body: { ok: false, error_code: 400, description: "Bad Request: chat not found" } },
    ]);

    await expect(telegram(env, "sendDocument", {})).rejects.toThrow(/chat not found/);
    expect(calls).toHaveLength(1);
  });

  it("reports a flood window longer than the app will wait instead of sleeping through it", async () => {
    const calls = stubFetch([
      { status: 429, body: { ok: false, error_code: 429, parameters: { retry_after: 300 } } },
    ]);

    await expect(telegram(env, "sendDocument", {})).rejects.toThrow(/flood_wait: 300s/);
    expect(calls).toHaveLength(1);
  });
});
