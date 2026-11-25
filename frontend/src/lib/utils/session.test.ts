import { describe, expect, it } from "vitest";
import { getAccessToken } from "./session";

describe("getAccessToken", () => {
  it("returns the token of a session", () => {
    expect(getAccessToken({ accessToken: "token-1" })).toBe("token-1");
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
