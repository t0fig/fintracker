import { describe, expect, it, vi } from "vitest";
import { UNREACHABLE } from "#lib/utils/actions.ts";
import { proxyDownload } from "#lib/utils/downloads.ts";

describe("proxyDownload", () => {
  it("passes the file and its filename through", async () => {
    const upstream = new Response("a,b\n", {
      headers: { "content-disposition": 'attachment; filename="2026-03-09-fintracker-export.csv"' }
    });

    const res = await proxyDownload(async () => upstream, "text/csv; charset=utf-8");

    expect(res.status).toBe(200);
    expect(res.headers.get("content-type")).toBe("text/csv; charset=utf-8");
    expect(res.headers.get("content-disposition")).toContain("fintracker-export.csv");
    expect(await res.text()).toBe("a,b\n");
  });

  it("turns an API error into an error with the API's message instead of a file", async () => {
    const upstream = new Response(JSON.stringify({ detail: "Wrong password provided!" }), {
      status: 400
    });

    await expect(proxyDownload(async () => upstream, "application/pdf")).rejects.toMatchObject({
      status: 400,
      body: { message: "Wrong password provided!" }
    });
  });

  it("turns an unreachable API into a 502", async () => {
    vi.spyOn(console, "error").mockImplementation(() => {});

    await expect(
      proxyDownload(async () => Promise.reject(new TypeError("fetch failed")), "application/pdf")
    ).rejects.toMatchObject({ status: 502, body: { message: UNREACHABLE } });
  });
});
