import type { Category, CategoryColor, CategoryRequest, TransactionType } from "#lib/api.ts";

export const CATEGORY_COLORS = [
  "slate",
  "red",
  "orange",
  "amber",
  "yellow",
  "lime",
  "green",
  "emerald",
  "teal",
  "cyan",
  "sky",
  "blue",
  "indigo",
  "violet",
  "purple",
  "fuchsia",
  "pink",
  "rose"
] as const satisfies readonly CategoryColor[];

export const CATEGORY_ICONS = [
  "💼",
  "🧾",
  "💰",
  "🎁",
  "🏠",
  "💡",
  "💧",
  "📶",
  "🛒",
  "🍽️",
  "☕",
  "🍺",
  "🚆",
  "🚗",
  "⛽",
  "✈️",
  "🏨",
  "🎧",
  "🎬",
  "🎮",
  "📚",
  "🛍️",
  "👕",
  "💊",
  "🏥",
  "🏋️",
  "💇",
  "🐾",
  "👶",
  "🎓",
  "🏦",
  "💳",
  "📱",
  "💻",
  "🔧",
  "🎉",
  "❤️",
  "🔁",
  "📥",
  "🧹"
] as const;

export type CategoryGroup = { name: string; categories: Category[] };

const byPosition = (a: Category, b: Category) => a.position - b.position || a.id - b.id;

export const fitsType = (category: Category, type: TransactionType): boolean =>
  category.kind === "transfer" || category.kind === type;

export const groupCategories = (
  categories: Category[],
  type?: TransactionType
): CategoryGroup[] => {
  const groups = new Map<string, Category[]>();
  for (const category of [...categories].sort(byPosition)) {
    if (type && !fitsType(category, type)) continue;
    groups.set(category.group, [...(groups.get(category.group) ?? []), category]);
  }
  return [...groups].map(([name, members]) => ({ name, categories: members }));
};

export const toRequest = (category: Category, position = category.position): CategoryRequest => ({
  name: category.name,
  group: category.group,
  kind: category.kind,
  color: category.color,
  icon: category.icon,
  position
});

export type CategoryUpdate = { id: number; request: CategoryRequest };

export const moveCategory = (
  categories: Category[],
  id: number,
  direction: "up" | "down"
): CategoryUpdate[] => {
  const groups = groupCategories(categories).map((group) => [...group.categories]);
  const members = groups.find((group) => group.some((category) => category.id === id));
  if (!members) return [];
  const index = members.findIndex((category) => category.id === id);
  const neighbour = direction === "up" ? index - 1 : index + 1;
  if (neighbour < 0 || neighbour >= members.length) return [];
  [members[index], members[neighbour]] = [members[neighbour], members[index]];
  return groups
    .flat()
    .flatMap((category, position) =>
      category.position === position
        ? []
        : [{ id: category.id, request: toRequest(category, position) }]
    );
};
