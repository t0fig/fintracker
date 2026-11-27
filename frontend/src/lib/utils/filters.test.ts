import { describe, expect, it } from "vitest";
import { exportRequest, filterQuery, readFilter, readPaging } from "#lib/utils/filters.ts";

const form = (entries: [string, string][]) => {
  const data = new FormData();
  for (const [key, value] of entries) data.append(key, value);
  return data;
};

describe("readFilter and filterQuery", () => {
  it("round-trip the filter through the address", () => {
    const params = new URLSearchParams(
      "start=2026-03-01&end=2026-03-31&min=5&max=&type=income&q=+rewe+" +
        "&category_id=3&category_id=none&tags=food&tags=work&page=3"
    );
    const filter = readFilter(params);

    expect(filter).toEqual({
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

  it("drops a type the API does not know", () => {
    expect(readFilter(new URLSearchParams("type=0")).type).toBe("");
  });

  it("never carries a password or the encryption flag", () => {
    const query = filterQuery(readFilter(new URLSearchParams("password=x&encrypted=true&min=1")));

    expect(query.toString()).toBe("min=1");
  });
});

describe("readPaging", () => {
  it("reads a one-based page and a known size", () => {
    expect(readPaging(new URLSearchParams("page=3&size=50"))).toEqual({ page: 3, size: 50 });
  });

  it("falls back on a bad page or an unknown size", () => {
    expect(readPaging(new URLSearchParams("page=0&size=7"))).toEqual({ page: 1, size: 25 });
    expect(readPaging(new URLSearchParams("page=abc"))).toEqual({ page: 1, size: 25 });
  });
});

describe("exportRequest", () => {
  it("builds the API body with typed values and the password", () => {
    expect(
      exportRequest(
        form([
          ["start", "2026-03-01"],
          ["min", "5"],
          ["type", "expense"],
          ["category_id", "4"],
          ["q", "kiosk"],
          ["tags", "food"],
          ["encrypted", "true"],
          ["password", "secret"]
        ])
      )
    ).toEqual({
      start: "2026-03-01",
      end: undefined,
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
    const request = exportRequest(form([["password", "secret"]]));

    expect(request.encrypted).toBe(false);
    expect(request.password).toBeUndefined();
  });
});
