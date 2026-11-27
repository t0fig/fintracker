export type Filter = {
  start: string;
  end: string;
  min: string;
  max: string;
  category: string;
  tags: string[];
};

const FIELDS = ["start", "end", "min", "max", "category"] as const;

export const PAGE_SIZES = [10, 25, 50, 100];
const DEFAULT_SIZE = 25;

export const readFilter = (source: URLSearchParams | FormData): Filter => {
  const text = (key: string) => String(source.get(key) ?? "").trim();
  return {
    start: text("start"),
    end: text("end"),
    min: text("min"),
    max: text("max"),
    category: text("category"),
    tags: source
      .getAll("tags")
      .map((tag) => String(tag).trim())
      .filter(Boolean)
  };
};

export const filterQuery = (filter: Filter): URLSearchParams => {
  const query = new URLSearchParams();
  for (const key of FIELDS) if (filter[key]) query.set(key, filter[key]);
  for (const tag of filter.tags) query.append("tags", tag);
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

export const exportRequest = (form: FormData) => {
  const filter = readFilter(form);
  const encrypted = form.get("encrypted") === "true";
  return {
    start: filter.start || undefined,
    end: filter.end || undefined,
    min: number(filter.min),
    max: number(filter.max),
    category: number(filter.category),
    tags: filter.tags.length ? filter.tags : undefined,
    encrypted,
    password: encrypted ? String(form.get("password") ?? "") : undefined
  };
};
