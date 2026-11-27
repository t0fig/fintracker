export const MAX_TEXT = 255;

export const MAX_UPLOAD_BYTES = 1024 * 1024;

export type TransactionType = "income" | "expense";
export type FrequencyType = "daily" | "weekly" | "monthly" | "yearly";
export type EndingType = "never" | "count" | "date";

export type Transaction = {
  id?: number;
  payee: string;
  amount: number;
  date?: string;
  memo?: string;
  tags?: string[];
  type: TransactionType;
  category_id?: number | null;
};

export type Repetition = {
  id?: number;
  start_date?: string;
  ending_condition: {
    ending_type?: EndingType;
    ending_date?: string;
    count?: number;
  };
  transaction: Transaction;
  frequency: {
    type?: FrequencyType;
    value: number;
  };
  ended?: boolean;
};

export type Account = {
  id: number;
  name: string;
  currency: string;
};

export type Tag = {
  id: number;
  name: string;
};

export type Category = {
  id: number;
  name: string;
  group: string;
  kind: TransactionType;
  color: string;
  icon: string;
  position: number;
};
