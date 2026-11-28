declare namespace App {
  interface Locals {
    session: import("#lib/server/auth/oidc.ts").AppSession | null;
  }
  interface PageState {
    dialog?: {
      href: string;
      data: import("#lib/components/TransactionForm.svelte").TransactionFormData;
    };
  }
}
