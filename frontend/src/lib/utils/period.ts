export type Period =
  | { kind: "month"; month: string; start: string; end: string }
  | { kind: "custom"; start: string; end: string }
  | { kind: "all" };

const MONTH = /^\d{4}-(0[1-9]|1[0-2])$/;
export const ALL_TIME = "all";

export const isMonth = (value: string) => MONTH.test(value);

export const todayIso = (timeZone?: string, now = new Date()): string => {
  try {
    return new Intl.DateTimeFormat("en-CA", {
      timeZone,
      year: "numeric",
      month: "2-digit",
      day: "2-digit"
    }).format(now);
  } catch {
    return now.toISOString().slice(0, 10);
  }
};

export const TIME_ZONE_COOKIE = "tz";
export const TIME_ZONE_SYNCED_COOKIE = "tz_synced";

const pad = (value: number) => String(value).padStart(2, "0");

export const shiftMonth = (month: string, delta: number): string => {
  const [year, number] = month.split("-").map(Number);
  const index = year * 12 + (number - 1) + delta;
  return `${Math.floor(index / 12)}-${pad((index % 12) + 1)}`;
};

export const monthBounds = (month: string) => {
  const [year, number] = month.split("-").map(Number);
  const last = new Date(Date.UTC(year, number, 0)).getUTCDate();
  return { start: `${month}-01`, end: `${month}-${pad(last)}` };
};

export const monthLabel = (month: string) =>
  new Intl.DateTimeFormat("en-US", { month: "long", year: "numeric", timeZone: "UTC" }).format(
    Date.parse(`${month}-01T00:00:00Z`)
  );

export const readPeriod = (
  filter: { month: string; start: string; end: string },
  today: string
): Period => {
  if (filter.month === ALL_TIME) return { kind: "all" };
  if (isMonth(filter.month))
    return { kind: "month", month: filter.month, ...monthBounds(filter.month) };
  if (filter.start || filter.end) return { kind: "custom", start: filter.start, end: filter.end };
  const month = today.slice(0, 7);
  return { kind: "month", month, ...monthBounds(month) };
};

export const periodBounds = (period: Period) =>
  period.kind === "all" ? { start: "", end: "" } : { start: period.start, end: period.end };
