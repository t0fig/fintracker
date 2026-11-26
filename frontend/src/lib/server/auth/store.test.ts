import { beforeEach, describe, expect, it } from "vitest";
import { createStore, type Store } from "#lib/server/auth/store.ts";

describe("createStore", () => {
  let time: number;
  let store: Store<string>;

  beforeEach(() => {
    time = 1_000;
    store = createStore<string>({ now: () => time, sweepEveryMs: 0 });
  });

  it("returns a value until it expires", () => {
    store.put("a", "value", 100);

    time = 1_099;
    expect(store.get("a")).toBe("value");
    time = 1_100;
    expect(store.get("a")).toBeUndefined();
    expect(store.size).toBe(0);
  });

  it("take returns a value once", () => {
    store.put("a", "value", 100);

    expect(store.take("a")).toBe("value");
    expect(store.take("a")).toBeUndefined();
  });

  it("take does not return an expired value", () => {
    store.put("a", "value", 100);
    time = 1_100;

    expect(store.take("a")).toBeUndefined();
  });

  it("delete removes a value", () => {
    store.put("a", "value", 100);
    store.delete("a");

    expect(store.get("a")).toBeUndefined();
  });

  it("put sweeps expired entries and keeps live ones", () => {
    store.put("old", "value", 10);
    store.put("live", "value", 1_000);
    time = 1_010;

    store.put("new", "value", 100);

    expect(store.size).toBe(2);
    expect(store.get("live")).toBe("value");
  });

  it("evicts the oldest entry once full", () => {
    const small = createStore<string>({ now: () => time, maxEntries: 2 });
    small.put("a", "1", 1_000);
    small.put("b", "2", 1_000);
    small.put("c", "3", 1_000);

    expect(small.get("a")).toBeUndefined();
    expect(small.get("b")).toBe("2");
    expect(small.get("c")).toBe("3");
  });

  it("sweeps expired entries at most once per interval", () => {
    const throttled = createStore<string>({ now: () => time, sweepEveryMs: 1_000 });
    throttled.put("old", "1", 10);
    time += 20;
    throttled.put("new", "2", 5_000);
    expect(throttled.size).toBe(2);

    time += 1_000;
    throttled.put("newer", "3", 1_000);
    expect(throttled.size).toBe(2);
  });
});
