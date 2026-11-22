import { describe, expect, it } from "vitest";
import { parseApiError } from "./apiError";

const body = (message: string) =>
  JSON.stringify({ status: 400, message, timestamp: 1767225600000 });

describe("parseApiError", () => {
  it("returns the message of an ErrorDTO body", () => {
    expect(parseApiError(body("Tag with name food already exists!"))).toBe(
      "Tag with name food already exists!"
    );
  });

  // test.fails: the assertion states correct behaviour and is expected to
  // fail while the known-issues row stands. Fixing the defect turns it red.
  it.fails("keeps a message containing a comma, known-issues S3: split on the first comma", () => {
    expect(parseApiError(body("Field separator must be one of: a, b"))).toBe(
      "Field separator must be one of: a, b"
    );
  });

  it.fails("keeps a message containing a colon, known-issues S3: split on the first colon", () => {
    expect(parseApiError(body("Invalid date: 31.02.2026"))).toBe("Invalid date: 31.02.2026");
  });

  it.fails("does not throw on an empty body, known-issues S3: no guard", () => {
    expect(() => parseApiError("")).not.toThrow();
  });

  it.fails("does not throw on an HTML error page, known-issues S3: no guard", () => {
    expect(() => parseApiError("<html><body>502 Bad Gateway</body></html>")).not.toThrow();
  });
});
