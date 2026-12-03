import { defineConfig } from "@playwright/test";

export default defineConfig({
  testDir: "tests",
  // nginx rate-limits by address, so a second concurrent browser gets 429s.
  workers: 1,
  fullyParallel: false,
  reporter: [["list"], ["html", { open: "never" }]],
  use: {
    baseURL: process.env.E2E_BASE_URL ?? "https://fintracker.com",
    viewport: { width: 1400, height: 900 },
    actionTimeout: 30_000,
    navigationTimeout: 30_000,
    trace: "retain-on-failure"
  },
  projects: [
    { name: "utc", use: { timezoneId: "UTC" } },
    { name: "kiritimati", use: { timezoneId: "Pacific/Kiritimati" } },
    { name: "los-angeles", use: { timezoneId: "America/Los_Angeles" } }
  ]
});
