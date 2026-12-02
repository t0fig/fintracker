import { describe, expect, it } from "vitest";
import { ACCOUNT_SCOPED } from "#lib/utils/accountScope.ts";

describe("ACCOUNT_SCOPED", () => {
  it("matches every resource that lives under an account", () => {
    for (const path of [
      "/transactions?size=5",
      "/transactions/7",
      "/categories",
      "/categories/order",
      "/tags/3",
      "/repetitions",
      "/dashboard?start=2026-12-01",
      "/imports/bank/check",
      "/csv",
      "/csv/export",
      "/report?q=x"
    ]) {
      expect(ACCOUNT_SCOPED.test(path), path).toBe(true);
    }
  });

  it("leaves the user and account endpoints alone", () => {
    for (const path of ["/user", "/user/current-account", "/accounts", "/accounts/4", "/tagsx"]) {
      expect(ACCOUNT_SCOPED.test(path), path).toBe(false);
    }
  });
});
