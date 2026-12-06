import type { DemoLease } from "#lib/utils/demoRequests.ts";

export interface DemoSteps {
  claim: () => Promise<DemoLease | null>;
  release: (username: string) => Promise<unknown>;
  signIn: (lease: DemoLease) => Promise<DemoSession>;
  prepare: (accessToken: string) => Promise<void>;
  abandon: (session: DemoSession) => Promise<unknown>;
}

type DemoSession = { id: string; accessToken: string };

export type DemoStart = { session: string } | { failed: "busy" | "failed" };

// A seat whose sign-in is refused, for example locked by failed guesses on
// the sign-in form, is freed and one other seat is tried.
export const startDemo = async (steps: DemoSteps, attempts = 2): Promise<DemoStart> => {
  for (let attempt = 0; attempt < attempts; attempt++) {
    let lease: DemoLease | null;
    try {
      lease = await steps.claim();
    } catch (error) {
      console.error("Claiming a demo seat failed:", error);
      return { failed: "failed" };
    }
    if (!lease) return { failed: "busy" };
    let session: DemoSession;
    try {
      session = await steps.signIn(lease);
    } catch (error) {
      console.error("Signing in to a demo seat failed:", error);
      await steps.release(lease.username).catch(() => undefined);
      continue;
    }
    try {
      await steps.prepare(session.accessToken);
      return { session: session.id };
    } catch (error) {
      console.error("Preparing the demo failed:", error);
      await steps.abandon(session).catch(() => undefined);
      return { failed: "failed" };
    }
  }
  return { failed: "failed" };
};
