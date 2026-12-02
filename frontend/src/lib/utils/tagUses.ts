import type { Tag } from "#lib/api.ts";

type Counted = Pick<Tag, "name" | "transaction_count" | "recurring_count">;

const transactions = (tag: Counted): string =>
  tag.transaction_count === 1 ? "1 transaction" : `${tag.transaction_count ?? 0} transactions`;

const recurring = (tag: Counted): string => `${tag.recurring_count ?? 0} recurring`;

export const tagUses = (tag: Counted): string => {
  if (!tag.recurring_count) return transactions(tag);
  if (!tag.transaction_count) return recurring(tag);
  return `${transactions(tag)} and ${recurring(tag)}`;
};

export const tagUsesLabel = (tag: Counted): string =>
  tag.recurring_count ? `${transactions(tag)}, ${recurring(tag)}` : transactions(tag);

export const tagDeleteQuestion = (tag: Counted): string =>
  tag.transaction_count || tag.recurring_count
    ? `Remove ${tag.name} from ${tagUses(tag)}?`
    : `Delete ${tag.name}?`;
