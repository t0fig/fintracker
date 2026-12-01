import type { components } from "#lib/api-types.ts";

type Schemas = components["schemas"];

type Complete<T> = T extends readonly (infer U)[]
  ? Complete<U>[]
  : T extends object
    ? { [K in keyof T]-?: Complete<T[K]> }
    : T;

export const MAX_TEXT = 255;

export const MAX_UPLOAD_BYTES = 1024 * 1024;

export type TransactionType = NonNullable<Schemas["TransactionDTO"]["type"]>;
export type FrequencyType = NonNullable<Schemas["RepetitionFrequencyDTO"]["type"]>;
export type EndingType = NonNullable<Schemas["RepetitionEndDTO"]["ending_type"]>;

export type TransactionRequest = Schemas["TransactionDTO"];
export type RepetitionRequest = Schemas["RepetitionDTO"];
export type CategoryRequest = Schemas["CategoryDTO"];
export type CategoryColor = Schemas["CategoryDTO"]["color"];
export type CategoryKind = Schemas["CategoryDTO"]["kind"];

export type Transaction = Complete<Schemas["TransactionDTO"]>;
export type Repetition = Complete<Schemas["RepetitionDTO"]>;
export type Account = Complete<Schemas["AccountDTO"]>;
export type Tag = Complete<Schemas["TagDTO"]>;
export type Category = Complete<Schemas["CategoryDTO"]>;
export type CategoryTotal = Complete<Schemas["CategoryTotalDTO"]>;
export type MonthTotal = Complete<Schemas["MonthTotalDTO"]>;
export type Payee = Complete<Schemas["PayeeDTO"]>;
export type Dashboard = Complete<Schemas["DashboardDTO"]>;
