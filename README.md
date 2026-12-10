<p align="center">
  <img src="frontend/static/mark.svg" width="72" height="72" alt="">
</p>

<h1 align="center">Fintracker</h1>

<p align="center">
  A self-hosted personal finance tracker: spending and income by category,
  monthly budgets, bank statement import and PDF reports, on phone and desktop.
</p>

<p align="center">
  <a href="https://github.com/t0fig/fintracker/actions/workflows/ci.yml"><img alt="CI status" src="https://github.com/t0fig/fintracker/actions/workflows/ci.yml/badge.svg"></a>
  <a href="LICENSE"><img alt="License: MIT" src="https://img.shields.io/badge/license-MIT-blue"></a>
  <img alt="Images for amd64 and arm64" src="https://img.shields.io/badge/images-amd64%20%7C%20arm64-2496ed">
</p>

<p align="center">
  <a href="#features">Features</a> |
  <a href="#engineering-highlights">Engineering</a> |
  <a href="#architecture">Architecture</a> |
  <a href="#quick-start">Quick start</a> |
  <a href="docs/development.md">Development guide</a>
</p>

![Home: the month's net as the main figure beside spending and income, and six months of income and spending](docs/screenshots/home-light.png)

## Features

| Area | What it does |
|---|---|
| Transactions | Month view grouped by day, with search by payee or note and filters by category, tag, type and amount |
| Budgets | A monthly limit per spending category, with what is left and which categories are close to or over |
| Bank import | Reads a bank's CSV statement: finds the header, guesses columns and date formats, lists the rows it cannot read, skips duplicates and remembers the setup for that bank |
| Recurring | Daily, weekly, monthly or yearly entries, ending on a date, after a set count or never, added on schedule |
| Categories and tags | Categories in groups, with a starter set for new accounts; tags for labels that cut across categories |
| Reports | PDF with totals by category, day and tag |
| Backup | CSV export and restore, optionally encrypted with a password |
| Accounts | Several per user, each in its own currency, with no conversion between them |
| Sign-in | Keycloak, with self-registration and optional Google or GitHub sign-in |
| Demo | A private account with a year of sample data for two hours, no sign-up |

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

## Engineering highlights

- **Tokens stay on the server.** The SvelteKit server is a backend for the
  frontend and the confidential OIDC client (code flow with PKCE), so the
  browser holds only an opaque `HttpOnly` session cookie. The end-to-end suite
  asserts that no token appears in a page.
- **Tenancy is checked twice.** Every account-owned endpoint names the account
  in its path, and one argument resolver answers 404 unless the signed-in user
  owns it, so another user's account ids are not even confirmed. Every query
  on user data is still scoped by account or owner, and integration tests try
  to cross accounts and users.
- **A hardened edge.** nginx rate-limits requests, sign-in posts and demo
  starts, and answers 404 for Keycloak's admin console and master realm.
  Pages carry a nonce-based CSP, Keycloak locks out repeated failed sign-ins,
  and the API accepts only tokens issued for its own audience.
- **Read-then-insert writes are serialised per account.** Bank import, CSV
  restore and the recurring job check what exists before inserting. A
  per-account PostgreSQL advisory lock, held until commit, keeps two of them,
  such as a double-submitted import, from racing into duplicate rows.
- **Generated code is checked for drift.** The frontend's TypeScript types come
  from `backend/openapi.json`, which springdoc renders from the controllers,
  and the jOOQ classes come from the schema Flyway migrates. All of it is
  committed, and a check fails in CI when any of it is out of date.
- **Tested against real dependencies.** Integration tests run on PostgreSQL 18
  in Testcontainers rather than an in-memory stand-in, and jqwik property tests
  cover recurrence dates and the CSV round trip. A Playwright suite walks every
  page in UTC, UTC+14 and UTC-8 to catch day-boundary bugs, with axe
  accessibility checks. CI runs it on x86 and ARM and publishes only the images
  it tested.
- **A public demo without admin rights.** No web-facing component holds
  Keycloak admin rights: the 20 demo seats are users created by the realm
  import. The API admits a seat only while a lease bound to the visitor's
  sign-in session is active. Ending the demo deletes the seat's data at once;
  an expired lease is swept within five minutes.

## Architecture

```mermaid
flowchart LR
  browser([Browser]) -- HTTPS --> nginx
  subgraph compose [Docker Compose]
    nginx[nginx<br/>TLS, rate limits]
    frontend[SvelteKit SSR<br/>OIDC client]
    iam[Keycloak<br/>sign-in pages]
    api[Spring Boot API<br/>JWT resource server]
    db[(PostgreSQL<br/>fintracker_db, keycloak_db)]
  end
  nginx -- "/" --> frontend
  nginx -- "/auth" --> iam
  frontend -- bearer token --> api
  api -- JWKS --> iam
  api --> db
  iam --> db
```

Only nginx is published. The frontend cannot reach the database, the API
reaches Keycloak over a private network, and the API and Keycloak each have a
database login that can open only their own database. Every container has a
memory limit, and the whole stack peaks at about 0.75 GiB under the
end-to-end suite.

| Layer | Choice |
|---|---|
| API | Java 21, Spring Boot 4.1, jOOQ, OAuth2 resource server |
| Frontend | SvelteKit 3, Svelte 5, TypeScript, Tailwind 4 |
| Auth | Keycloak 26, openid-client |
| Data | PostgreSQL 18, schema managed by Flyway |
| Reports | Thymeleaf rendered to PDF with Flying Saucer and OpenPDF |
| Runtime | Docker Compose, images published to `ghcr.io` |

## Quick start

Needs Docker with Compose v2, given at least 8 GiB of memory for the first
build, and [mkcert](https://github.com/FiloSottile/mkcert).

```bash
echo "127.0.0.1 fintracker.com" | sudo tee -a /etc/hosts
mkcert -install
mkcert -cert-file volumes/tls/fintracker.com.pem \
       -key-file  volumes/tls/fintracker.com-key.pem fintracker.com
cp "$(mkcert -CAROOT)/rootCA.pem" volumes/tls/
cp .env.template .env       # then fill in the values
docker compose up -d --build
```

Open <https://fintracker.com> and register, or choose "Try the demo".
`fintracker.com` is only a local name, set by the hosts entry above. The
[development guide](docs/development.md) explains each variable and covers
the dev setup, tests and the code layout.

## License

MIT. See [LICENSE](LICENSE). The recurring-transaction model (a repetition
with its frequency and end rule, and how its dates are worked out) was
adapted from [BudgetMaster](https://github.com/deadlocker8/BudgetMaster) by
Robert Goldmann, also MIT. Third-party material in this repository, and where
the dependencies' licences can be found, is listed in [NOTICE.md](NOTICE.md).
