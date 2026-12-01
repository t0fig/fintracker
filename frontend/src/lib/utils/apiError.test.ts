import { describe, expect, it } from "vitest";
import { parseApiError } from "#lib/utils/apiError.ts";

const problem = (detail: string) =>
  JSON.stringify({
    type: "about:blank",
    title: "Bad Request",
    status: 400,
    detail,
    instance: "/x"
  });

describe("parseApiError", () => {
  it("returns the detail of a problem document", () => {
    expect(parseApiError(problem("Tag with name food already exists!"))).toBe(
      "Tag with name food already exists."
    );
  });

  it("keeps a message containing a comma", () => {
    expect(parseApiError(problem("Field separator must be one of: a, b"))).toBe(
      "Field separator must be one of: a, b"
    );
  });

  it("keeps a message containing a colon", () => {
    expect(parseApiError(problem("Invalid date: 31.02.2026"))).toBe("Invalid date: 31.02.2026");
  });

  it("falls back on an empty body", () => {
    expect(parseApiError("")).toMatch(/Unexpected error/);
  });

  it("falls back on an HTML error page", () => {
    expect(parseApiError("<html><body>502 Bad Gateway</body></html>")).toMatch(/Unexpected error/);
  });

  it("falls back on JSON without a detail", () => {
    expect(parseApiError(JSON.stringify({ status: 500 }))).toMatch(/Unexpected error/);
  });
});
