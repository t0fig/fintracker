declare namespace App {
  interface Locals {
    session: import("#lib/server/auth/oidc.ts").AppSession | null;
    accountId?: Promise<number>;
  }
  interface PageState {
    dialog?: {
      href: string;
      kind: import("#lib/utils/dialog.ts").DialogKind;
      depth: number;
      data: Record<string, unknown>;
    };
  }
}
