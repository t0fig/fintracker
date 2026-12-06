import type { TransactionType } from "#lib/api.ts";

export const LOCALE = "en-US";
const DAY_MS = 24 * 60 * 60 * 1000;

const money = new Map<string, Intl.NumberFormat>();

const moneyFormat = (currency: string, signed: boolean) => {
  const key = `${currency}:${signed}`;
  let format = money.get(key);
  if (!format) {
    format = new Intl.NumberFormat(LOCALE, {
      style: "currency",
      currency,
      currencyDisplay: "narrowSymbol",
      signDisplay: signed ? "exceptZero" : "auto"
    });
    money.set(key, format);
  }
  return format;
};

export const formatMoney = (amount: number, currency: string, type?: TransactionType): string =>
  moneyFormat(currency, type !== undefined).format(type === "expense" ? -amount : amount);

export const formatSigned = (value: number, currency: string): string =>
  moneyFormat(currency, true).format(value);

export const formatCompact = (amount: number, currency: string): string =>
  new Intl.NumberFormat(LOCALE, {
    style: "currency",
    currency,
    currencyDisplay: "narrowSymbol",
    notation: "compact",
    maximumFractionDigits: 1
  }).format(amount);

const utcDay = (iso: string) => Date.parse(`${iso}T00:00:00Z`);

const dayFormat = new Intl.DateTimeFormat(LOCALE, {
  weekday: "short",
  day: "numeric",
  month: "short",
  timeZone: "UTC"
});
const dayWithYearFormat = new Intl.DateTimeFormat(LOCALE, {
  weekday: "short",
  day: "numeric",
  month: "short",
  year: "numeric",
  timeZone: "UTC"
});

export const formatDay = (iso: string, today: string): string => {
  const days = Math.round((utcDay(today) - utcDay(iso)) / DAY_MS);
  if (days === 0) return "Today";
  if (days === 1) return "Yesterday";
  const sameYear = iso.slice(0, 4) === today.slice(0, 4);
  return (sameYear ? dayFormat : dayWithYearFormat).format(utcDay(iso)).replace(",", "");
};

export const formatTimeLeft = (endsAt: number, now: number): string => {
  const minutes = Math.max(1, Math.ceil((endsAt - now) / 60_000));
  const hours = Math.floor(minutes / 60);
  const rest = minutes % 60;
  if (hours === 0) return `${minutes} min`;
  return rest === 0 ? `${hours} h` : `${hours} h ${rest} min`;
};
