import { AxeBuilder } from "@axe-core/playwright";
import { expect, test } from "@playwright/test";
import { checklist } from "./support.ts";

test("a visitor starts a private demo, finds a year of data and ends it", async ({ page }) => {
  const { check, summary } = checklist();

  await page.goto("/");
  await check(
    "the landing preview is a button that starts the demo",
    page.locator('form[action="/demo"]').getByRole("button", { name: "Open the live demo" })
  ).toBeVisible();
  await page.getByRole("button", { name: "Try the demo" }).click();
  await page.waitForURL(/\/a\/\d+$/, { timeout: 30_000 });
  const home = page.url();

  const banner = page.getByRole("complementary", { name: "Demo" });
  await check("the banner says it is a demo and when it ends", banner).toContainText(
    /This is a private demo\. It ends in (1 h \d+ min|2 h), then everything in it is deleted\. Please do not enter real bank data\./
  );
  await check("Home leads with the month's net", page.getByText("Net this month")).toBeVisible();
  await check(
    "rent and the salary are coming up",
    page.locator('section[aria-labelledby="upcoming-heading"]')
  ).toContainText(/Rent|Acme Corp/);
  await check(
    "a budget is over its limit",
    page.locator('section[aria-labelledby="where-heading"]')
  ).toContainText("Over the limit");
  await check(
    "three transactions wait for a category",
    page.getByText("3 transactions need a category")
  ).toBeVisible();

  await page.goto(`${home}/transactions?month=all&q=Hotel+Lisboa`);
  await check("the year of data is listed", page.getByText("Hotel Lisboa").first()).toBeVisible();

  for (const theme of ["light", "dark"]) {
    await page.evaluate((value) => localStorage.setItem("theme", value), theme);
    await page.goto(home);
    const { violations } = await new AxeBuilder({ page })
      .withTags(["wcag2a", "wcag2aa", "wcag21aa", "wcag22aa"])
      .analyze();
    check(
      `${theme} demo Home has no axe violations`,
      violations.map((v) => `${v.id} | ${v.nodes.map((n) => n.target.join(" ")).join(", ")}`)
    ).toEqual([]);
    check(
      `${theme} demo Home hides no table with sr-only, whose clip leaves its caption painted`,
      await page.evaluate(() =>
        [...document.querySelectorAll(".sr-only")]
          .filter((el) => getComputedStyle(el).display.includes("table"))
          .map((el) => el.textContent?.trim().slice(0, 40))
      )
    ).toEqual([]);
  }

  await banner.getByRole("button", { name: "End demo" }).click();
  await page.waitForURL((url) => url.pathname === "/");
  await check(
    "ending returns to the landing page, signed out",
    page.getByRole("button", { name: "Try the demo" })
  ).toBeVisible();
  await page.goto(home);
  check("the demo account is gone with the session", new URL(page.url()).pathname).toBe("/");

  summary();
});
