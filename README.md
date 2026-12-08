# Fintracker

[![CI](https://github.com/t0fig/fintracker/actions/workflows/ci.yml/badge.svg)](https://github.com/t0fig/fintracker/actions/workflows/ci.yml)

Self-hosted personal finance tracker. Record income and spending by payee and
category, set monthly budgets, import your bank's CSV statement, schedule
recurring transactions, and export to CSV or a generated PDF report. Works on
phone and desktop, light or dark.

![Home: the month's net as the main figure beside spending and income, and six months of income and spending](docs/screenshots/home-light.png)

<table>
  <tr>
    <td width="50%"><img alt="Budgets in dark mode: each limited category with a bar and what is left, naming the categories close to or over their limit" src="docs/screenshots/budgets-dark.png"></td>
    <td width="50%"><img alt="Bank import check step: rows that will be added with their guessed category, and the rows that were skipped with the reason" src="docs/screenshots/import-check-light.png"></td>
  </tr>
  <tr>
    <td width="50%"><img alt="The sign-in page, served by Keycloak in the app's own design" src="docs/screenshots/sign-in-light.png"></td>
    <td width="50%" align="center"><img alt="Home on a phone in dark mode, with the tab bar" src="docs/screenshots/home-phone-dark.png" width="45%"></td>
  </tr>
</table>

Authentication uses the OIDC authorization code flow through Keycloak. The
access token never reaches the browser: it stays in the SvelteKit server's
memory, behind an opaque session cookie.

## Engineering highlights

- **Tokens stay on the server.** The SvelteKit server is a confidential OIDC
  client; the browser only holds an opaque, `HttpOnly` session cookie. The
  end-to-end suite checks that no token appears in a page.
- **Tenancy is checked in one place.** Every account-owned endpoint names the
  account in its path, and one argument resolver answers 404 unless the
  signed-in user owns it. Integration tests try to cross accounts and users.
- **Concurrent writes do not double up.** Bank import, CSV restore and the
  recurring job take a per-account PostgreSQL advisory lock before they read
  what to insert.
- **The API contract is generated and checked.** `backend/openapi.json` is
  rendered by springdoc and committed; the frontend's types are generated
  from it, and both builds fail when either is stale.
- **Tested from unit to browser.** JUnit and jqwik unit tests,
  Testcontainers integration tests against PostgreSQL 18, Vitest for the
  frontend logic, and a Playwright click-through of every page in three time
  zones (UTC, UTC+14, UTC-8), with axe on the main pages, light and dark,
  desktop and phone, the import steps and Keycloak pages included. CI runs
  the browser suite on x86 and ARM and publishes only the images it tested,
  as multi-arch images on `ghcr.io`.
- **Isolated and small.** Five containers on six networks, only nginx
  published. Every container has a memory limit; the whole stack peaked at
  about 0.85 GiB during the click-through. The API ships on a jlink runtime.
- **A bank import that copes with real files.** It finds the header line
  below a bank's preamble, guesses columns, date formats and decimal commas,
  lists rows it cannot read with the reason instead of failing the file, skips
  duplicates, and remembers each bank's setup.
- **A demo without admin rights.** "Try the demo" signs a visitor in to a
  private, seeded account for two hours, with no form. The seats are fixed
  Keycloak users, so no service can create, reset or delete accounts in
  Keycloak; the API admits a seat only on an active lease bound to the
  visitor's session, and deletes its data when the lease ends.

## Features

- Multiple accounts per user, each with a display currency, switched from the
  header
- Categories per account: grouped, coloured, with an icon, a default set
  for new accounts, and reordering; deleting one leaves its transactions
  uncategorised
- Tags for labels that cut across categories
- A home dashboard: the month against last month, spending by category, six
  months of income and spending, what is coming up, and the latest entries
- A month view grouped by day with totals, search by payee or memo, and
  filters by category, type, tag and amount
- Adding and editing in a dialog over the list (a sheet on phones), with
  real pages behind it for links and browsers without JavaScript
- Recurring transactions: daily, weekly, monthly or yearly, ending never, on
  a date, or after N occurrences, listed by their next date
- Monthly budgets per spending category, on Home and their own page: each
  shows what is left or over in words as well as colour, and names the
  categories close to or over their limit
- CSV import and export, optionally AES-GCM encrypted with a password; old
  exports still import, and a restore reports how many rows it added
- Bank statement import from any CSV: the header line is found or picked,
  columns and date formats are guessed (two-digit years too), amounts can be
  signed, split into paid out and paid in, or marked by a debit or credit
  column; decimal comma or point, Windows-1252 or UTF-8. Every row is checked
  before anything is added, unreadable rows are listed with the reason,
  duplicates are skipped, known payees keep their category, and the setup is
  remembered for the next file from the same bank
- PDF reports with totals and breakdowns by category, day and tag
- An OpenAPI contract, `backend/openapi.json`, with frontend types generated
  from it
- Self-registration, or federated login via any Keycloak identity provider,
  on sign-in pages in the app's own design

## Architecture

```
                 :80 :443
                     |
            nginx (TLS termination)
             /                   \
      SvelteKit SSR            Keycloak
      (OIDC client)              /auth
            |                      |
     Bearer token                  |
            |                      |
     Spring Boot API               |
     (JWT resource server)         |
            |                      |
            +----- PostgreSQL -----+
              fintracker_db, keycloak_db
```

Five containers on six networks. Only nginx is published. The frontend cannot
reach the database, and the API reaches Keycloak privately. The API and
Keycloak reach the one PostgreSQL server over separate networks, each with a
login that can open only its own database.

nginx routes `/auth/` to Keycloak and everything else to the frontend. The
frontend is a confidential OIDC client using
[openid-client](https://github.com/panva/openid-client).

## Stack

| Layer | Choice |
|---|---|
| API | Java 21, Spring Boot 4.1, jOOQ, OAuth2 resource server |
| Frontend | SvelteKit 3, Svelte 5, TypeScript, Tailwind 4 |
| Auth | Keycloak 26, openid-client |
| Data | PostgreSQL 18, schema managed by Flyway |
| Reports | Thymeleaf rendered to PDF with Flying Saucer and OpenPDF |
| Runtime | Docker Compose behind nginx |

## Running locally

Requires Docker with Compose v2 and at least 8 GiB allocated, plus
[mkcert](https://github.com/FiloSottile/mkcert). No JDK or Node needed, since
the images build their own artifacts; the 8 GiB is for those builds. Running,
the stack needs about 1 GiB: each container has a memory limit in
`docker-compose.yml`, and the API, frontend and Keycloak images
(`volumes/keycloak/Dockerfile`, prebuilt for PostgreSQL) are built locally.

```bash
echo "127.0.0.1 fintracker.com" | sudo tee -a /etc/hosts
```

`fintracker.com` is only a local name here: the hosts entry points it at your
machine, and it is not this project's public site. To use another name, set
`HOST` and issue the certificate for it instead.

```bash
mkcert -install
mkcert -cert-file volumes/tls/fintracker.com.pem \
       -key-file  volumes/tls/fintracker.com-key.pem fintracker.com
cp "$(mkcert -CAROOT)/rootCA.pem" volumes/tls/   # trusted by the frontend server

cp .env.template .env       # then fill it in, see Configuration

docker compose up -d --build
```

Open <https://fintracker.com> and register.

```bash
docker compose down         # keeps data
docker compose down -v      # deletes the database volume, so both databases
```

`down -v` is also the only way to apply edits to the Keycloak realm import,
since Keycloak imports a realm only when it does not already exist. A realm
imported before a change keeps its old setup: one from before the custom
sign-in pages keeps Keycloak's own (choose the `fintracker` login theme in the
admin console), and one from before the demo has no demo client or seats, so
"Try the demo" fails until the realm is imported again.

## Configuration

| Variable | Purpose |
|---|---|
| `HOST` | Public hostname. Drives the nginx server name, certificate filenames, Keycloak's issuer and the frontend's public origin |
| `KEYCLOAK_ADMIN`, `KEYCLOAK_ADMIN_PASSWORD` | Keycloak master realm administrator |
| `KEYCLOAK_CLIENT_SECRET` | Confidential OIDC client secret, read by both Keycloak and the frontend |
| `KEYCLOAK_DEMO_CLIENT_SECRET`, `DEMO_USER_PASSWORD` | The demo's client secret and its seats' password, read by Keycloak and the frontend. Generate both, for example with `openssl rand -hex 32`, and give the password an upper-case letter and a symbol too, to fit the realm's password policy |
| `KEYCLOAK_REGISTRATION_ALLOWED` | `true` (the default) or `false`. With `false`, nobody can create an account and the landing page leads with the demo. Read by the realm import, so changing it later takes effect only after a re-import |
| `API_DATABASE_USER`, `API_DATABASE_PASSWORD` | Login that owns the application database, `fintracker_db` |
| `IAM_DATABASE_USER`, `IAM_DATABASE_PASSWORD` | Login that owns the Keycloak database, `keycloak_db` |
| `DATABASE_ADMIN_USER`, `DATABASE_ADMIN_PASSWORD` | Superuser of the one PostgreSQL server. Neither application uses it |
| `KEYCLOAK_GOOGLE_*`, `KEYCLOAK_GITHUB_*` | Identity providers, disabled by default |

Both databases live on one PostgreSQL server, the `database` service. Its
`volumes/database/init` script runs only on an empty volume: it creates the
two logins and databases, and each login can connect to its own database
only. Changing a database password later is done in PostgreSQL
(`alter role ... password`), not by editing `.env` alone.

## Development

`compose.dev.yml` publishes PostgreSQL on `127.0.0.1:5432`, Keycloak on
`127.0.0.1:8081` and the API on `127.0.0.1:8080`. The Keycloak admin console
is reachable only there, at <http://localhost:8081/auth/admin/>.

```bash
docker compose -f docker-compose.yml -f compose.dev.yml up -d --build
```

To run the API on the host, stop its container and point it at the published
ports. The containerised frontend then cannot reach it, so run the frontend on
the host too.

```bash
docker compose stop api frontend
cd backend && \
  DATABASE_URL=jdbc:postgresql://localhost:5432/fintracker_db \
  DATABASE_USERNAME=... DATABASE_PASSWORD=... \
  ISSUER=https://fintracker.com/auth/realms/fintracker \
  JWK_SET_URI=http://localhost:8081/auth/realms/fintracker/protocol/openid-connect/certs \
  ./gradlew bootRun
```

The host frontend reads `frontend/.env` with `API=http://localhost:8080/api/v1`,
`KEYCLOAK_ISSUER=https://fintracker.com/auth/realms/fintracker`,
`KEYCLOAK_CLIENT_ID=fintracker`, `KEYCLOAK_CLIENT_SECRET` and
`ORIGIN=http://localhost:3000`. Node does not read the mkcert store, so pass
the root explicitly, and add `http://localhost:3000/signin/callback` to the
`fintracker` client's redirect URIs in the admin console.

```bash
cd frontend && npm ci && NODE_EXTRA_CA_CERTS=../volumes/tls/rootCA.pem npm run dev
```

Tool versions are pinned in `mise.toml`. Without a local JDK, Gradle tasks can
run in a container; the cache mount saves downloading Gradle on every run:

```bash
docker run --rm -v "$PWD/backend":/src -v "$HOME/.gradle":/root/.gradle \
  -w /src eclipse-temurin:21-jdk-alpine ./gradlew --no-daemon spotlessApply
```

After changing a DTO or an endpoint, refresh the API contract and the
frontend types; both checks fail on a stale file:

```bash
cd backend && ./gradlew integrationTest -PupdateOpenApi   # rewrites openapi.json
cd frontend && npm run api-types                          # regenerates api-types.ts
```

## Testing

```bash
cd backend && ./gradlew test              # unit, no Docker needed
cd backend && ./gradlew integrationTest   # Testcontainers, needs Docker
cd backend && ./gradlew check             # both, plus spotlessCheck
cd frontend && npm test                   # Vitest
```

Integration tests start their own PostgreSQL container, so `check` and
`build` both need a running Docker daemon; `test` alone does not. From inside
the Gradle container that means passing the daemon socket through:

```bash
docker run --rm -v "$PWD/backend":/src -v "$HOME/.gradle":/root/.gradle \
  -v /var/run/docker.sock:/var/run/docker.sock \
  -e DOCKER_HOST=unix:///var/run/docker.sock \
  -e TESTCONTAINERS_RYUK_DISABLED=true \
  -w /src eclipse-temurin:21-jdk ./gradlew --no-daemon integrationTest
```

The socket source is `/var/run/docker.sock`, the path inside the VM, because
Rancher Desktop cannot bind-mount the host-side `~/.rd/docker.sock`. Ryuk,
the Testcontainers reaper, is disabled because it would need its own
connection back from a sibling container; the JVM shutdown hook removes the
database container instead, so a killed run can leave it behind.

The end-to-end suite in `e2e/` drives Chromium through the running stack,
so start it first (see Running locally). It registers a fresh user through
Keycloak, walks every page as that user, then runs axe on the main pages in
light and dark, desktop and phone:

```bash
cd e2e && npm ci && npx playwright install chromium
cd e2e && npm test -- --project=utc       # or kiritimati, los-angeles
cd e2e && npx playwright show-report      # after a failure
```

The three projects put the browser in UTC, `Pacific/Kiritimati` and
`America/Los_Angeles`. Run one project at a time and leave a minute or two
between runs: nginx rate-limits by address and answers 429 otherwise.
`E2E_BASE_URL` points the suite at another host (default
`https://fintracker.com`); the nginx log check reads `docker logs`, so it
must run on the Docker host.

`npm run screenshots` in `e2e/` retakes the README screenshots and the
landing page preview from one demo, so run it after a visible change and
commit the images. It fails if the preview's size no longer matches the
size the landing page reserves for it.

## Layout

```
backend/        Spring Boot API, package me.t0fig.fintracker
  controller/   REST endpoints under /api/v1, account-owned ones under
                /api/v1/accounts/{accountId}/
  service/      business logic and transaction boundaries
  repository/   jOOQ queries and writes, one class per area
  model/        domain classes, recurrence rules
  model/dto/    request and response records, validated on the way in
  src/generated/jooq/   classes generated from the migrated schema
frontend/
  src/routes/   pages, each with a +page.server.ts loader; account pages
                under /a/{account}/
  src/lib/ui/   design-system components
  src/lib/      API client, one module per resource; api-types.ts generated
volumes/        nginx config, the Keycloak image, realm and sign-in theme,
                database init, TLS material
e2e/            Playwright suite run against the running stack
docs/           screenshots for this README
```

## License

MIT. See [LICENSE](LICENSE). The recurring-transaction model (a repetition
with its frequency and end rule, and how its dates are worked out) was
adapted from [BudgetMaster](https://github.com/deadlocker8/BudgetMaster) by
Robert Goldmann, also MIT. Third-party material in this repository, and where
the dependencies' licences can be found, is listed in [NOTICE.md](NOTICE.md).
