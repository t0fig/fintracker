# AGENTS.md

Fintracker is a self-hosted personal finance tracker: a Spring Boot API in
`backend/`, a server-rendered SvelteKit frontend in `frontend/`, Keycloak for
sign-in, PostgreSQL and nginx, wired by `docker-compose.yml`. Setup,
configuration and the full test commands are in `docs/development.md`. Rules
for each module are in `backend/AGENTS.md` and `frontend/AGENTS.md`.

## Commands

| Task | Command |
|---|---|
| Backend checks | `cd backend && ./gradlew check`: unit and integration tests plus Spotless. Integration tests start PostgreSQL with Testcontainers, so they need Docker |
| Frontend checks | `cd frontend && npm run lint && npm run check && npm test` |
| Formatting | `cd backend && ./gradlew spotlessApply`, `cd frontend && npm run format`. Spotless, Prettier and ESLint are the authority on style |
| Run the stack | `docker compose up -d --build` |
| Browser suite | `cd e2e && npm test -- --project=utc` against the running stack. The other projects are `kiritimati` and `los-angeles`; run one at a time, because nginx rate-limits by address |

## Rules the code does not show

- A behaviour change comes with tests at the layer it touches; the module
  files say how each layer is tested.
- A new resource needs a controller, a service, a jOOQ repository and a DTO
  record, plus a type alias in `frontend/src/lib/api.ts`.
- A schema change is a new Flyway migration in
  `backend/src/main/resources/db/migration`, followed by
  `./gradlew integrationTest -PupdateJooq` to regenerate the committed jOOQ
  classes in `backend/src/generated/jooq`.
- After a DTO or endpoint change, `./gradlew integrationTest -PupdateOpenApi`
  rewrites `backend/openapi.json`, and `npm run api-types` in `frontend/`
  regenerates `src/lib/api-types.ts`. Both checks fail on a stale file.
- Account-owned resources live under `/api/v1/accounts/{accountId}/` in the
  API and under `/a/{account}/` in the frontend. Ownership is checked on every
  request and again in every query; see the module files.
- Every `/api/**` endpoint requires a signed-in user. `SecurityChainIT` fails
  if one opens to anonymous callers.
- The browser never calls the API. All API access goes through the frontend
  server.
- nginx sends `/auth/` to Keycloak and everything else to the frontend, so no
  frontend route may live under `/auth`.
- Only nginx publishes ports. The services sit on purpose-built networks: the
  frontend cannot reach the database, the API reaches Keycloak privately, and
  the API and Keycloak each have a database login that opens only their own
  database. Keep that isolation when adding a service.
- Sign-in returns to `/signin/callback`, which must match the realm's
  redirect URIs exactly and is built from the frontend's `ORIGIN`, so
  `ORIGIN` must be the public URL. The frontend server reaches Keycloak at
  that public URL too, through nginx, which carries `${HOST}` as a network
  alias.
- The API's `ISSUER` is the public HTTPS URL, because a token's `iss` must
  match it, while `JWK_SET_URI` is internal HTTP, because the keys are fetched
  over the private network.
- The Keycloak theme in `volumes/keycloak/themes/` is copied into the image.
  After editing it, run `docker compose up -d --build iam`.
- The realm in `volumes/keycloak/import/` is imported only when it does not
  exist yet, so applying a change to it needs `docker compose down -v`, which
  deletes all data.

## Domain

| Term | Meaning |
|---|---|
| User | Created from the Keycloak token's `sub` on the first API call |
| Account | Owns all data and belongs to one user; there is no sharing. Has a display currency, with no conversion. The user's saved current account only decides which one `/` opens |
| Transaction | A dated money movement with a `payee`, a `memo` and a `type`, `INCOME` or `EXPENSE` |
| Category | At most one per transaction, scoped to one account; none means uncategorised (shown as Uncategorized). Its `kind` must equal the transaction's `type`. New accounts get a default set |
| Tag | A label scoped to one account and unique by name in it; many per transaction |
| Repetition | A transaction template with a frequency and an end rule; a scheduled job turns it into transactions |

- Amounts are positive and the direction comes from `type`; the API rejects
  amounts `<= 0`.
- Wire dates are ISO `yyyy-MM-dd`. Screens and the PDF show US dates
  (`Dec 1, 2026`); CSV files keep `dd.MM.yyyy`, so old exports still import.
- Screens say Spending and Income for the types, Name for the payee, Note for
  the memo and Recurring for a repetition, in US spelling (Uncategorized,
  Color). The browser suite fails on the entity names and British spellings.

## Commits

Conventional Commits (`<type>(<scope>): <subject>`), one logical change per
commit, with an imperative, lowercase subject of at most 72 characters. Pick
the type by what it implies, not by how it feels:

| Type | Use for |
|---|---|
| `feat` | New user-visible capability |
| `fix` | A defect in application behaviour |
| `perf` | A measurable performance change |
| `refactor` | Behaviour-preserving restructuring |
| `build` | Build, packaging, toolchain, Dockerfiles. A broken build is `build`, not `fix` |
| `chore` | Repository housekeeping with no product effect. Importing existing code is `chore`, not `feat` |
| `style` | Formatting only |
| `test`, `docs`, `ci`, `revert` | As named |

Scopes: `backend` `frontend` `keycloak` `nginx` `auth` `db` `csv` `report`
`repetition` `deps` `ci` `docs` `infra` `ops`. `infra` is
`docker-compose.yml`, `volumes/` and nginx; `ops` is `ops/`, the scripts run
on the server host; a Dockerfile takes its module's scope. Leave the scope
out for files at the repository root.
