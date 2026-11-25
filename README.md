# Fintracker

Self-hosted personal finance tracker. Record income and expenses, organise them
with tags, define recurring transactions, export to CSV or a generated PDF
report.

Authentication uses the OIDC authorization code flow through Keycloak. The
access token never reaches the browser: the SvelteKit server keeps it in an
encrypted session cookie and attaches it per request.

## Features

- Multiple accounts per user, switchable
- Tags, with filtering by tag, date range, category and amount
- Recurring transactions: daily, weekly, monthly or yearly, ending never, on a
  date, or after N occurrences
- CSV import and export, optionally AES-GCM encrypted with a password
- PDF reports with totals and breakdowns by day and by tag
- Self-registration, or federated login via any Keycloak identity provider

## Architecture

```
                 :80 :443
                     |
            nginx (TLS termination)
             /                   \
      SvelteKit SSR            Keycloak
      (OIDC client)              /auth
            |                      |
     Bearer token              Postgres
            |
     Spring Boot API
     (JWT resource server)
            |
        Postgres
```

Six containers on six networks. Only nginx is published. The frontend cannot
reach either database, and the API reaches Keycloak privately.

nginx routes `/auth/` to Keycloak and everything else to the frontend. The
frontend is a confidential OIDC client using
[openid-client](https://github.com/panva/openid-client): tokens stay in server
memory and the browser holds only an opaque session cookie.

## Stack

| Layer | Choice |
|---|---|
| API | Java 21, Spring Boot 3.5, Spring Data JPA, OAuth2 resource server |
| Frontend | SvelteKit 2, Svelte 5, TypeScript, Tailwind 4 |
| Auth | Keycloak 23, openid-client |
| Data | PostgreSQL 18, schema managed by Flyway |
| Reports | Thymeleaf rendered to PDF with iText 9 |
| Runtime | Docker Compose behind nginx |

## Running locally

Requires Docker with Compose v2 and at least 8 GiB allocated, plus
[mkcert](https://github.com/FiloSottile/mkcert). No JDK or Node needed, since
both images build their own artifacts.

```bash
echo "127.0.0.1 fintracker.com" | sudo tee -a /etc/hosts

mkcert -install
mkcert -cert-file volumes/tls/fintracker.com.pem \
       -key-file  volumes/tls/fintracker.com-key.pem fintracker.com
cp "$(mkcert -CAROOT)/rootCA.pem" volumes/tls/   # trusted by the frontend server

cp .env.template .env       # then fill it in, see Configuration

docker compose up -d --build
```

Open <https://fintracker.com> and register. The Keycloak admin console is at
<https://fintracker.com/auth>.

```bash
docker compose down         # keeps data
docker compose down -v      # deletes both databases
```

`down -v` is also the only way to apply edits to the Keycloak realm import,
since Keycloak imports a realm only when it does not already exist. It is
required once after upgrading past the 2024 schema too: Flyway creates the
application schema from its own baseline and refuses a database Hibernate
built.

## Configuration

| Variable | Purpose |
|---|---|
| `HOST` | Public hostname. Drives the nginx server name, certificate filenames, Keycloak's issuer and the frontend's public origin |
| `KEYCLOAK_ADMIN`, `KEYCLOAK_ADMIN_PASSWORD` | Keycloak master realm administrator |
| `KEYCLOAK_CLIENT_SECRET` | Confidential OIDC client secret, read by both Keycloak and the frontend |
| `API_DATABASE_USER`, `API_DATABASE_PASSWORD` | Application database |
| `IAM_DATABASE_USER`, `IAM_DATABASE_PASSWORD` | Keycloak database |
| `KEYCLOAK_ADMIN_EMAIL`, `..._APPLICATION_PASSWORD` | SMTP, needed only if email verification is enabled |
| `KEYCLOAK_GOOGLE_*`, `KEYCLOAK_GITHUB_*` | Identity providers, disabled by default |

## Development

`docker-compose.override.yml` publishes PostgreSQL on `127.0.0.1:5432`,
Keycloak on `8081` and the API on `8080`, so either half can run on the host
against containerised dependencies.

```bash
docker compose stop api
cd backend && ./gradlew bootRun

docker compose stop frontend
cd frontend && npm ci && npm run dev
```

The backend reads `DATABASE_URL`, `DATABASE_USERNAME`, `DATABASE_PASSWORD`,
`ISSUER` and `JWK_SET_URI`. The frontend reads a `frontend/.env` containing
`API`, `KEYCLOAK_ISSUER`, `KEYCLOAK_CLIENT_ID`, `KEYCLOAK_CLIENT_SECRET` and
`ORIGIN`. Signing in also needs `${ORIGIN}/signin/callback` among the
`fintracker` client's redirect URIs in Keycloak.

Tool versions are pinned in `mise.toml`. Without a local JDK, Gradle build and
format tasks can run in a container instead:

```bash
docker run --rm -v "$PWD/backend":/src -w /src eclipse-temurin:21-jdk-alpine \
  ./gradlew --no-daemon spotlessApply
```

That covers `bootJar`, `spotlessCheck` and `wrapper`. Running `bootRun` this
way needs the container on the compose network, so a local JDK is simpler for
the app itself.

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
docker run --rm -v "$PWD/backend":/src \
  -v /var/run/docker.sock:/var/run/docker.sock \
  -e DOCKER_HOST=unix:///var/run/docker.sock \
  -e TESTCONTAINERS_RYUK_DISABLED=true \
  -w /src eclipse-temurin:21-jdk ./gradlew --no-daemon integrationTest
```

The socket source is `/var/run/docker.sock`, the path inside the VM, because
Rancher Desktop cannot bind-mount the host-side `~/.rd/docker.sock`. Ryuk,
the Testcontainers reaper, is disabled because it would need its own
connection back from a sibling container; the JVM shutdown hook removes the
database container instead, so a killed run can leave it behind. Testcontainers is pinned to 1.21.4 in `build.gradle`, because the version Spring
Boot manages asks for a Docker API that Docker 29 rejects.

Tests marked `@Disabled` are not broken. Each one encodes correct behaviour
against a defect that still exists, and names the defect in its reason.

## Layout

```
backend/        Spring Boot API, package me.t0fig.fintracker
  controller/   REST endpoints under /api/v1
  service/      business logic and transaction boundaries
  repository/   Spring Data JPA interfaces
  model/        entities, DTOs, recurrence rules
frontend/
  src/routes/   pages, each with a +page.server.ts loader
  src/lib/      API client, one module per resource
volumes/        nginx config, Keycloak realm, TLS material
```

## License

MIT. See [LICENSE](LICENSE).
