# Development

Running the stack, configuring it, working on the code and testing it.
Commands run from the repository root unless they `cd` first.

## Running locally

Requires Docker with Compose v2 and at least 8 GiB allocated, plus
[mkcert](https://github.com/FiloSottile/mkcert). No JDK or Node needed, since
the images build their own artifacts; the 8 GiB is for those builds. Running,
the stack peaks at about 0.75 GiB: each container has a memory limit in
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
| `PRIVACY_CONTROLLER`, `PRIVACY_CONTACT` | The person or organisation responsible for the site, and an email address to reach them. Shown on `/privacy` |
| `PRIVACY_PROCESSORS` | One or more sentences naming who else processes data, such as the hosting provider and where the server is. Shown on `/privacy` |
| `PRIVACY_LOG_DAYS` | How many days the server keeps its logs, as a whole number. Must match the host's log retention |
| `PRIVACY_AUTHORITY` | Optional: the data protection authority visitors can complain to, written to follow "You can also complain to" |

`/privacy` and the landing page's link to it exist only when the first four
privacy values are set; otherwise the page is a 404. The browser suite
expects it, so set them for a local stack too.

Both databases live on one PostgreSQL server, the `database` service. Its
`volumes/database/init` script runs only on an empty volume: it creates the
two logins and databases, and each login can connect to its own database
only. Changing a database password later is done in PostgreSQL
(`alter role ... password`), not by editing `.env` alone.

## Working on the code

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
ops/            server hardening, run on the host before deploying
docs/           this guide and the README screenshots
```
