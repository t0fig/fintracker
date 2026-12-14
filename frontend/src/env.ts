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
const optional = (value: string | undefined): string => value ?? "";
const flag = atRuntime(z.enum(["", "true", "false"]));

export const variables = defineEnvVars({
  API: { schema: url },
  ORIGIN: { schema: url },
  KEYCLOAK_ISSUER: { schema: url },
  KEYCLOAK_CLIENT_ID: { schema: required },
  KEYCLOAK_CLIENT_SECRET: { schema: required },
  // All three set enables the demo.
  KEYCLOAK_DEMO_CLIENT_ID: { schema: optional },
  KEYCLOAK_DEMO_CLIENT_SECRET: { schema: optional },
  DEMO_USER_PASSWORD: { schema: optional },
  // Read by Keycloak's realm import too, so both must see the same value.
  KEYCLOAK_REGISTRATION_ALLOWED: { schema: (value) => flag(value ?? "") },
  // All four set publish /privacy; see docs/development.md.
  PRIVACY_CONTROLLER: { schema: optional },
  PRIVACY_CONTACT: { schema: optional },
  PRIVACY_PROCESSORS: { schema: optional },
  PRIVACY_LOG_DAYS: { schema: optional },
  PRIVACY_AUTHORITY: { schema: optional }
});
