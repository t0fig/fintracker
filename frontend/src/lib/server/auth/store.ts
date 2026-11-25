/** In-memory map whose entries expire. Expired entries read as absent. */
export interface Store<T> {
  put(key: string, value: T, ttlMs: number): void;
  get(key: string): T | undefined;
  /** Get and delete, for values that must be used at most once. */
  take(key: string): T | undefined;
  delete(key: string): void;
  sweep(): void;
  readonly size: number;
}

export const createStore = <T>(now: () => number = Date.now): Store<T> => {
  const entries = new Map<string, { value: T; expiresAt: number }>();

  const sweep = () => {
    const time = now();
    for (const [key, entry] of entries) {
      if (entry.expiresAt <= time) entries.delete(key);
    }
  };

  const get = (key: string) => {
    const entry = entries.get(key);
    if (!entry) return undefined;
    if (entry.expiresAt <= now()) {
      entries.delete(key);
      return undefined;
    }
    return entry.value;
  };

  return {
    put(key, value, ttlMs) {
      sweep();
      entries.set(key, { value, expiresAt: now() + ttlMs });
    },
    get,
    take(key) {
      const value = get(key);
      entries.delete(key);
      return value;
    },
    delete(key) {
      entries.delete(key);
    },
    sweep,
    get size() {
      return entries.size;
    }
  };
};
