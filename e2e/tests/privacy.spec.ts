import { AxeBuilder } from "@axe-core/playwright";
import { expect, test } from "@playwright/test";
import { checklist } from "./support.ts";

test("the landing page links a privacy page that names who to contact", async ({
  page,
}) => {
  const { check, summary } = checklist();

  // The suite runs this right after the demo, which can empty nginx's per-address
  // burst allowance; wait until the edge answers again instead of reading a 429 page.
  // The browser loads the page, since only it trusts the stack's local CA.
  await expect
    .poll(async () => (await page.goto("/"))?.status(), {
      timeout: 30_000,
    })
    .not.toBe(429);
  await page.getByRole("link", { name: "Privacy", exact: true }).click();
  await page.waitForURL(/\/privacy$/);
  await check(
    "the page has its heading",
    page.getByRole("heading", { level: 1, name: "Privacy" }),
  ).toBeVisible();
  const responsible = page.locator('section[aria-labelledby="who"]');
  await check(
    "it names a contact address",
    responsible.locator('a[href^="mailto:"]'),
  ).toHaveCount(1);
  await check(
    "it covers the server logs",
    page.getByText("Server logs."),
  ).toBeVisible();
  await check("it covers the demo", page.getByText("The demo.")).toBeVisible();
  await check(
    "it says how long logs are kept",
    page.getByText(/deleted after \d+ days/),
  ).toBeVisible();

  for (const theme of ["light", "dark"]) {
    await page.addInitScript(
      (value) => localStorage.setItem("theme", value),
      theme,
    );
    await page.goto("/privacy");
    const { violations } = await new AxeBuilder({ page })
      .withTags(["wcag2a", "wcag2aa", "wcag21aa", "wcag22aa"])
      .analyze();
    check(
      `no axe violations, ${theme}`,
      violations.map((v) => `${v.id}: ${v.help}`),
    ).toEqual([]);
  }

  summary();
});
