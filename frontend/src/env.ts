import { building } from "$app/env";
import { defineEnvVars } from "@sveltejs/kit/env";
import { z } from "zod";

// Validated when the server starts, so a missing or malformed value stops the
// container at boot instead of failing the first request that needs it. The
// build also runs the app, without these set, so validation waits for runtime.
const atRuntime =
  (schema: z.ZodType<string>) =>
  (value: string | undefined): string =>
    building ? (value ?? "") : schema.parse(value);

const url = atRuntime(z.url());
const required = atRuntime(z.string().min(1));

export const variables = defineEnvVars({
  API: { schema: url },
  ORIGIN: { schema: url },
  KEYCLOAK_ISSUER: { schema: url },
  KEYCLOAK_CLIENT_ID: { schema: required },
  KEYCLOAK_CLIENT_SECRET: { schema: required }
});
