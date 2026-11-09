export type Transaction = {
  id?: number;
  name: string;
  amount: number;
  date?: string;
  description?: string;
  tags?: string[];
  category: number;
};

export type Repetition = {
  id?: number;
  start_date?: string;
  ending_condition: {
    ending_type?: string;
    ending_date?: string;
    count?: number;
  };
  transaction: Transaction;
  frequency: {
    type?: string;
    value: number;
  };
  ended?: boolean;
};

export type Account = {
  id: number;
  name: string;
};

export type Tag = {
  id: number;
  name: string;
};
