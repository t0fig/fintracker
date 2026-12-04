import { AxeBuilder } from "@axe-core/playwright";
import { expect, test } from "@playwright/test";
import { freshUser, register } from "./support.ts";

const PAGES = [
  "/",
  "/transactions",
  "/transactions?select=1",
  "/transactions?month=all",
  "/transactions/add",
  "/recurring",
  "/recurring/add",
  "/budgets",
  "/import",
  "/accounts",
  "/accounts/new",
  "/settings/categories",
  "/settings/categories?reorder=1",
  "/settings/categories/new",
  "/settings/tags"
];

const STATEMENT = Buffer.from(
  ["Bank statement", "Date,Description,Amount", "11/02/2026,Shop,-4.20", "13/45/2026,Typo,-1.00"]
    .map((line) => `${line}\n`)
    .join("")
);

test("the main pages have no axe violations, light and dark, desktop and phone", async ({
  page
}) => {
  test.setTimeout(15 * 60_000);
  const audit = (label: string) =>
    test.step(label, async () => {
      const { violations } = await new AxeBuilder({ page })
        .withTags(["wcag2a", "wcag2aa", "wcag21aa", "wcag22aa"])
        .analyze();
      expect
        .soft(
          violations.map(
            (v) =>
              `${v.id} | ${v.impact} | ${v.help} | ${v.nodes
                .slice(0, 3)
                .map((node) => node.target.join(" "))
                .join(", ")}`
          ),
          label
        )
        .toEqual([]);
    });
  const setTheme = (theme: string) =>
    page.evaluate((value) => localStorage.setItem("theme", value), theme);
  const importSteps = async (label: string) => {
    await page.goto("/import");
    await page
      .locator('form[action="?/preview"] input[name="file"]')
      .setInputFiles({ name: "statement.csv", mimeType: "text/csv", buffer: STATEMENT });
    await page.getByRole("button", { name: "Next: columns" }).click();
    await page.getByRole("heading", { name: "Match the columns" }).waitFor();
    await audit(`${label} import columns`);
    await page.locator("details", { hasText: "Column names are on line" }).locator("summary").click();
    await audit(`${label} import header lines`);
    await page.getByRole("button", { name: "Next: check the rows" }).click();
    await page.getByRole("heading", { name: "Check the rows" }).waitFor();
    await audit(`${label} import check`);
  };

  for (const theme of ["light", "dark"]) {
    await page.goto("/");
    await setTheme(theme);
    await page.goto("/");
    await audit(`${theme} landing signed out`);
    await page.getByRole("button", { name: "Sign in" }).click();
    await page.waitForURL(/\/auth\/realms\/fintracker\//);
    await audit(`${theme} sign in`);
    expect
      .soft(
        await page
          .locator(".kc-card")
          .evaluate((card) => getComputedStyle(card).borderRadius)
          .catch(() => "no card"),
        `${theme} sign in uses the app's theme`
      )
      .toBe("14px");
    await page.getByRole("link", { name: "Create account" }).click();
    await page.locator("#kc-register-form").waitFor();
    await audit(`${theme} register`);
  }

  await register(page, freshUser("a11y"));

  for (const [width, height] of [
    [1400, 900],
    [390, 844]
  ]) {
    await page.setViewportSize({ width, height });
    for (const theme of ["light", "dark"]) {
      await setTheme(theme);
      for (const path of PAGES) {
        await page.goto(path);
        await audit(`${width}px ${theme} ${path}`);
      }
      await page.goto("/transactions");
      await page.getByRole("link", { name: "Add transaction", exact: true }).first().click();
      await page.getByRole("dialog").waitFor();
      await page.waitForTimeout(300);
      await audit(`${width}px ${theme} dialog`);
      await page.keyboard.press("Escape");
      await importSteps(`${width}px ${theme}`);
    }
  }
});
