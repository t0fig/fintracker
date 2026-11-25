import type { Cookies } from "@sveltejs/kit";

type CookieOptions = Parameters<Cookies["set"]>[2];

// The __Host- prefix makes the browser refuse the cookie unless it is Secure,
// has Path=/ and no Domain, so a sibling host cannot plant or read it.
export const SESSION_COOKIE = "__Host-fintracker-session";
export const SIGNIN_COOKIE = "__Host-fintracker-signin";

export const SIGNIN_TTL_SECONDS = 10 * 60;

export const cookieOptions = (maxAgeSeconds?: number): CookieOptions => ({
  path: "/",
  httpOnly: true,
  secure: true,
  sameSite: "lax",
  ...(maxAgeSeconds === undefined ? {} : { maxAge: maxAgeSeconds })
});

export const clearOptions: CookieOptions = { path: "/", secure: true };
