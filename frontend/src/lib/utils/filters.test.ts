import { describe, expect, it } from "vitest";
import { buildExportQuery, buildFilterQuery } from "#lib/utils/filters.ts";

const form = (entries: [string, string][]) => {
  const data = new FormData();
  for (const [key, value] of entries) data.append(key, value);
  return data;
};

describe("buildFilterQuery", () => {
  it("passes the filter fields through unchanged", () => {
    const query = new URLSearchParams(
      buildFilterQuery(
        form([
          ["start", "2026-03-01"],
          ["end", "2026-03-31"],
          ["category", ""],
          ["min", "5"]
        ])
      )
    );

    expect(query.get("start")).toBe("2026-03-01");
    expect(query.get("end")).toBe("2026-03-31");
    expect(query.get("category")).toBe("");
    expect(query.get("min")).toBe("5");
  });

  it("drops the export encryption fields", () => {
    const query = new URLSearchParams(
      buildFilterQuery(
        form([
          ["encrypted", "true"],
          ["password", "secret"],
          ["min", "5"]
        ])
      )
    );

    expect(query.has("encrypted")).toBe(false);
    expect(query.has("password")).toBe(false);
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
});

describe("buildExportQuery", () => {
  const source = new URLSearchParams("start=2026-03-01&encrypted=true&password=x&tags=a&tags=b");

  it("keeps the encryption fields for the CSV export", () => {
    const query = new URLSearchParams(buildExportQuery(source, true));

    expect(query.get("encrypted")).toBe("true");
    expect(query.get("password")).toBe("x");
    expect(query.getAll("tags")).toEqual(["a", "b"]);
  });

  it("drops them for the PDF report", () => {
    const query = new URLSearchParams(buildExportQuery(source, false));

    expect(query.has("encrypted")).toBe(false);
    expect(query.has("password")).toBe(false);
    expect(query.get("start")).toBe("2026-03-01");
  });
});
