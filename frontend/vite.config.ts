import { sveltekit } from "@sveltejs/kit/vite";
import tailwindcss from "@tailwindcss/vite";
import { defineConfig } from "vitest/config";

export default defineConfig({
  plugins: [tailwindcss(), sveltekit()],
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
