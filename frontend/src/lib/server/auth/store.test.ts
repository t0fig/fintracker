import { beforeEach, describe, expect, it } from "vitest";
import { createStore, type Store } from "./store";

describe("createStore", () => {
  let time: number;
  let store: Store<string>;

  beforeEach(() => {
    time = 1_000;
    store = createStore<string>(() => time);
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
});
