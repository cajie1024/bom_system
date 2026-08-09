import { ApiClient } from "@/shared/api/client";
import { afterEach, describe, expect, it, vi } from "vitest";

describe("ApiClient", () => {
  afterEach(() => vi.unstubAllGlobals());

  it("sends same-origin credentials and does not retry a mutation", async () => {
    const fetchMock = vi.fn().mockResolvedValue(
      new Response(JSON.stringify({ ok: true }), {
        status: 200,
        headers: { "Content-Type": "application/json" },
      }),
    );
    vi.stubGlobal("fetch", fetchMock);

    await new ApiClient().request(
      "/api/v1/test",
      "POST",
      { value: 1 },
      { idempotencyKey: "key-1" },
    );

    expect(fetchMock).toHaveBeenCalledTimes(1);
    expect(fetchMock).toHaveBeenCalledWith(
      "/api/v1/test",
      expect.objectContaining({ method: "POST", credentials: "same-origin" }),
    );
  });

  it("sends the double-submit CSRF cookie on mutations", async () => {
    document.cookie = "XSRF-TOKEN=csrf-token-for-test; path=/";
    const fetchMock = vi.fn().mockResolvedValue(
      new Response(JSON.stringify({ ok: true }), {
        status: 200,
        headers: { "Content-Type": "application/json" },
      }),
    );
    vi.stubGlobal("fetch", fetchMock);

    await new ApiClient().request("/api/v1/test", "PATCH", { value: 1 });

    const request = fetchMock.mock.calls[0]?.[1] as RequestInit;
    expect(new Headers(request.headers).get("X-XSRF-TOKEN")).toBe(
      "csrf-token-for-test",
    );
    document.cookie = "XSRF-TOKEN=; Max-Age=0; path=/";
  });

  it("normalizes problem details", async () => {
    vi.stubGlobal(
      "fetch",
      vi.fn().mockResolvedValue(
        new Response(
          JSON.stringify({
            type: "/problems/forbidden",
            title: "Forbidden",
            status: 403,
            code: "IAM_FORBIDDEN",
            messageKey: "iam.forbidden",
            correlationId: "30000000-0000-4000-8000-000000000002",
          }),
          {
            status: 403,
            headers: { "Content-Type": "application/problem+json" },
          },
        ),
      ),
    );

    await expect(
      new ApiClient().request("/api/v1/test", "GET"),
    ).rejects.toMatchObject({
      problem: { status: 403, code: "IAM_FORBIDDEN" },
    });
  });
});
