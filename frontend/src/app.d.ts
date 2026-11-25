// See https://svelte.dev/docs/kit/types#app.d.ts
declare namespace App {
  interface Locals {
    session: import("#lib/server/auth/oidc.ts").AppSession | null;
  }
  // interface PageData {}
  // interface Error {}
  // interface Platform {}
}
