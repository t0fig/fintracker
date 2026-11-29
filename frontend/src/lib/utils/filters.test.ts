import { describe, expect, it } from "vitest";
import {
  apiQuery,
  exportRequest,
  filterQuery,
  listReturn,
  readFilter,
  readId,
  readLimit
} from "#lib/utils/filters.ts";

const today = "2026-11-27";

const form = (entries: [string, string][]) => {
  const data = new FormData();
  for (const [key, value] of entries) data.append(key, value);
  return data;
};

describe("readFilter and filterQuery", () => {
  it("round-trip the filter through the address", () => {
    const params = new URLSearchParams(
      "start=2026-03-01&end=2026-03-31&min=5&max=&type=income&q=+rewe+" +
        "&category_id=3&category_id=none&tags=food&tags=work&limit=100"
    );
    const filter = readFilter(params);

    expect(filter).toEqual({
      month: "",
      start: "2026-03-01",
      end: "2026-03-31",
      min: "5",
      max: "",
      type: "income",
      q: "rewe",
      category_id: ["3", "none"],
      tags: ["food", "work"]
    });
    expect(filterQuery(filter).toString()).toBe(
      "start=2026-03-01&end=2026-03-31&min=5&type=income&q=rewe" +
        "&category_id=3&category_id=none&tags=food&tags=work"
    );
  });

  it("lets a month replace custom bounds and drops values the API does not know", () => {
    const filter = readFilter(new URLSearchParams("month=2026-10&start=2026-01-01&type=0"));

    expect([filter.month, filter.start, filter.type]).toEqual(["2026-10", "", ""]);
    expect(readFilter(new URLSearchParams("month=October")).month).toBe("");
  });

  it("leaves out the keys a chip clears", () => {
    const filter = readFilter(new URLSearchParams("month=2026-10&type=income&tags=food"));

    expect(filterQuery(filter, ["type"]).toString()).toBe("month=2026-10&tags=food");
  });

  it("never carries a password or the encryption flag", () => {
    const query = filterQuery(readFilter(new URLSearchParams("password=x&encrypted=true&min=1")));

    expect(query.toString()).toBe("min=1");
  });
});

describe("apiQuery", () => {
  it("turns the period into dates", () => {
    expect(apiQuery(readFilter(new URLSearchParams("q=rewe")), today).toString()).toBe(
      "q=rewe&start=2026-11-01&end=2026-11-30"
    );
    expect(apiQuery(readFilter(new URLSearchParams("month=all")), today).toString()).toBe("");
    expect(apiQuery(readFilter(new URLSearchParams("end=2026-05-01")), today).toString()).toBe(
      "end=2026-05-01"
    );
  });
});

describe("readLimit", () => {
  it("grows in steps of 50 up to the API's 500", () => {
    expect(readLimit(new URLSearchParams(""))).toBe(50);
    expect(readLimit(new URLSearchParams("limit=100"))).toBe(100);
    expect(readLimit(new URLSearchParams("limit=120"))).toBe(150);
    expect(readLimit(new URLSearchParams("limit=9000"))).toBe(500);
    expect(readLimit(new URLSearchParams("limit=abc"))).toBe(50);
  });
});

describe("exportRequest", () => {
  it("builds the API body with the period, typed values and the password", () => {
    expect(
      exportRequest(
        form([
          ["month", "2026-10"],
          ["min", "5"],
          ["type", "expense"],
          ["category_id", "4"],
          ["q", "kiosk"],
          ["tags", "food"],
          ["encrypted", "true"],
          ["password", "secret"]
        ]),
        today
      )
    ).toEqual({
      start: "2026-10-01",
      end: "2026-10-31",
      min: 5,
      max: undefined,
      type: "expense",
      q: "kiosk",
      category_id: ["4"],
      tags: ["food"],
      encrypted: true,
      password: "secret"
    });
  });

  it("drops a password typed for an unencrypted export", () => {
    const request = exportRequest(form([["password", "secret"]]), today);

    expect(request.encrypted).toBe(false);
    expect(request.password).toBeUndefined();
  });
});

describe("listReturn", () => {
  it("keeps the list query, drops a stale prompt and sets the notice", () => {
    expect(
      listReturn("/transactions?month=all&select=1&similar=4&saved=added", "categorised")
    ).toBe("/transactions?month=all&select=1&saved=categorised");
  });

  it("falls back to the list for anything that is not the list", () => {
    expect(listReturn("https://evil.example/transactions")).toBe("/transactions");
    expect(listReturn("//evil.example")).toBe("/transactions");
    expect(listReturn("/transactionsx")).toBe("/transactions");
    expect(listReturn(undefined, "categorised")).toBe("/transactions?saved=categorised");
  });
});

describe("readId", () => {
  it("accepts positive whole numbers only", () => {
    expect(readId("12")).toBe(12);
    expect([readId(null), readId("0"), readId("-3"), readId("1.5"), readId("x")]).toEqual([
      undefined,
      undefined,
      undefined,
      undefined,
      undefined
    ]);
  });
});
