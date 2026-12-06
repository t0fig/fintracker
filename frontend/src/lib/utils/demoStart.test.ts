import { beforeEach, describe, expect, it, vi } from "vitest";
import { startDemo, type DemoSteps } from "#lib/utils/demoStart.ts";

const lease = (username: string) => ({ username, expires_at: "2026-12-06T12:00:00Z" });

describe("startDemo", () => {
  let steps: { [K in keyof DemoSteps]: ReturnType<typeof vi.fn> } & DemoSteps;

  beforeEach(() => {
    vi.spyOn(console, "error").mockImplementation(() => {});
    steps = {
      claim: vi.fn(async () => lease("demo-01")),
      release: vi.fn(async () => undefined),
      signIn: vi.fn(async () => ({ id: "session-1", accessToken: "access-1" })),
      prepare: vi.fn(async () => undefined),
      abandon: vi.fn(async () => undefined)
    } as never;
  });

  it("signs in to the claimed seat and prepares it", async () => {
    await expect(startDemo(steps)).resolves.toEqual({ session: "session-1" });

    expect(steps.signIn).toHaveBeenCalledWith(lease("demo-01"));
    expect(steps.prepare).toHaveBeenCalledWith("access-1");
    expect(steps.release).not.toHaveBeenCalled();
  });

  it("reports the demo busy when no seat is free", async () => {
    steps.claim.mockResolvedValueOnce(null);

    await expect(startDemo(steps)).resolves.toEqual({ failed: "busy" });
    expect(steps.signIn).not.toHaveBeenCalled();
  });

  it("frees a seat whose sign-in is refused and tries one other", async () => {
    steps.claim.mockResolvedValueOnce(lease("demo-01")).mockResolvedValueOnce(lease("demo-02"));
    steps.signIn.mockRejectedValueOnce(new Error("invalid_grant"));

    await expect(startDemo(steps)).resolves.toEqual({ session: "session-1" });
    expect(steps.release).toHaveBeenCalledWith("demo-01");
    expect(steps.signIn).toHaveBeenLastCalledWith(lease("demo-02"));
  });

  it("gives up after two refused seats", async () => {
    steps.signIn.mockRejectedValue(new Error("invalid_grant"));

    await expect(startDemo(steps)).resolves.toEqual({ failed: "failed" });
    expect(steps.claim).toHaveBeenCalledTimes(2);
    expect(steps.release).toHaveBeenCalledTimes(2);
  });

  it("ends the session when preparing the seat fails", async () => {
    steps.prepare.mockRejectedValueOnce(new Error("500"));

    await expect(startDemo(steps)).resolves.toEqual({ failed: "failed" });
    expect(steps.abandon).toHaveBeenCalledWith({ id: "session-1", accessToken: "access-1" });
  });

  it("reports a failure, not an error page, when the seat cannot be claimed", async () => {
    steps.claim.mockRejectedValueOnce(new Error("fetch failed"));

    await expect(startDemo(steps)).resolves.toEqual({ failed: "failed" });
  });
});
