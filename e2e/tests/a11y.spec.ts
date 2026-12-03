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
  "/import",
  "/accounts",
  "/accounts/new",
  "/settings/categories",
  "/settings/categories?reorder=1",
  "/settings/categories/new",
  "/settings/tags"
];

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

  for (const theme of ["light", "dark"]) {
    await page.goto("/");
    await setTheme(theme);
    await page.goto("/");
    await audit(`${theme} landing signed out`);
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
    }
  }
});
