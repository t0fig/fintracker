import { SvelteKitAuth } from "@auth/sveltekit";
import type { TokenSet } from "@auth/core/types";
import Keycloak from "@auth/sveltekit/providers/keycloak";
import { env } from "$env/dynamic/private";
import type { Action, Handle } from "@sveltejs/kit";

export const { handle, signIn, signOut } = SvelteKitAuth(async () => {
  return {
    providers: [
      Keycloak({
        clientId: env.KEYCLOAK_CLIENT_ID,
        clientSecret: env.KEYCLOAK_CLIENT_SECRET,
        issuer: env.KEYCLOAK_ISSUER,
        wellKnown: env.KEYCLOAK_ISSUER + "/.well-known/openid-configuration"
      })
    ],
    secret: env.AUTH_SECRET,
    trustHost: true,
    callbacks: {
      async jwt({ token, account }) {
        if (account) {
          token.access_token = account.access_token;
          token.refresh_token = account.refresh_token;
          token.id_token = account.id_token;
          token.expires_at = Math.floor(Date.now() / 1000 + account.expires_in);
          console.log("First sign in, expires in", account.expires_in);
          return token;
        } else if (Date.now() < token.expires_at * 1000) {
          console.log(
            "Access token still valid, expires in",
            token.expires_at - Math.floor(Date.now() / 1000)
          );
          return token;
        } else {
          console.log("Access token expired");
          try {
            const response = await fetch(`${env.KEYCLOAK_ISSUER}/protocol/openid-connect/token`, {
              headers: { "Content-Type": "application/x-www-form-urlencoded" },
              body: new URLSearchParams({
                client_id: env.KEYCLOAK_CLIENT_ID || "",
                client_secret: env.KEYCLOAK_CLIENT_SECRET || "",
                grant_type: "refresh_token",
                refresh_token: token.refresh_token
              }),
              method: "POST"
            });
            const tokens: TokenSet = await response.json();
            if (!response.ok) throw tokens;
            token.access_token = tokens.access_token || "";
            token.refresh_token = tokens.refresh_token ?? token.refresh_token;
            token.id_token = tokens.id_token ?? token.id_token;
            token.expires_at = Math.floor(Date.now() / 1000 + (tokens.expires_in || 10 * 60));
            console.log("Refreshed access token");
            return token;
          } catch (error) {
            console.error("Error refreshing access token", error);
            return { ...token, error: "RefreshAccessTokenError" as const };
          }
        }
      },
      async session({ session, token }) {
        if (token.error === "RefreshAccessTokenError") {
          throw new Error("Refresh token has expired, invalidating session!");
        }
        session.id_token = token.id_token;
        session.access_token = token.access_token;
        return session;
      }
    }
  };
}) satisfies { handle: Handle; signIn: Action; signOut: Action };

declare module "@auth/core/types" {
  interface Session {
    error?: "RefreshAccessTokenError";
    id_token: string;
    access_token: string;
  }
}

declare module "@auth/core/jwt" {
  interface JWT {
    id_token: string;
    access_token: string;
    refresh_token: string;
    expires_at: number;
    error?: "RefreshAccessTokenError";
  }
}

declare module "@auth/core/types" {
  interface Account {
    access_token: string;
    refresh_token: string;
    id_token: string;
    expires_in: number;
  }
}
