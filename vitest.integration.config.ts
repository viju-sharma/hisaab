import { fileURLToPath } from "node:url"

import { defineConfig } from "vitest/config"

/// Exercises the real routes and queries against a real Postgres. It writes
/// rows, so it takes its own variable and only ever accepts a local server:
/// reading DATABASE_URL would one day point it at real people's money.
const url = process.env.TEST_DATABASE_URL
if (!url || !["127.0.0.1", "localhost"].includes(new URL(url).hostname)) {
  throw new Error("Set TEST_DATABASE_URL to a throwaway Postgres on localhost.")
}

const here = (path: string) => fileURLToPath(new URL(path, import.meta.url))

export default defineConfig({
  resolve: {
    alias: {
      "server-only": here("./test/empty.ts"),
      "@": here("./"),
    },
  },
  test: {
    include: ["test/**/*.integration.test.ts"],
    environment: "node",
    env: { DATABASE_URL: url, LOG_LEVEL: "error" },
  },
})
