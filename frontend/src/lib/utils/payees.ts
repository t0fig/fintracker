import type { Payee } from "#lib/api.ts";

const key = (name: string) => name.trim().toLowerCase();

export const findPayee = (payees: Payee[], name: string): Payee | undefined => {
  const wanted = key(name);
  return wanted ? payees.find((payee) => key(payee.payee) === wanted) : undefined;
};

export const payeeNames = (payees: Payee[]): string[] => {
  const seen = new Set<string>();
  return payees.flatMap((payee) => {
    if (seen.has(key(payee.payee))) return [];
    seen.add(key(payee.payee));
    return [payee.payee];
  });
};
