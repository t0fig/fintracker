import type { Category, CategoryTotal } from "#lib/api.ts";

export type BudgetState = "under" | "near" | "over";

export type BudgetLine = {
  category: Category;
  spent: number;
  limit: number;
  state: BudgetState;
};

const NEAR = 0.8;

export const BUDGET_STATES: Record<BudgetState, string> = {
  under: "On track",
  near: "Close to the limit",
  over: "Over the limit"
};

export const BUDGET_BAR: Record<BudgetState, string> = {
  under: "bg-income",
  near: "bg-warning",
  over: "bg-danger"
};

export const BUDGET_TEXT: Record<BudgetState, string> = {
  under: "text-income",
  near: "text-warning",
  over: "text-danger"
};

export const budgetState = (spent: number, limit: number): BudgetState =>
  spent > limit ? "over" : spent >= NEAR * limit ? "near" : "under";

export const budgetLabel = (spent: number, limit: number, money: (value: number) => string) =>
  spent > limit ? `${money(spent - limit)} over` : `${money(limit - spent)} left`;

export const budgetFill = (spent: number, limit: number): number => Math.min(1, spent / limit);

export const budgetLines = (
  categories: Category[],
  spending: Pick<CategoryTotal, "category_id" | "amount">[]
): BudgetLine[] => {
  const spent = new Map(spending.map((row) => [row.category_id, row.amount]));
  return categories.flatMap((category) => {
    const limit = category.monthly_limit;
    if (category.kind !== "expense" || limit === null) return [];
    const amount = spent.get(category.id) ?? 0;
    return [{ category, spent: amount, limit, state: budgetState(amount, limit) }];
  });
};

export const budgetTotal = (lines: BudgetLine[]) => ({
  limit: lines.reduce((total, line) => total + line.limit, 0),
  spent: lines.reduce((total, line) => total + line.spent, 0)
});

export const withoutLimit = (categories: Category[]): Category[] =>
  categories.filter((category) => category.kind === "expense" && category.monthly_limit === null);
