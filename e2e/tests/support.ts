import { expect, test, type Page } from "@playwright/test";

export type Credentials = { username: string; password: string };

export const freshUser = (prefix: string): Credentials => ({
  username: `${prefix}-${Date.now()}`,
  password: `Pw-${Math.random().toString(36).slice(2)}-x9!`
});

export const submitKeycloakForm = (page: Page) =>
  page.locator('input[type="submit"], button[type="submit"]').first().click();

export async function register(page: Page, { username, password }: Credentials) {
  await page.goto("/");
  await page.getByRole("button", { name: "Sign in" }).click();
  await page.waitForURL(/\/auth\/realms\/fintracker\//);
  await page.getByRole("link", { name: "Create account" }).click();
  for (const [field, value] of [
    ["firstName", "End"],
    ["lastName", "ToEnd"],
    ["email", `${username}@example.test`],
    ["username", username],
    ["password", password],
    ["password-confirm", password]
  ]) {
    const input = page.locator(`input[name="${field}"]`);
    if (await input.count()) await input.fill(value);
  }
  await submitKeycloakForm(page);
  await page.waitForURL(/\/a\/\d+$/, { timeout: 15000 });
}

export function checklist() {
  let total = 0;
  const check = <T>(name: string, actual: T, detail?: string) => {
    total++;
    return expect.soft(actual, detail ? `${name}: ${detail}` : name);
  };
  const summary = () => {
    const failed = test.info().errors.length;
    const line = `${total - failed}/${total} checks passed`;
    test.info().annotations.push({ type: "checks", description: line });
    console.log(line);
  };
  return { check, summary };
}
