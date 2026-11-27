import type { TransactionType } from "#lib/api.ts";

export type Filter = {
  start: string;
  end: string;
  min: string;
  max: string;
  type: "" | TransactionType;
  q: string;
  category_id: string[];
  tags: string[];
};

const FIELDS = ["start", "end", "min", "max", "type", "q"] as const;
const LISTS = ["category_id", "tags"] as const;

export const PAGE_SIZES = [10, 25, 50, 100];
const DEFAULT_SIZE = 25;

const typeOf = (value: string): Filter["type"] =>
  value === "income" || value === "expense" ? value : "";

export const readFilter = (source: URLSearchParams | FormData): Filter => {
  const text = (key: string) => String(source.get(key) ?? "").trim();
  const list = (key: string) =>
    source
      .getAll(key)
      .map((value) => String(value).trim())
      .filter(Boolean);
  return {
    start: text("start"),
    end: text("end"),
    min: text("min"),
    max: text("max"),
    type: typeOf(text("type")),
    q: text("q"),
    category_id: list("category_id"),
    tags: list("tags")
  };
};

export const filterQuery = (filter: Filter): URLSearchParams => {
  const query = new URLSearchParams();
  for (const key of FIELDS) if (filter[key]) query.set(key, filter[key]);
  for (const key of LISTS) for (const value of filter[key]) query.append(key, value);
  return query;
};

export const readPaging = (params: URLSearchParams) => {
  const page = Number(params.get("page"));
  const size = Number(params.get("size"));
  return {
    page: Number.isInteger(page) && page >= 1 ? page : 1,
    size: PAGE_SIZES.includes(size) ? size : DEFAULT_SIZE
  };
};

const number = (value: string) => (value === "" ? undefined : Number(value));
const optional = <T>(values: T[]) => (values.length ? values : undefined);

export const exportRequest = (form: FormData) => {
  const filter = readFilter(form);
  const encrypted = form.get("encrypted") === "true";
  return {
    start: filter.start || undefined,
    end: filter.end || undefined,
    min: number(filter.min),
    max: number(filter.max),
    type: filter.type || undefined,
    q: filter.q || undefined,
    category_id: optional(filter.category_id),
    tags: optional(filter.tags),
    encrypted,
    password: encrypted ? String(form.get("password") ?? "") : undefined
  };
};
