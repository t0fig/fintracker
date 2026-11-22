import { describe, expect, it } from "vitest";
import type { Session } from "@auth/sveltekit";
import { getAccessToken } from "./session";

describe("getAccessToken", () => {
  it("returns the token of a session", () => {
    const session = { access_token: "token-1", expires: "" } as unknown as Session;

    expect(getAccessToken(session)).toBe("token-1");
  });

  it("redirects to the landing page without a session", () => {
    let thrown: unknown;
    try {
      getAccessToken(null);
    } catch (error) {
      thrown = error;
    }

    expect(thrown).toMatchObject({ status: 302, location: "/" });
  });
});
