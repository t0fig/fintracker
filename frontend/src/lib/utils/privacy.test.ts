import { describe, expect, it } from "vitest";
import { privacyNotice } from "#lib/utils/privacy.ts";

const complete = {
  controller: "Jane Doe",
  contact: "privacy@example.com",
  processors: "Example Hosting GmbH runs the server.",
  logDays: "14",
  authority: "the data protection authority"
};

describe("privacyNotice", () => {
  it("returns the notice when every required value is set", () => {
    expect(privacyNotice(complete)).toEqual({
      controller: "Jane Doe",
      contact: "privacy@example.com",
      processors: "Example Hosting GmbH runs the server.",
      logDays: 14,
      authority: "the data protection authority"
    });
  });

  it("trims the values", () => {
    expect(privacyNotice({ ...complete, controller: "  Jane Doe \n" })?.controller).toBe(
      "Jane Doe"
    );
  });

  it.each(["controller", "contact", "processors", "logDays"] as const)(
    "is null when %s is missing or blank",
    (key) => {
      expect(privacyNotice({ ...complete, [key]: undefined })).toBeNull();
      expect(privacyNotice({ ...complete, [key]: "  " })).toBeNull();
    }
  );

  it.each(["0", "-3", "1.5", "two weeks"])("is null when the log days are %s", (logDays) => {
    expect(privacyNotice({ ...complete, logDays })).toBeNull();
  });

  it("leaves the authority out when it is not set", () => {
    expect(privacyNotice({ ...complete, authority: undefined })?.authority).toBe("");
  });
});
