import { readFileSync } from "node:fs";
import { expect, test, type Locator, type Page } from "@playwright/test";

const docs = "../docs/screenshots";
const landing = "../frontend/static/landing";
const landingPage = "../frontend/src/routes/+page.svelte";
const HIDE_BANNER = 'aside[aria-label="Demo"] { display: none !important; }';
const MARGIN = 24;
// Narrower than the 16px gap between Home's cards, so no neighbour shows.
const LANDING_MARGIN = 12;

test.use({ viewport: { width: 1100, height: 900 }, deviceScaleFactor: 2 });

async function settle(page: Page) {
  await expect(page.getByRole("heading", { name: "Too many requests" })).toHaveCount(0);
  await page.waitForLoadState("networkidle");
  await expect
    .poll(() =>
      page.evaluate(() => [...document.images].every((i) => i.complete && i.naturalWidth > 0))
    )
    .toBe(true);
  await page.waitForTimeout(1000);
}

async function open(page: Page, url: string, theme: "light" | "dark") {
  await page.evaluate((value) => localStorage.setItem("theme", value), theme);
  await page.goto(url);
  await page.addStyleTag({ content: HIDE_BANNER });
  await settle(page);
}

async function shootTo(page: Page, last: Locator, path: string) {
  const box = (await last.boundingBox())!;
  await page.screenshot({
    path,
    fullPage: true,
    clip: { x: 0, y: 0, width: page.viewportSize()!.width, height: Math.ceil(box.y + box.height + MARGIN) }
  });
}

test("README screenshots and the landing preview, from one demo", async ({ page }) => {
  test.setTimeout(120_000);
  await page.addInitScript(() => localStorage.setItem("nav", "expanded"));

  await page.goto("/");
  await page.evaluate(() => localStorage.setItem("theme", "light"));
  await page.goto("/");
  await page.getByRole("button", { name: "Sign in" }).click();
  await page.waitForURL(/\/auth\/realms\/fintracker\//);
  await page.setViewportSize({ width: 1100, height: 700 });
  await settle(page);
  await page.screenshot({ path: `${docs}/sign-in-light.png` });
  await page.setViewportSize({ width: 1100, height: 900 });

  await page.goto("/");
  await page.getByRole("button", { name: "Try the demo" }).click();
  await page.waitForURL(/\/a\/\d+$/, { timeout: 30_000 });
  const home = page.url();

  await open(page, home, "light");
  await shootTo(
    page,
    page.locator('section[aria-labelledby="months-heading"]'),
    `${docs}/home-light.png`
  );

  await page.goto(`${home}/import`);
  const csv = [
    "Date,Description,Amount",
    "11/28/2026,Lidl,-23.40",
    "11/27/2026,Bistro Central,-41.50",
    "11/26/2026,City Transit,-2.90",
    "11/24/2026,Book Nook,-18.00",
    "11/21/2026,Pharmacy,-12.30",
    "11/19/2026,Refund Amazon,19.99",
    "13/45/2026,Typo,-1.00"
  ].join("\n");
  await page
    .locator('form[action="?/preview"] input[name="file"]')
    .setInputFiles({ name: "statement.csv", mimeType: "text/csv", buffer: Buffer.from(csv) });
  await page.getByRole("button", { name: "Next: columns" }).click();
  await page.getByRole("button", { name: "Next: check the rows" }).click();
  await page.getByRole("heading", { name: "Check the rows" }).waitFor();
  await page.addStyleTag({ content: HIDE_BANNER });
  await settle(page);
  await shootTo(
    page,
    page.getByRole("button", { name: /^Import \d+ transactions$/ }),
    `${docs}/import-check-light.png`
  );

  await open(page, `${home}/budgets`, "dark");
  await shootTo(
    page,
    page.locator('section[aria-labelledby="limits-heading"]'),
    `${docs}/budgets-dark.png`
  );

  // The landing preview leaves out every date (the month heading, "Coming up"),
  // so it does not look frozen in a later month. Its size must match the
  // width and height the landing page reserves for it.
  await page.setViewportSize({ width: 1280, height: 900 });
  const reserved = readFileSync(landingPage, "utf8").match(/height="(\d+)"[^>]*width="896"/);
  for (const theme of ["light", "dark"] as const) {
    await open(page, home, theme);
    const content = (await page.locator("#main > div.max-w-4xl").boundingBox())!;
    const first = (await page.locator('section[aria-label="This month"]').boundingBox())!;
    const last = (await page.locator('section[aria-labelledby="months-heading"]').boundingBox())!;
    const top = first.y - LANDING_MARGIN;
    const height = Math.round(last.y + last.height + LANDING_MARGIN - top);
    expect(content.width, "the Home content column").toBe(896);
    expect(height, "the height reserved in +page.svelte").toBe(Number(reserved?.[1]));
    await page.screenshot({
      path: `${landing}/dashboard-${theme}.jpg`,
      type: "jpeg",
      quality: 88,
      fullPage: true,
      clip: { x: content.x, y: top, width: 896, height }
    });
  }

  await page.setViewportSize({ width: 390, height: 844 });
  await open(page, home, "dark");
  await page.screenshot({ path: `${docs}/home-phone-dark.png` });

  await page.setViewportSize({ width: 1100, height: 900 });
  await page.goto(home);
  await page
    .getByRole("complementary", { name: "Demo" })
    .getByRole("button", { name: "End demo" })
    .click();
  await page.waitForURL((url) => url.pathname === "/");
});
