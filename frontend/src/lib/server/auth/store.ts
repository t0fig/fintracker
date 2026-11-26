/** In-memory map whose entries expire. Expired entries read as absent. */
export interface Store<T> {
  put(key: string, value: T, ttlMs: number): void;
  get(key: string): T | undefined;
  /** Get and delete, for values that must be used at most once. */
  take(key: string): T | undefined;
  delete(key: string): void;
  readonly size: number;
}

export interface StoreOptions {
  now?: () => number;
  maxEntries?: number;
  sweepEveryMs?: number;
}

export const createStore = <T>({
  now = Date.now,
  maxEntries = Infinity,
  sweepEveryMs = 60_000
}: StoreOptions = {}): Store<T> => {
  const entries = new Map<string, { value: T; expiresAt: number }>();
  let lastSweep = now();

  const sweep = () => {
    const time = now();
    if (time - lastSweep < sweepEveryMs) return;
    lastSweep = time;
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
      entries.delete(key);
      if (entries.size >= maxEntries) {
        entries.delete(entries.keys().next().value!);
      }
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
    get size() {
      return entries.size;
    }
  };
};
