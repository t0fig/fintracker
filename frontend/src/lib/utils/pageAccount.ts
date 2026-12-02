import { page } from "$app/state";

export const pageAccount = (): string => String(page.data.activeAccount?.id ?? "");
