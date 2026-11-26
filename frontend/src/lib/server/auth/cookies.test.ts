import { describe, expect, it } from "vitest";
import {
  clearOptions,
  cookieOptions,
  SESSION_COOKIE,
  SIGNIN_COOKIE
} from "#lib/server/auth/cookies.ts";

describe("auth cookies", () => {
  it("use the __Host- prefix", () => {
    expect(SESSION_COOKIE.startsWith("__Host-")).toBe(true);
    expect(SIGNIN_COOKIE.startsWith("__Host-")).toBe(true);
  });

  it("are HttpOnly, Secure, SameSite=Lax and scoped to the whole site", () => {
    expect(cookieOptions()).toEqual({ path: "/", httpOnly: true, secure: true, sameSite: "lax" });
  });

  it("carry a max age only when given one", () => {
    expect(cookieOptions(600)).toMatchObject({ maxAge: 600 });
    expect(cookieOptions()).not.toHaveProperty("maxAge");
  });

  // A __Host- cookie can only be overwritten by a Set-Cookie that also meets
  // the prefix rules, so clearing must be Secure on Path=/ too.
  it("are cleared with the attributes the prefix requires", () => {
    expect(clearOptions).toEqual({ path: "/", secure: true });
  });
});
