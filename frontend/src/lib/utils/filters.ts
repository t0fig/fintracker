import type { TransactionType } from "#lib/api.ts";
import { ALL_TIME, isMonth, periodBounds, readPeriod } from "#lib/utils/period.ts";

export type Filter = {
  month: string;
  start: string;
  end: string;
  min: string;
  max: string;
  type: "" | TransactionType;
  q: string;
  category_id: string[];
  tags: string[];
};

export type FilterKey = keyof Filter;

const FIELDS = ["month", "start", "end", "min", "max", "type", "q"] as const;
const LISTS = ["category_id", "tags"] as const;

export const PAGE_STEP = 50;
export const MAX_LIMIT = 500;

const typeOf = (value: string): Filter["type"] =>
  value === "income" || value === "expense" ? value : "";

const monthOf = (value: string) => (value === ALL_TIME || isMonth(value) ? value : "");

export const readFilter = (source: URLSearchParams | FormData): Filter => {
  const text = (key: string) => String(source.get(key) ?? "").trim();
  const list = (key: string) =>
    source
      .getAll(key)
      .map((value) => String(value).trim())
      .filter(Boolean);
  const month = monthOf(text("month"));
  return {
    month,
    start: month ? "" : text("start"),
    end: month ? "" : text("end"),
    min: text("min"),
    max: text("max"),
    type: typeOf(text("type")),
    q: text("q"),
    category_id: list("category_id"),
    tags: list("tags")
  };
};

export const filterEntries = (filter: Filter, omit: FilterKey[] = []): [string, string][] => {
  const entries: [string, string][] = [];
  for (const key of FIELDS)
    if (filter[key] && !omit.includes(key)) entries.push([key, filter[key]]);
  for (const key of LISTS)
    if (!omit.includes(key)) for (const value of filter[key]) entries.push([key, value]);
  return entries;
};

export const filterQuery = (filter: Filter, omit: FilterKey[] = []): URLSearchParams =>
  new URLSearchParams(filterEntries(filter, omit));

export const apiQuery = (filter: Filter, today: string): URLSearchParams => {
  const query = filterQuery(filter, ["month", "start", "end"]);
  const { start, end } = periodBounds(readPeriod(filter, today));
  if (start) query.set("start", start);
  if (end) query.set("end", end);
  return query;
};

export const readLimit = (params: URLSearchParams) => {
  const limit = Number(params.get("limit"));
  return Number.isInteger(limit) && limit > PAGE_STEP
    ? Math.min(Math.ceil(limit / PAGE_STEP) * PAGE_STEP, MAX_LIMIT)
    : PAGE_STEP;
};

const LIST_PATH = /^\/transactions(\?|$)/;

export const listReturn = (value: unknown, saved?: string): string => {
  const url = new URL(
    typeof value === "string" && LIST_PATH.test(value) ? value : "/transactions",
    "http://list"
  );
  url.searchParams.delete("similar");
  url.searchParams.delete("saved");
  if (saved) url.searchParams.set("saved", saved);
  return url.pathname + url.search;
};

export const readId = (value: string | null): number | undefined => {
  const id = Number(value);
  return Number.isInteger(id) && id > 0 ? id : undefined;
};

const number = (value: string) => (value === "" ? undefined : Number(value));
const optional = <T>(values: T[]) => (values.length ? values : undefined);

export const exportRequest = (form: FormData, today: string) => {
  const filter = readFilter(form);
  const { start, end } = periodBounds(readPeriod(filter, today));
  const encrypted = form.get("encrypted") === "true";
  return {
    start: start || undefined,
    end: end || undefined,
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
