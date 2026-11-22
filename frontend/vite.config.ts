import { purgeCss } from "vite-plugin-tailwind-purgecss";
import { sveltekit } from "@sveltejs/kit/vite";
import { defineConfig } from "vitest/config";

export default defineConfig({
  plugins: [sveltekit(), purgeCss()],
  server: {
    host: "localhost",
    port: 3000,
    strictPort: true
  },
  test: {
    include: ["src/**/*.test.ts"],
    environment: "node"
  }
});
