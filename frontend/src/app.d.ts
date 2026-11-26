declare namespace App {
  interface Locals {
    session: import("#lib/server/auth/oidc.ts").AppSession | null;
  }
}
