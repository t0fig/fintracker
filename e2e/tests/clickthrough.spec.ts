import { execSync } from "node:child_process";
import { readFileSync } from "node:fs";
import { test, type Download, type Locator, type Page, type Request } from "@playwright/test";
import { checklist, freshUser, register, submitKeycloakForm } from "./support.ts";

// Entity names and spellings the screens must not show; the screen words are in AGENTS.md.
const BANNED =
  /\b(Payee|Memo|Expense|Expenses|Uncategorised|Colour|categorised|Money out|Money in)\b/;

test("a fresh user clicks through every page", async ({
  page,
  context,
  browser,
  baseURL
}, testInfo) => {
  test.setTimeout(15 * 60_000);
  const H = (baseURL ?? "").replace(/\/$/, "");
  // The signed-in account's base address, <H>/a/<id>, set on register.
  let A = "";
  const timezoneId = testInfo.project.use.timezoneId ?? "UTC";
  const TODAY = new Intl.DateTimeFormat("en-CA", { timeZone: timezoneId }).format(new Date());
  const MONTH_START = `${TODAY.slice(0, 8)}01`;
  const THIS_MONTH = new Date().toLocaleString("en-US", {
    month: "long",
    year: "numeric",
    timeZone: timezoneId
  });
  const { username: user, password } = freshUser("e2e");
  const { check, summary } = checklist();

  const consoleErrors: string[] = [];
  const badResponses: string[] = [];
  const dialogs: string[] = [];
  let expectingRejection = false;
  page.on("console", (m) => {
    if (m.type() === "error" && !expectingRejection) consoleErrors.push(m.text());
  });
  page.on("pageerror", (e) => consoleErrors.push(e.message));
  page.on("response", (r) => {
    if (r.status() >= 500) badResponses.push(`${r.status()} ${r.url()}`);
  });
  page.on("dialog", (d) => {
    dialogs.push(d.message());
    return d.accept();
  });
  const bannedSeen = new Set<string>();
  const scanWords = async () => {
    const text = await page.evaluate(() => document.body?.innerText ?? "").catch(() => "");
    const hit = text.match(BANNED);
    if (hit && !page.url().includes("/auth/")) {
      bannedSeen.add(`${hit[0]} on ${new URL(page.url()).pathname}`);
    }
  };
  page.on("load", scanWords);
  const positionOf = async (locator: Locator) =>
    Math.round((await locator.boundingBox())?.y ?? -1);

  // A step that throws is one failed check, and the next step still runs on the same page.
  const step = (name: string, body: () => Promise<void>) =>
    test.step(name, async () => {
      try {
        await body();
        await scanWords();
      } catch (error) {
        check(name, () => {
          throw error;
        }).not.toThrow();
        const shot = await page.screenshot({ fullPage: true }).catch(() => null);
        if (shot) await testInfo.attach(`fail-${name}`, { body: shot, contentType: "image/png" });
      }
    });

  const rowText = async (text: string) =>
    (
      await page
        .getByText(text)
        .first()
        .locator("xpath=ancestor::*[self::tr or self::li][1]")
        .innerText()
    )
      .replace(/\s+/g, " ")
      .trim();
  const notice = () =>
    page
      .locator(".notice")
      .last()
      .innerText({ timeout: 5000 })
      .catch(() => "");
  const deleteThrough = async (scope: Locator) => {
    await scope.getByRole("button", { name: "Delete", exact: true }).click();
    const confirm = page.getByRole("alertdialog");
    if (await confirm.waitFor({ timeout: 1500 }).then(
      () => true,
      () => false
    )) {
      await confirm.getByRole("button", { name: /^Delete/ }).click();
    }
  };
  const signInForm = async (wrongFirst = false) => {
    if (wrongFirst) {
      await page.locator('input[name="username"]').fill(user);
      await page.locator('input[name="password"]').fill(password + "-wrong");
      await submitKeycloakForm(page);
      await check(
        "failed sign-in mentions the lockout",
        page.locator("#input-error, .kc-feedback-text, [id*=error]").first()
      ).toContainText(/After 10 failed attempts/, { useInnerText: true });
    }
    await page.locator('input[name="username"]').fill(user);
    await page.locator('input[name="password"]').fill(password);
    await submitKeycloakForm(page);
    await page.waitForURL((url) => url.origin === H, { timeout: 15000 });
  };

  await step("register", async () => {
    await register(page, { username: user, password });
    A = page.url();
    await check(
      "register and land on the account's Home",
      page.getByRole("button", { name: "User menu" })
    ).toBeVisible();
    await check(
      "a new user's Home shows first steps",
      page.getByRole("heading", { name: "Get started" })
    ).toBeVisible();
    await check(
      "API accepts the token (current account shown)",
      page.getByRole("button", { name: /switch account$/ })
    ).toBeVisible();
  });

  await step("no token in page", async () => {
    check("no JWT in page source", (await page.content()).includes("eyJ")).toBe(false);
    const session = (await context.cookies(H)).find((c) => c.name === "__Host-fintracker-session");
    check("session cookie flags", {
      httpOnly: session?.httpOnly,
      secure: session?.secure,
      sameSite: session?.sameSite
    }).toEqual({ httpOnly: true, secure: true, sameSite: "Lax" });
    check("session cookie has no fixed expiry", session?.expires).toBe(-1);
  });

  for (const [label, path, heading] of [
    ["Transactions", "/transactions", "Transactions"],
    ["Recurring", "/recurring", "Recurring"],
    ["Budgets", "/budgets", "Budgets"],
    ["Settings", "/settings", "Settings"]
  ]) {
    await step(`nav ${label}`, async () => {
      await page.goto(H + "/");
      await page
        .getByRole("navigation", { name: "Main" })
        .getByRole("link", { name: label, exact: true })
        .click();
      await page.waitForURL(A + path);
      await page
        .getByRole("heading", { level: 1 })
        .filter({ hasText: heading })
        .waitFor()
        .catch(() => {});
      const h1 = await page.getByRole("heading", { level: 1 }).innerText();
      const title = await page.title();
      check(`nav ${label}: heading and title`, {
        h1,
        titleStart: title.slice(0, heading.length)
      }).toEqual({ h1: heading, titleStart: heading });
    });
  }

  await step("settings sections and old addresses", async () => {
    await page.goto(A + "/settings");
    await check(
      "one settings page with Account, Tags and Categories",
      page.getByRole("navigation", { name: "Sections" }).getByRole("link")
    ).toHaveText(["Account", "Tags", "Categories"], { useInnerText: true });
    for (const [old, now] of [
      ["/tags", "/settings#tags"],
      ["/settings/tags", "/settings#tags"],
      ["/settings/categories", "/settings#categories"]
    ]) {
      await page.goto(H + old);
      check(`${old} redirects to ${now}`, page.url()).toBe(A + now);
    }
    for (const old of ["/accounts", "/settings/accounts"]) {
      await page.goto(H + old);
      check(`${old} opens the current account's settings`, page.url()).toMatch(/\/accounts\/\d+$/);
    }
    await check("nothing in the menu is marked as coming", page.getByText("Soon")).toHaveCount(0);
    await check(
      "import is not a main menu item",
      page.getByRole("navigation", { name: "Main" }).getByRole("link", { name: "Import" })
    ).toHaveCount(0);
  });

  await step("menus", async () => {
    await page.goto(A + "/transactions");
    await page.getByRole("button", { name: "User menu" }).click();
    await check(
      "user menu shows who is signed in",
      page.getByText(`Signed in as ${user}`)
    ).toBeVisible();
    await page.keyboard.press("Escape");
    await check("Escape closes the menu", page.getByRole("button", { name: "Sign out" })).toBeHidden();
  });

  await step("add tag", async () => {
    await page.goto(A + "/settings");
    await page.getByPlaceholder("New tag").fill("groceries");
    await page.getByRole("button", { name: "Add tag" }).click();
    await page.getByText("#groceries").first().waitFor({ timeout: 5000 });
    check("add tag with a success notice", await notice()).toBe("Tag added.");
    await check(
      "the notice is a toast in the status region",
      page.getByRole("status").getByText("Tag added.")
    ).toHaveCount(1);
    await page.getByPlaceholder("New tag").fill("food");
    await page.getByRole("button", { name: "Add tag" }).click();
    await page.getByText("#food").waitFor({ timeout: 5000 });
    await page.getByRole("link", { name: "Rename groceries" }).click();
    await page.getByLabel("New name for groceries").fill("Food");
    await page.getByRole("button", { name: "Save", exact: true }).click();
    const merge = page.getByRole("alertdialog");
    await merge.waitFor({ timeout: 5000 });
    await check("renaming into an existing tag offers a merge", merge).toContainText(
      /A tag named food exists/,
      { useInnerText: true }
    );
    await merge.getByRole("button", { name: "Merge" }).click();
    await page.getByText("Tags merged.").waitFor({ timeout: 5000 });
    check("the merge leaves one tag", {
      groceries: await page.getByText("#groceries").count(),
      food: await page.getByText("#food").count()
    }).toEqual({ groceries: 0, food: 1 });
    await page.getByRole("link", { name: "Rename food" }).click();
    await page.getByLabel("New name for food").fill("groceries");
    await page.getByRole("button", { name: "Save", exact: true }).click();
    await page.getByText("Tag renamed.").waitFor({ timeout: 5000 });
    await check("a free name renames it", page.getByText("#groceries")).toHaveCount(1);
  });

  await step("add transaction", async () => {
    await page.goto(A + "/transactions");
    await page.getByRole("link", { name: "Add transaction", exact: true }).first().click();
    await page.waitForURL(/\/transactions\/add(\?|$)/);
    const dialog = page.getByRole("dialog", { name: "Add transaction" });
    await check("Add opens a dialog over the list with its own address", dialog).toBeVisible();
    await dialog.locator('input[name="payee"]').fill("Coffee beans");
    await dialog.locator('input[name="amount"]').fill("12.34");
    await dialog.locator('input[name="date"]').fill(TODAY);
    await dialog.getByText("Income", { exact: true }).click();
    await dialog.getByRole("button", { name: "Add transaction", exact: true }).click();
    await page.waitForURL(/\/transactions(\?|$)/);
    check("saving closes the dialog with a notice", {
      notice: await notice(),
      dialogOpen: await dialog.isVisible()
    }).toEqual({ notice: "Transaction added.", dialogOpen: false });
    check("the notice parameter leaves the address", page.url()).not.toContain("saved=");
    check("listed with its category and a signed amount", await rowText("Coffee beans")).toMatch(
      /^(?!.*Uncategorized).*Coffee beans \+\$12\.34/
    );
  });

  await step("dialog behaviour", async () => {
    await page.goto(A + "/transactions");
    await page.keyboard.press("Tab");
    check(
      "the first Tab reaches a skip link",
      await page.evaluate(() => document.activeElement?.textContent?.trim())
    ).toBe("Skip to content");
    await page.keyboard.press("Enter");
    check(
      "the skip link moves focus to the content",
      await page.evaluate(() => document.activeElement?.id)
    ).toBe("main");
    await page.goto(A + "/transactions");
    const opener = page.getByRole("link", { name: "Add transaction", exact: true }).first();
    await opener.click();
    const dialog = page.getByRole("dialog", { name: "Add transaction" });
    await dialog.waitFor();
    check(
      "focus moves into the dialog",
      await dialog.evaluate((element) => element.contains(document.activeElement))
    ).toBe(true);
    await page.keyboard.press("Escape");
    await page.waitForURL(A + "/transactions");
    await check("Escape closes the dialog and restores the address", dialog).toBeHidden();
    await check("closing returns focus to what opened it", opener).toBeFocused();
    await opener.click();
    await dialog.waitFor();
    await page.goBack();
    await page.waitForURL(A + "/transactions");
    await check("Back closes the dialog", dialog).toBeHidden();
    await opener.click();
    await dialog.locator('input[name="payee"]').fill("Too big");
    await dialog.locator('input[name="amount"]').fill("1e18");
    await dialog.locator('input[name="date"]').fill(TODAY);
    const header = dialog.getByRole("heading", { level: 2 });
    await page.waitForTimeout(300);
    const headerBefore = await positionOf(header);
    expectingRejection = true;
    await dialog
      .locator("form")
      .first()
      .evaluate((form) => form.setAttribute("novalidate", ""));
    await dialog.getByRole("button", { name: "Add transaction", exact: true }).click();
    await dialog.locator(".field-error").first().waitFor({ timeout: 5000 });
    expectingRejection = false;
    check("a rejected save keeps the dialog open with the message", page.url()).toMatch(
      /\/transactions\/add(\?|$)/
    );
    check("field messages do not move the dialog", await positionOf(header)).toBe(headerBefore);
    check(
      "the focus goes to the first field to fix",
      await dialog.evaluate(
        (element) => element.querySelector('[aria-invalid="true"]') === document.activeElement
      )
    ).toBe(true);
    await page.keyboard.press("Escape");
    const discard = page.getByRole("alertdialog");
    await discard.waitFor({ timeout: 3000 });
    await check("closing a dialog with typed input asks first", discard).toContainText(
      /Discard your changes/,
      { useInnerText: true }
    );
    await discard.getByRole("button", { name: "Keep editing" }).click();
    await check(
      "keep editing leaves the input",
      dialog.locator('input[name="payee"]')
    ).toHaveValue("Too big");
    await dialog.getByRole("button", { name: "Cancel" }).click();
    await page.getByRole("alertdialog").getByRole("button", { name: "Discard" }).click();
    await page.waitForURL(A + "/transactions");
    await page.goto(A + "/transactions/add");
    check("a deep link renders the full page", {
      h1: await page.getByRole("heading", { level: 1 }).innerText(),
      dialogs: await page.getByRole("dialog").count()
    }).toEqual({ h1: "Add transaction", dialogs: 0 });
    await page.setViewportSize({ width: 390, height: 844 });
    await page.goto(A + "/transactions");
    await page.getByRole("link", { name: "Add transaction", exact: true }).first().click();
    await dialog.waitFor();
    await page.waitForTimeout(300);
    const box = await dialog.boundingBox();
    check(
      "on a phone the dialog is a bottom sheet",
      box && { bottom: Math.round(box.y + box.height), width: Math.round(box.width) }
    ).toEqual({ bottom: 844, width: 390 });
    await page.keyboard.press("Escape");
    await page.setViewportSize({ width: 1400, height: 900 });
  });

  await step("validation error", async () => {
    await page.goto(A + "/transactions/add");
    await page
      .locator("input[required]")
      .evaluateAll((els) => els.forEach((el) => el.removeAttribute("required")));
    await page.locator('input[name="amount"]').evaluate((el) => el.removeAttribute("min"));
    await page.locator('input[name="payee"]').fill("Kept name");
    await page.locator('input[name="amount"]').fill("-5");
    await page.locator('input[name="date"]').fill("");
    expectingRejection = true;
    const [response] = await Promise.all([
      page.waitForResponse(
        (r) => r.request().method() === "POST" && r.url().includes("/transactions/add")
      ),
      page.getByRole("button", { name: "Add transaction", exact: true }).click()
    ]);
    await page.waitForLoadState("networkidle");
    expectingRejection = false;
    check("invalid form rejected with field messages", {
      status: response.status(),
      invalidFields: await page.locator('[aria-invalid="true"]').count(),
      hasMessage: (await page.locator(".field-error").count()) > 0
    }).toEqual({ status: 400, invalidFields: 2, hasMessage: true });
    await check(
      "input kept after a rejection",
      page.locator('input[name="payee"]')
    ).toHaveValue("Kept name");
    await page.goto(A + "/transactions/add");
    await check(
      "a new transaction defaults to today",
      page.locator('input[name="date"]')
    ).toHaveValue(TODAY);
    await check(
      "forms use the app's own validation once JavaScript runs",
      page.locator("form[method=post]").first()
    ).toHaveJSProperty("noValidate", true);
    expectingRejection = true;
    await page.getByRole("button", { name: "Add transaction", exact: true }).click();
    await page.locator(".field-error").first().waitFor({ timeout: 5000 });
    expectingRejection = false;
    await check(
      "an empty form shows the app's messages, not a browser bubble",
      page.getByText("Enter a name.")
    ).toHaveCount(1);
    await page.locator('input[name="payee"]').fill("Precise");
    await page.locator('input[name="amount"]').fill("12.345");
    expectingRejection = true;
    await page.getByRole("button", { name: "Add transaction", exact: true }).click();
    await check(
      "an amount with three decimals is refused, not rounded",
      page.getByText("Use at most 2 decimal places.")
    ).toBeVisible();
    expectingRejection = false;
  });

  await step("modify transaction", async () => {
    await page.goto(A + "/transactions");
    await page.getByRole("link", { name: /^Coffee beans,/ }).click();
    await page.waitForURL(/\/transactions\/modify\/\d+/);
    const dialog = page.getByRole("dialog", { name: "Edit transaction" });
    await check(
      "a row opens its transaction in a dialog",
      dialog.locator('input[name="date"]')
    ).toHaveValue(TODAY);
    await dialog.locator('input[name="amount"]').fill("13.00");
    const heading = page.getByRole("heading", { level: 2 }).first();
    const before = await positionOf(heading);
    await dialog.getByRole("button", { name: "Save", exact: true }).click();
    await page.waitForURL(/\/transactions(\?|$)/);
    check("saving closes it with a notice", await notice()).toBe("Transaction saved.");
    check("the notice does not push the list", await positionOf(heading)).toBe(before);
    check("modified transaction is listed", await rowText("Coffee beans")).toMatch(/\+\$13\.00/);
    await page.getByRole("link", { name: /^Coffee beans,/ }).click();
    await dialog.waitFor();
    await page.keyboard.press("Escape");
    await dialog.waitFor({ state: "detached" });
    await page.waitForTimeout(500);
    check(
      "a notice is shown once, not again when the next dialog closes",
      await page.getByText("Transaction saved.").count()
    ).toBeLessThanOrEqual(1);
    await page.getByRole("link", { name: /^Coffee beans,/ }).click();
    await dialog.waitFor();
    await dialog.locator('input[name="memo"], textarea[name="memo"]').fill("kept when offline");
    await page.route("**/transactions/modify/**", (route) =>
      route.request().method() === "POST" ? route.abort() : route.continue()
    );
    expectingRejection = true;
    await dialog.getByRole("button", { name: "Save", exact: true }).click();
    const offline = await dialog
      .getByText(/Could not save/)
      .first()
      .waitFor({ timeout: 5000 })
      .then(
        () => true,
        () => false
      );
    expectingRejection = false;
    await page.unroute("**/transactions/modify/**");
    check("a save that cannot reach the server keeps the dialog and the typed text", {
      message: offline,
      open: await dialog.isVisible(),
      memo: await dialog.locator('textarea[name="memo"]').inputValue()
    }).toEqual({ message: true, open: true, memo: "kept when offline" });
    await dialog.getByRole("button", { name: "Cancel" }).click();
    await page.getByRole("alertdialog").getByRole("button", { name: "Discard" }).click();
    await dialog.waitFor({ state: "detached" });
    await page.goto(A + "/transactions");
    const href = await page.getByRole("link", { name: /^Coffee beans,/ }).getAttribute("href");
    await page.goto(new URL(href ?? "", page.url()).href);
    await check(
      "nav marks the section of a sub-page",
      page.getByRole("link", { name: "Transactions", exact: true }).first()
    ).toHaveAttribute("aria-current", "true");
    check(
      "the edit page works on its own",
      await page.getByRole("heading", { level: 1 }).innerText()
    ).toBe("Edit transaction");
  });

  await step("categories", async () => {
    await page.goto(A + "/settings");
    await page.getByRole("link", { name: "Add category" }).click();
    await page.waitForURL(A + "/settings/categories/new");
    await page.getByRole("button", { name: "Choose an icon" }).click();
    await page.getByRole("button", { name: "Use 🐾" }).click();
    await check("the icon picker fills the icon", page.locator('input[name="icon"]')).toHaveValue(
      "🐾"
    );
    await page.getByRole("dialog").locator('input[name="name"]').fill("Pets");
    await page.locator('input[name="group"]').fill("Other");
    await page.locator('label[title="teal"]').click();
    await page.getByRole("button", { name: "Add category" }).click();
    await page.waitForURL(/\/settings(\?|#|$)/);
    check("add a category with a notice", await notice()).toBe("Category added.");
    await check(
      "the category list has no per-row delete or move buttons",
      page
        .locator('section[aria-labelledby="categories"]')
        .getByRole("button", { name: /^(Delete|Move) / })
    ).toHaveCount(0);
    await page.getByRole("link", { name: "Reorder" }).click();
    await page.waitForURL(/reorder=1/);
    await page.getByRole("button", { name: "Move Pets up" }).click();
    await page.waitForTimeout(1500);
    check("a move shows no notice and keeps focus on the arrow", {
      notices: await page.getByText("Category moved.").count(),
      focus: await page.evaluate(() => document.activeElement?.getAttribute("aria-label"))
    }).toEqual({ notices: 0, focus: "Move Pets up" });
    await check(
      "the moved category is one place up",
      page.locator('section[aria-labelledby="group-Other"] li .font-medium')
    ).toHaveText(["Health", "Fees", "Pets", "Transfers"], { useInnerText: true });
    await page.getByRole("link", { name: "Done" }).click();
    await page.getByRole("link", { name: "Edit Pets" }).click();
    await page.waitForURL(/\/settings\/categories\/\d+/);
    await page.getByRole("dialog").locator('input[name="name"]').fill("Pet care");
    await page.getByRole("button", { name: "Save", exact: true }).click();
    await page.waitForURL(/\/settings(\?|#|$)/);
    await check(
      "edit a category in a dialog and return to the list",
      page.getByText("Category saved.")
    ).toBeVisible();

    await page.goto(A + "/transactions/add");
    await page.locator('input[name="payee"]').fill("Vet");
    await page.locator('input[name="amount"]').fill("40");
    await page.locator('input[name="date"]').fill(TODAY);
    await page.locator('select[name="category_id"]').selectOption({ label: "🐾 Pet care" });
    await page.getByText("Income", { exact: true }).click();
    check("income hides expense categories", {
      options: await page.locator('select[name="category_id"] option', { hasText: "Pet care" }).count(),
      value: await page.locator('select[name="category_id"]').inputValue()
    }).toEqual({ options: 0, value: "" });
    await page.getByText("Spending", { exact: true }).click();
    await page.locator('select[name="category_id"]').selectOption({ label: "🐾 Pet care" });
    await page.getByRole("button", { name: "Add transaction", exact: true }).click();
    await page.waitForURL(/\/transactions(\?|$)/);
    check("a transaction shows its category", await rowText("Vet")).toMatch(
      /Vet Pet care -\$40\.00/
    );

    await page.goto(A + "/settings");
    await page.getByRole("link", { name: "Edit Pet care" }).click();
    await page.waitForURL(/\/settings\/categories\/\d+/);
    await page.getByRole("button", { name: "Delete", exact: true }).click();
    const confirm = page.getByRole("alertdialog");
    await check("deleting a category asks in the app, naming what happens", confirm).toContainText(
      /Its transactions become uncategorized/,
      { useInnerText: true }
    );
    await confirm.getByRole("button", { name: "Keep" }).click();
    await check("keep leaves it", page.getByRole("dialog")).toHaveCount(1);
    await deleteThrough(page.getByRole("dialog"));
    await page.waitForURL(/\/settings(\?|#|$)/);
    check("delete a category after a confirm", await notice()).toBe("Category deleted.");
    await page.goto(A + "/transactions");
    await check(
      "its transaction becomes uncategorised",
      page.getByRole("link", { name: /^Vet, .*, uncategorized, edit$/ })
    ).toHaveCount(1);
    await page.getByRole("link", { name: /^Vet,/ }).click();
    await page.getByRole("dialog").getByRole("button", { name: "Delete", exact: true }).click();
    await page.waitForURL(/\/transactions(\?|$)/);
    await page.getByRole("link", { name: /^Vet,/ }).waitFor({ state: "detached", timeout: 5000 });
  });

  await step("known payee first", async () => {
    await page.goto(A + "/transactions/add");
    await page.locator('input[name="payee"]').fill("Coffee beans");
    await page.locator('input[name="amount"]').fill("2.50");
    await page.locator('input[name="date"]').fill(TODAY);
    check(
      "a known payee keeps its text after it fills the type",
      await page.locator('input[name="payee"]').inputValue()
    ).toBe("Coffee beans");
    await page.getByRole("button", { name: "Add transaction", exact: true }).click();
    await page.waitForURL(/\/transactions(\?|$)/, { timeout: 8000 });
    await check(
      "and the transaction is added",
      page.getByRole("link", { name: /^Coffee beans, \+\$2\.50/ })
    ).toHaveCount(1);
    await page.getByRole("link", { name: /^Coffee beans, \+\$2\.50/ }).click();
    await page.getByRole("dialog").getByRole("button", { name: "Delete", exact: true }).click();
    await page.getByRole("dialog").waitFor({ state: "detached" });
  });

  await step("missing transaction", async () => {
    expectingRejection = true;
    const response = await page.goto(A + "/transactions/modify/999999");
    expectingRejection = false;
    check("missing transaction is a 404 page", {
      status: response?.status(),
      h1: await page.getByRole("heading", { level: 1 }).innerText()
    }).toEqual({ status: 404, h1: "Not found" });
    await check(
      "its way out leads back to the list",
      page.getByRole("link", { name: "Back to transactions" })
    ).toHaveCount(1);
  });

  await step("account in the address", async () => {
    await page.goto(H + "/transactions?month=all");
    check("an old address opens under the saved account", page.url()).toBe(
      A + "/transactions?month=all"
    );
    expectingRejection = true;
    const response = await page.goto(H + "/a/999999/transactions");
    expectingRejection = false;
    check("an account the user does not own is a 404 page", {
      status: response?.status(),
      h1: await page.getByRole("heading", { level: 1 }).innerText()
    }).toEqual({ status: 404, h1: "Not found" });
    await check(
      "its way out stays in the user's own account",
      page.getByRole("link", { name: "Back to transactions" })
    ).toHaveJSProperty("href", A + "/transactions");
  });

  await step("recurring transaction", async () => {
    await page.goto(A + "/recurring/add");
    check("a new recurring transaction defaults to monthly from today", {
      frequency: await page.locator('select[name="frequencyType"]').inputValue(),
      start: await page.locator('input[name="startDate"]').inputValue()
    }).toEqual({ frequency: "monthly", start: TODAY });
    await page.locator('input[name="frequencyValue"]').fill("1");
    await page.locator('select[name="frequencyType"]').selectOption("monthly");
    await page.locator('input[name="startDate"]').fill(MONTH_START);
    await page.getByText("After a number of times", { exact: true }).click();
    await check(
      "ending radio selected by its label",
      page.locator('input[name="endingType"][value="count"]')
    ).toBeChecked();
    await page.locator('input[name="endingCount"]').fill("3");
    await check(
      "the schedule reads back in words",
      page.getByText(/^Every month, starting .+, 3 times\.$/)
    ).toHaveCount(1);
    await page.locator('input[name="payee"]').fill("Rent");
    await page.locator('input[name="amount"]').fill("800");
    await page.getByRole("button", { name: "Add recurring", exact: true }).click();
    await page.waitForURL(/\/recurring(\?|$)/);
    check("add redirects with a notice", await notice()).toBe("Recurring transaction added.");
    check("listed with its next occurrence first, then its schedule", await rowText("Rent")).toMatch(
      /Rent Next \w{3} \w{3} 1(, \d{4})? · every month · ends after 3 times -\$800\.00/
    );
    await page.getByRole("link", { name: /^Rent,/ }).click();
    await page.waitForURL(/\/recurring\/modify\/\d+/);
    check("repetition modify page loads it by id", {
      start: await page.locator('input[name="startDate"]').inputValue(),
      frequency: await page.locator('select[name="frequencyType"]').inputValue()
    }).toEqual({ start: MONTH_START, frequency: "monthly" });
    await page.goto(H + "/repetitions");
    check("the old address redirects", page.url()).toBe(A + "/recurring");
    check(
      "the page totals what goes out each month",
      await page.getByRole("definition").first().innerText()
    ).toMatch(/^\$800\.00/);
    await page.goto(A + "/transactions");
    check("it materialized its first occurrence", await page.getByText("Rent").count()).toBeGreaterThan(
      0
    );
    await page.getByRole("link", { name: /^Rent,/ }).first().click();
    await page.getByRole("dialog").getByRole("link", { name: "Make recurring" }).click();
    await page.waitForURL(/\/recurring\/add\?from=\d+/);
    const start = await page.locator('input[name="startDate"]').inputValue();
    check(
      "make recurring starts from the transaction, a month later",
      {
        payee: await page.locator('input[name="payee"]').inputValue(),
        amount: await page.locator('input[name="amount"]').inputValue(),
        startsAfterThisMonthStart: start > MONTH_START
      },
      start
    ).toEqual({ payee: "Rent", amount: "800", startsAfterThisMonthStart: true });
  });

  await step("bank statement", async () => {
    const us = (iso: string) => `${iso.slice(5, 7)}/${iso.slice(8, 10)}/${iso.slice(0, 4)}`;
    const previous = new Date(`${MONTH_START}T00:00:00Z`);
    previous.setUTCDate(0);
    const lastMonth28 = `${previous.toISOString().slice(0, 8)}28`;
    const lines = [
      "Fintracker Test Bank",
      "Account,Main",
      "Date,Description,Amount,Info",
      `${us(TODAY)},Café Lumière,-3.80,`,
      `${us(MONTH_START)},Rent,-800.00,Standing order`,
      `${us(lastMonth28)},Bank interest,0.00,`,
      `13/45/${TODAY.slice(0, 4)},Typo,-1.00,`,
      "Total,,-804.80,"
    ];
    const latin1 = Buffer.from(lines.join("\r\n") + "\r\n", "latin1");
    const uploadStatement = async () => {
      await page.goto(A + "/import");
      await page
        .locator('form[action="?/preview"] input[name="file"]')
        .setInputFiles({ name: "statement.csv", mimeType: "text/csv", buffer: latin1 });
      await page.getByRole("button", { name: "Next: columns" }).click();
      await page.getByText("5 rows found").waitFor({ timeout: 5000 });
    };
    await uploadStatement();
    await check(
      "a Windows-1252 statement is read correctly",
      page.getByRole("cell", { name: "Café Lumière" })
    ).toBeVisible();
    await check(
      "the header line is guessed past the preamble",
      page.getByText("Column names are on line 3.")
    ).toBeVisible();
    const pickHeader = async (line: number) => {
      const details = page.locator("details", { hasText: "Column names are on line" });
      if (!(await details.evaluate((element) => (element as HTMLDetailsElement).open))) {
        await details.locator("summary").click();
      }
      await details.getByRole("button", { name: new RegExp(`^Line ${line} `) }).click();
      await page.getByText(`Column names are on line ${line}.`).waitFor({ timeout: 5000 });
    };
    await pickHeader(1);
    await check("a picked header line sets the columns", page.getByText("7 rows found")).toBeVisible();
    await pickHeader(3);
    await page.getByText("5 rows found").waitFor({ timeout: 5000 });
    check("the mapping is guessed, month first for US dates", {
      payee: await page.locator('select[name="payee_column"]').inputValue(),
      amount: await page.locator('select[name="amount_column"]').inputValue(),
      dateFormat: await page.locator('select[name="date_format"]').inputValue(),
      decimalComma: await page.locator('input[name="decimal_comma"]').isChecked()
    }).toEqual({
      payee: "Description",
      amount: "Amount",
      dateFormat: "M/d/uuuu",
      decimalComma: false
    });
    const todayLabel = new Date(`${TODAY}T00:00:00Z`).toLocaleDateString("en-US", {
      month: "short",
      day: "numeric",
      year: "numeric",
      timeZone: "UTC"
    });
    await check(
      "the chosen date format shows how it reads the first date",
      page.locator('select[name="date_format"] option:checked')
    ).toHaveText(`${us(TODAY)} -> ${todayLabel}`);
    await page.getByRole("button", { name: "Next: check the rows" }).click();
    await page.getByRole("heading", { name: "Check the rows" }).waitFor({ timeout: 5000 });
    await check(
      "the check marks each row before anything is written",
      page.locator("table tbody td:last-child")
    ).toHaveText(["New", "Already in the account", "Zero amount"], { useInnerText: true });
    await check(
      "rows that do not parse are listed by line instead of failing the file",
      page.getByRole("list", { name: "Skipped" }).getByRole("listitem")
    ).toHaveText([
      `Line 7: 13/45/${TODAY.slice(0, 4)} is not a date`,
      "Line 8: Total is not a date"
    ]);
    await check(
      "the check shows the signed amount",
      page.getByRole("row", { name: /Café Lumière/ })
    ).toContainText("-$3.80", { useInnerText: true });
    await page.getByRole("button", { name: "Back to columns" }).click();
    await page.getByText("5 rows found").waitFor({ timeout: 5000 });
    await check("back keeps the mapping", page.locator('select[name="date_format"]')).toHaveValue(
      "M/d/uuuu"
    );
    await page.getByText("One column, and a column that marks spending").click();
    await check(
      "the sign mode asks which values mean spending",
      page.getByLabel("Values that mean spending")
    ).toBeVisible();
    await page.getByText("One column, minus for spending").click();
    await check(
      "a first import has no saved setup for its layout",
      page.getByText("Set up as in your last import")
    ).toHaveCount(0);
    await page.locator('select[name="memo_column"]').selectOption("Info");
    await page.getByRole("button", { name: "Next: check the rows" }).click();
    await page.getByRole("button", { name: "Import 1 transaction" }).click();
    const done = await page
      .getByRole("heading", { name: "Imported" })
      .locator("..")
      .innerText({ timeout: 8000 });
    check("the summary counts imports, duplicates and zero rows", done).toContain(
      "Imported 1 transaction, skipped 1 already in the account, skipped 1 zero amount, skipped 2 rows that could not be read."
    );
    check("a finished import shows a done step, not a fresh file step", {
      doneIsCurrent: (await page.locator('[aria-current="step"]').innerText()).includes("Done"),
      fileForms: await page.locator('form[action="?/preview"]').count()
    }).toEqual({ doneIsCurrent: true, fileForms: 0 });
    await check(
      "the summary offers to review the uncategorised ones",
      page.getByRole("link", { name: "Review them" })
    ).toBeVisible();
    await uploadStatement();
    await check(
      "a second import of the same layout starts from the saved setup",
      page.getByText("Set up as in your last import")
    ).toBeVisible();
    await check(
      "the saved setup keeps the column chosen by hand",
      page.locator('select[name="memo_column"]')
    ).toHaveValue("Info");
    await page.getByRole("button", { name: "Change", exact: true }).click();
    await page.getByText("Set up as in your last import").waitFor({ state: "detached" });
    await check(
      "change goes back to the guess",
      page.locator('select[name="memo_column"]')
    ).toHaveValue("");
    await page.goto(A + "/transactions?q=café");
    check("the imported row is a typed transaction", await rowText("Café Lumière")).toMatch(
      /Café Lumière -\$3\.80/
    );
  });

  await step("dashboard", async () => {
    await page.goto(H + "/");
    await check(
      "Home names the month",
      page.getByRole("heading", { level: 1, name: THIS_MONTH })
    ).toBeVisible();
    check(
      "Home shows this month's spending",
      await page
        .locator("dt", { hasText: /^Spending$/ })
        .locator("xpath=following-sibling::dd[1]")
        .innerText()
    ).toMatch(/^\$803\.80/);
    check(
      "recent transactions are listed",
      await page.locator('section[aria-labelledby="recent-heading"]').getByText("Coffee beans").count()
    ).toBeGreaterThan(0);
    await check(
      "the next occurrence is coming up",
      page.locator('section[aria-labelledby="upcoming-heading"]').getByText("Rent")
    ).toHaveCount(1);
    await check(
      "the chart starts at the first month with money, with a table for screen readers",
      page.locator(".sr-only table tbody tr")
    ).toHaveCount(3);
    await page
      .getByRole("link", { name: /^Uncategorized, \$803\.80, 100%, show transactions$/ })
      .click();
    await page.waitForURL(/category_id=none/);
    check("a category line opens its transactions", page.url()).toBe(
      A + "/transactions?category_id=none"
    );
  });

  const rentRows = () =>
    page
      .locator("li")
      .filter({ has: page.getByText("Rent", { exact: true }) })
      .count();
  const openChip = (name: string) =>
    page.getByRole("button", { name: new RegExp(`^${name}`) }).click();
  const exportFile = async (): Promise<Download> => {
    await page.getByRole("button", { name: "Import, export" }).click();
    const [download] = await Promise.all([
      page.waitForEvent("download", { timeout: 15000 }),
      page.getByRole("button", { name: "CSV file" }).click()
    ]);
    return download;
  };

  await step("list layout", async () => {
    await page.goto(A + "/transactions");
    const headings = await page.getByRole("heading", { level: 3 }).allInnerTexts();
    check(
      "rows are grouped by day, with a total only for days with several",
      headings.every((day) =>
        /^(Today|Yesterday|\w{3} \w{3} \d{1,2}(, \d{4})?)(\s+[+-]?\$[\d,.]+)?$/.test(day.trim())
      ) && headings.some((day) => /\$/.test(day)),
      headings.join(" | ")
    ).toBe(true);
    await check(
      "one summary line shows in, out and net",
      page.getByRole("definition")
    ).toHaveCount(3);
    await check(
      "the period is named and stepped by month",
      page.getByRole("heading", { name: THIS_MONTH })
    ).toBeVisible();
    await page.getByRole("link", { name: "Previous month" }).click();
    await page.waitForURL(/month=\d{4}-\d{2}/);
    check("the previous month is in the address", page.url()).toMatch(/month=\d{4}-\d{2}$/);
    await page.getByRole("button", { name: "Period", exact: true }).click();
    await page.getByRole("link", { name: "This month" }).click();
    await check("this month is the clean address", page).toHaveURL(A + "/transactions", {
      timeout: 30_000
    });
    await page.goto(A + "/transactions?limit=9999");
    check("load more is capped at 2000", page.url().endsWith("/transactions?limit=2000"), page.url()).toBe(
      true
    );
  });

  await step("filter", async () => {
    await page.goto(A + "/transactions");
    await openChip("Amount");
    await page.getByLabel("Minimum amount").fill("100");
    await page.getByRole("button", { name: "Apply" }).click();
    await page.waitForURL(/min=100/);
    await page.getByText("Coffee beans").waitFor({ state: "detached", timeout: 5000 });
    check("the filter is in the address", page.url().endsWith("/transactions?min=100"), page.url()).toBe(
      true
    );
    check(
      "the chip shows the active filter",
      await page.getByRole("button", { name: /^Amount/ }).innerText()
    ).toMatch(/^Amount\s*: from \$100\.00/);
    const csv = readFileSync(await (await exportFile()).path()).toString();
    check("export uses the filter on screen", {
      rent: csv.includes("Rent"),
      coffee: csv.includes("Coffee beans")
    }).toEqual({ rent: true, coffee: false });
    await page.reload();
    await openChip("Amount");
    await check("a reload keeps the filter", page.getByLabel("Minimum amount")).toHaveValue("100");
    await page.keyboard.press("Escape");
    await page.getByRole("link", { name: "Clear amount filter" }).click();
    await page.getByText("Coffee beans").first().waitFor({ timeout: 5000 });
    check("clearing a chip removes only its filter", page.url()).toBe(A + "/transactions");
    await page.goto(A + "/transactions?select=1");
    await openChip("Type");
    await page.getByText("Income", { exact: true }).last().click();
    await page.locator(".menu:popover-open").getByRole("button", { name: "Apply" }).click();
    await page.waitForURL(/type=income/);
    check("a filter keeps select mode", page.url()).toContain("select=1");
    await page.route("**/transactions/__data.json*", async (route) => {
      await new Promise((done) => setTimeout(done, 700));
      await route.continue();
    });
    await page.getByRole("button", { name: "Period", exact: true }).click();
    await page.getByRole("link", { name: "All time" }).click();
    await check("a slow load shows the loading bar", page.locator(".loading-bar")).toBeVisible({
      timeout: 2000
    });
    await page.waitForURL(/month=all/);
    await page.unroute("**/transactions/__data.json*");
    check("the period link keeps select mode too", page.url()).toContain("select=1");
  });

  await step("type filter and search", async () => {
    await page.goto(A + "/transactions?type=income");
    await page.getByText("Coffee beans").first().waitFor({ timeout: 5000 });
    check("the type filter keeps only that side", await rentRows()).toBe(0);
    await check(
      "the type radio shows the filter",
      page.locator('input[type="radio"][name="type"][value="income"]')
    ).toBeChecked();
    await page.getByRole("searchbox", { name: "Search names and notes" }).fill("coffee");
    await page.keyboard.press("Enter");
    await page.waitForURL(/q=coffee/);
    check(
      "search keeps the other filters",
      page.url().endsWith("/transactions?type=income&q=coffee"),
      page.url()
    ).toBe(true);
    check("search narrows the list", {
      coffee: (await page.getByText("Coffee beans").count()) > 0,
      rent: await rentRows()
    }).toEqual({ coffee: true, rent: 0 });
    await page.goto(A + "/transactions");
    await openChip("Category");
    await page.getByRole("checkbox", { name: "Uncategorized" }).check();
    await page.getByRole("button", { name: "Apply" }).click();
    await page.waitForURL(/category_id=none/);
    check(
      "the category chip filters by Uncategorised",
      await page.getByText("Coffee beans").count(),
      page.url()
    ).toBeGreaterThan(0);
  });

  await step("bulk category", async () => {
    const start = A + "/transactions?month=all&select=1";
    await page.goto(start);
    const boxes = page.locator('input[name="ids"]');
    await boxes.first().check();
    expectingRejection = true;
    await page.getByRole("button", { name: "Apply" }).click();
    await page.getByRole("alert").getByText("Choose a category.").waitFor({ timeout: 5000 });
    expectingRejection = false;
    check("Apply without a category keeps the selection, the period and select mode", {
      url: page.url(),
      checked: await boxes.first().isChecked()
    }).toEqual({ url: start, checked: true });
    await page.locator('input[name="ids"][data-type="income"]').first().check();
    await page.locator('input[name="ids"][data-type="expense"]').first().check();
    const offered = await page
      .locator('select[name="category_id"] option:not([disabled])')
      .allInnerTexts();
    check(
      "a mixed selection is offered only categories that fit both",
      offered.filter((label) => label !== "Uncategorized" && !/Transfer/.test(label))
    ).toEqual([]);
  });

  await step("PDF report", async () => {
    await page.goto(A + "/transactions");
    await page.getByRole("button", { name: "Import, export" }).click();
    const [download] = await Promise.all([
      page.waitForEvent("download", { timeout: 15000 }),
      page.getByRole("link", { name: "PDF report" }).click()
    ]);
    const path = testInfo.outputPath(download.suggestedFilename());
    await download.saveAs(path);
    check("PDF report", readFileSync(path).subarray(0, 5).toString(), download.suggestedFilename()).toBe(
      "%PDF-"
    );
  });

  await step("CSV export", async () => {
    await page.goto(A + "/transactions");
    const download = await exportFile();
    const bytes = readFileSync(await download.path());
    check(
      "CSV export",
      bytes.toString().includes("Coffee beans"),
      `${download.suggestedFilename()}, ${bytes.length} bytes`
    ).toBe(true);
  });

  await step("oversized import", async () => {
    await page.goto(A + "/import");
    let posted = false;
    const onRequest = (r: Request) => {
      if (r.method() === "POST" && r.url().includes("/import")) posted = true;
    };
    page.on("request", onRequest);
    await page.locator('form[action="?/fintracker"] input[name="file"]').setInputFiles({
      name: "big.csv",
      mimeType: "text/csv",
      buffer: Buffer.alloc(1024 * 1024 + 1, "a")
    });
    await page.getByRole("button", { name: "Restore", exact: true }).click();
    await page.waitForTimeout(500);
    page.off("request", onRequest);
    const message = await page
      .locator("#fintracker-file-error")
      .innerText()
      .catch(() => "");
    check("a file over 1 MB is refused before upload", { posted, message }).toEqual({
      posted: false,
      message: "The file is larger than 1 MB."
    });
  });

  await step("delete transaction", async () => {
    await page.goto(A + "/transactions");
    await page.getByRole("link", { name: /^Coffee beans,/ }).click();
    const dialog = page.getByRole("dialog");
    await dialog.waitFor();
    await dialog.getByRole("button", { name: "Delete", exact: true }).click();
    await dialog.waitFor({ state: "detached" });
    const undo = page.getByRole("button", { name: "Undo" });
    await undo.waitFor({ timeout: 8000 });
    check("delete happens at once and offers undo as the only notice", {
      rows: await page.getByRole("link", { name: /^Coffee beans,/ }).count(),
      notices: await page.locator(".notice").count(),
      undoInAddress: page.url().includes("undo=")
    }).toEqual({ rows: 0, notices: 0, undoInAddress: false });
    await undo.click();
    await page.getByRole("link", { name: /^Coffee beans,/ }).waitFor({ timeout: 8000 });
    check("undo restores it", await notice()).toBe("Transaction restored.");
    await page.getByRole("link", { name: /^Coffee beans,/ }).click();
    await dialog.waitFor();
    await dialog.getByRole("button", { name: "Delete", exact: true }).click();
    await dialog.waitFor({ state: "detached" });
    await page.getByRole("link", { name: "Dismiss" }).click();
    await page.getByRole("button", { name: "Undo" }).waitFor({ state: "detached", timeout: 5000 });
    check("the deleted transaction is gone once dismissed", {
      rows: await page.getByText("Coffee beans").count(),
      undoInAddress: page.url().includes("undo=")
    }).toEqual({ rows: 0, undoInAddress: false });
  });

  await step("encrypted round trip", async () => {
    const secret = "Rt-" + Math.random().toString(36).slice(2);
    await page.goto(A + "/transactions");
    const before = await rentRows();
    await page.getByRole("button", { name: "Import, export" }).click();
    await page.getByText("Encrypt the CSV file").click();
    await page.getByLabel("Password for the CSV file").fill(secret);
    const [download] = await Promise.all([
      page.waitForEvent("download", { timeout: 15000 }),
      page.getByRole("button", { name: "CSV file" }).click()
    ]);
    const path = testInfo.outputPath(`encrypted-${download.suggestedFilename()}`);
    await download.saveAs(path);
    check("an encrypted export is not plain text", readFileSync(path).toString().includes("Rent")).toBe(
      false
    );
    await page.goto(A + "/import");
    await page.locator('form[action="?/fintracker"] input[name="file"]').setInputFiles(path);
    await page.getByText("File is encrypted").click();
    await page.getByLabel("Import password").fill(secret);
    await page.getByRole("button", { name: "Restore", exact: true }).click();
    check("the encrypted file imports with its password", await notice()).toMatch(
      /^Restored \d+ transactions?\.$/
    );
    await page.goto(A + "/transactions");
    check("its rows are added", await rentRows(), `${before} before`).toBe(before * 2);
    const log = execSync("docker logs fintracker_reverse_proxy 2>&1", {
      maxBuffer: 256 * 1024 * 1024
    }).toString();
    check("no password reaches the nginx log", {
      secret: log.includes(secret),
      passwordParameter: log.includes("password=")
    }).toEqual({ secret: false, passwordParameter: false });
  });

  await step("phone layout", async () => {
    await page.setViewportSize({ width: 390, height: 844 });
    await page.goto(A + "/transactions");
    const box = await page
      .getByRole("link", { name: "Add transaction", exact: true })
      .first()
      .boundingBox();
    const scroll = await page.evaluate(() => document.documentElement.scrollWidth);
    const addRight = box ? Math.round(box.x + box.width) : -1;
    check(
      "Add is on screen at 390 px and nothing overflows",
      box !== null && box.x + box.width <= 390 && scroll <= 390,
      `add right ${addRight}, scrollWidth ${scroll}`
    ).toBe(true);
    const tabs = page.getByRole("navigation", { name: "Main" });
    check("phones get a tab bar instead of the sidebar", {
      navs: await tabs.count(),
      links: await tabs.getByRole("link").count()
    }).toEqual({ navs: 1, links: 5 });
    await check(
      "the tab bar marks the current section",
      tabs.getByRole("link", { name: "Transactions" })
    ).toHaveAttribute("aria-current", "page");
    await tabs.getByRole("link", { name: "Add transaction" }).click();
    await check("the central tab adds a transaction", page).toHaveURL(A + "/transactions/add", {
      timeout: 30_000
    });
    await page.goto(A + "/transactions");
    check(
      "the tab bar leaves Settings to the user menu",
      await tabs.getByRole("link").allInnerTexts()
    ).toEqual(["Home", "Transactions", "", "Recurring", "Budgets"]);
    await page.getByRole("button", { name: "User menu" }).click();
    await page.getByRole("link", { name: "Settings" }).click();
    await check("the user menu opens Settings on a phone", page).toHaveURL(A + "/settings", {
      timeout: 30_000
    });
    await page.setViewportSize({ width: 1400, height: 900 });
  });

  await step("accounts", async () => {
    const switcherOf = (tab: Page) => tab.getByRole("button", { name: /switch account$/ });
    const switcher = () => switcherOf(page);
    const dialog = page.getByRole("dialog");
    const path = () => new URL(page.url()).pathname;
    await page.goto(A + "/transactions?type=income");
    await switcher().click();
    await page.getByRole("link", { name: "Add account" }).click();
    await page.waitForURL(H + "/accounts/new");
    await dialog.locator('input[name="name"]').fill("Savings");
    await dialog.locator('select[name="currency"]').selectOption("SEK");
    await dialog.getByRole("button", { name: "Add and switch" }).click();
    await page.getByRole("button", { name: "Savings, switch account" }).waitFor({ timeout: 8000 });
    const savings = H + path().replace(/\/transactions$/, "");
    check(
      "a new account is added in a dialog, keeps its name as typed and opens in the same section",
      /^\/a\/\d+\/transactions$/.test(path()) && savings !== A,
      page.url()
    ).toBe(true);
    check(
      "the account's currency labels its amounts",
      await page.getByRole("definition").first().innerText()
    ).toMatch(/^kr/);
    await page.goto(savings + "/transactions?type=income");
    await switcher().click();
    await page.getByRole("button", { name: /^Personal/ }).click();
    await page.getByRole("button", { name: "Personal, switch account" }).waitFor({ timeout: 5000 });
    check("switch account from the header and stay in the section", page.url()).toBe(
      A + "/transactions"
    );

    const other = await context.newPage();
    await other.goto(savings + "/transactions");
    await page.reload();
    check("two tabs keep their own accounts", {
      thisTab: (await switcherOf(page).innerText()).includes("Personal"),
      otherTab: (await switcherOf(other).innerText()).includes("Savings")
    }).toEqual({ thisTab: true, otherTab: true });
    await other
      .getByRole("navigation", { name: "Main" })
      .getByRole("link", { name: "Recurring", exact: true })
      .click();
    await other.waitForURL(savings + "/recurring");
    await check("the other tab's links stay in its account", switcherOf(other)).toContainText(
      "Savings",
      { useInnerText: true }
    );
    await other.close();

    await page.goto(A + "/transactions?type=income");
    await switcher().click();
    await page.getByRole("link", { name: "Edit Personal" }).click();
    await dialog.waitFor();
    await dialog.locator('input[name="name"]').fill("Everyday");
    await dialog.getByRole("button", { name: "Save", exact: true }).click();
    await page.getByRole("button", { name: "Everyday, switch account" }).waitFor({ timeout: 8000 });
    check("renaming in the dialog stays where it started", page.url()).toBe(
      A + "/transactions?type=income"
    );
    await switcher().click();
    await page.getByRole("button", { name: /^Savings/ }).click();
    await page.getByRole("button", { name: "Savings, switch account" }).waitFor({ timeout: 5000 });
    await switcher().click();
    await page.getByRole("link", { name: "Edit Savings" }).click();
    await dialog.waitFor();
    await deleteThrough(dialog);
    await page.getByRole("button", { name: "Everyday, switch account" }).waitFor({ timeout: 8000 });
    check(
      "deleting the account on screen after a confirm opens the other",
      page.url().startsWith(A),
      page.url()
    ).toBe(true);
    await switcher().click();
    await page.getByRole("link", { name: "Edit Everyday" }).click();
    await dialog.waitFor();
    check("the only account cannot be deleted", {
      note: await dialog.getByText("your only account").count(),
      deleteButtons: await dialog.getByRole("button", { name: "Delete" }).count()
    }).toEqual({ note: 1, deleteButtons: 0 });
    await page.keyboard.press("Escape");
  });

  await step("without JavaScript", async () => {
    const plain = await browser.newContext({
      javaScriptEnabled: false,
      storageState: await context.storageState(),
      timezoneId,
      viewport: { width: 1400, height: 900 }
    });
    const nojs = await plain.newPage();
    await nojs.goto(A + "/recurring/add");
    await nojs.getByText("After a number of times", { exact: true }).click();
    await check(
      "a recurring item can be set to end after a count",
      nojs.locator('input[name="endingCount"]')
    ).toBeVisible();
    await nojs.getByText("On a date", { exact: true }).click();
    check("or on a date", {
      endingDate: await nojs.locator('input[name="endingDate"]').isVisible(),
      endingCount: await nojs.locator('input[name="endingCount"]').isVisible()
    }).toEqual({ endingDate: true, endingCount: false });
    await nojs.goto(A + "/transactions/add");
    check(
      "without JavaScript the date still defaults to the browser's today",
      await nojs.locator('input[name="date"]').inputValue()
    ).toBe(TODAY);
    await nojs.locator('input[name="amount"]').fill("3.10");
    await nojs.locator('input[name="payee"]').fill("No script tea");
    await nojs.getByLabel("Tags").fill("tea");
    await nojs.getByLabel("Tags").press("Enter");
    await nojs.waitForURL(/\/transactions(\?|$)/);
    check(
      "Enter in Tags saves the typed tag too",
      await nojs.getByText("No script tea").locator("xpath=ancestor::li[1]").innerText()
    ).toMatch(/#tea/);
    await plain.close();
  });

  await step("budgets", async () => {
    await page.goto(A + "/settings");
    await page.getByRole("link", { name: "Edit Eating out" }).click();
    await page.waitForURL(/\/settings\/categories\/\d+/);
    await page.getByLabel("Monthly limit").fill("10");
    await page.getByRole("button", { name: "Save", exact: true }).click();
    await page.waitForURL(/\/settings(\?|#|$)/);
    await page.goto(A + "/transactions/add");
    await page.locator('input[name="amount"]').fill("9");
    await page.locator('input[name="payee"]').fill("Lunch");
    const eatingOut = await page
      .locator('select[name="category_id"] option', { hasText: "Eating out" })
      .getAttribute("value");
    await page.locator('select[name="category_id"]').selectOption(eatingOut ?? "");
    await page.getByRole("main").getByRole("button", { name: "Add transaction" }).click();
    await page.waitForURL(/\/transactions(\?|$)/);
    await page.goto(A);
    await check(
      "Home shows a limited category against its budget",
      page.getByRole("link", { name: /^Eating out, / })
    ).toHaveAttribute(
      "aria-label",
      /Close to the limit, \$1\.00 left of \$10\.00, show transactions$/
    );
    await page.getByRole("navigation", { name: "Main" }).getByRole("link", { name: "Budgets" }).click();
    await page.waitForURL(A + "/budgets");
    await check(
      "the Budgets page lists the limit with its state in words",
      page.getByRole("link", { name: /^Eating out, / })
    ).toContainText("Close to the limit · $1.00 left", { useInnerText: true });
    await check(
      "spending categories without a limit are offered one",
      page.getByRole("link", { name: /Groceries/ }).filter({ hasText: "Set a limit" })
    ).toHaveCount(1);
  });

  await step("sign out and back in", async () => {
    await page.goto(A + "/settings");
    await page.getByRole("button", { name: "User menu" }).click();
    await page.getByRole("button", { name: "Sign out" }).click();
    await page.waitForURL(H + "/", { timeout: 15000 });
    await check("signed out", page.getByRole("button", { name: "Sign in" })).toBeVisible();
    await page.goBack();
    check(
      "Back does not show the signed-in page",
      await page.getByRole("button", { name: "User menu" }).isVisible(),
      page.url()
    ).toBe(false);
    await page.goto(A + "/transactions");
    check("protected page redirects with a return path", page.url()).toBe(
      H + "/?returnTo=" + encodeURIComponent(new URL(A).pathname + "/transactions")
    );
    await check(
      "landing says why the page did not open",
      page.getByText("Sign in to continue to that page")
    ).toBeVisible();
    await page.getByRole("button", { name: "Sign in" }).click();
    await page.waitForURL(/\/auth\/realms\/fintracker\//);
    await check(
      "Keycloak asks for credentials again",
      page.locator('input[name="password"]')
    ).toBeVisible();
    await signInForm(true);
    check("sign-in returns to the requested page", page.url()).toBe(A + "/transactions");
  });

  await test.step("whole run", async () => {
    check("no browser console errors", consoleErrors).toEqual([]);
    check("no 5xx responses", badResponses).toEqual([]);
    check("no browser dialog was ever used", dialogs).toEqual([]);
    check("no banned word on any page", [...bannedSeen]).toEqual([]);
  });
  summary();
});
