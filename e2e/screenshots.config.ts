import { defineConfig } from "@playwright/test";
import base from "./playwright.config.ts";

// Retakes the README screenshots and the landing page preview from one demo.
// Run before a release, never as part of the suite: it rewrites tracked files.
export default defineConfig({
  ...base,
  testDir: "screenshots",
  reporter: "line",
  projects: [{ name: "screenshots", use: { timezoneId: "UTC" } }]
});
