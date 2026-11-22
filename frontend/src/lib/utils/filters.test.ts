import { describe, expect, it } from "vitest";
import { buildExportQuery, buildFilterQuery } from "./filters";

const form = (entries: [string, string][]) => {
  const data = new FormData();
  for (const [key, value] of entries) data.append(key, value);
  return data;
};

describe("buildFilterQuery", () => {
  it("converts both dates to the wire format", () => {
    const query = new URLSearchParams(
      buildFilterQuery(
        form([
          ["start", "2026-03-01"],
          ["end", "2026-03-31"]
        ])
      )
    );

    expect(query.get("start")).toBe("01.03.2026");
    expect(query.get("end")).toBe("31.03.2026");
  });

  it("sends empty dates when the fields are missing", () => {
    const query = new URLSearchParams(buildFilterQuery(form([])));

    expect(query.get("start")).toBe("");
    expect(query.get("end")).toBe("");
  });

  it("maps the any-category option to an empty category", () => {
    expect(new URLSearchParams(buildFilterQuery(form([["category", "2"]]))).get("category")).toBe(
      ""
    );
    expect(new URLSearchParams(buildFilterQuery(form([["category", "0"]]))).get("category")).toBe(
      "0"
    );
  });

  it("drops the encryption fields", () => {
    const query = new URLSearchParams(
      buildFilterQuery(
        form([
          ["encrypted", "true"],
          ["encryptedToggle", "on"],
          ["min", "5"]
        ])
      )
    );

    expect(query.has("encrypted")).toBe(false);
    expect(query.has("encryptedToggle")).toBe(false);
    expect(query.get("min")).toBe("5");
  });

  it("keeps every selected tag", () => {
    const query = new URLSearchParams(
      buildFilterQuery(
        form([
          ["tags", "food"],
          ["tags", "work"]
        ])
      )
    );

    expect(query.getAll("tags")).toEqual(["food", "work"]);
  });

  it("does not modify the form it was given", () => {
    const source = form([["start", "2026-03-01"]]);

    buildFilterQuery(source);

    expect(source.get("start")).toBe("2026-03-01");
  });
});

describe("buildExportQuery", () => {
  it("leaves dates in the input format, which the API also accepts", () => {
    const query = new URLSearchParams(
      buildExportQuery(new URLSearchParams("start=2026-03-01&end=2026-03-31"))
    );

    expect(query.get("start")).toBe("2026-03-01");
  });

  it("keeps encrypted, which the CSV export reads, and drops the toggle", () => {
    const query = new URLSearchParams(
      buildExportQuery(new URLSearchParams("encrypted=true&encryptedToggle=on&password=x"))
    );

    expect(query.get("encrypted")).toBe("true");
    expect(query.has("encryptedToggle")).toBe(false);
    expect(query.get("password")).toBe("x");
  });

  it("maps the any-category option to an empty category", () => {
    expect(
      new URLSearchParams(buildExportQuery(new URLSearchParams("category=2"))).get("category")
    ).toBe("");
  });
});
