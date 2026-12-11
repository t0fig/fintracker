# Frontend

SvelteKit 3 and Svelte 5 with TypeScript, rendered on the server, styled with
Tailwind 4. No component library.

## Layering

`+page.svelte` -> `+page.server.ts` -> `src/lib/utils/<resource>Requests.ts`
-> `src/lib/utils/requestHelpers.ts` -> API.

- All API access is server-side. `requestHelpers.ts` imports
  `$app/env/private`, so importing it from a `.svelte` file breaks the build.
  A new runtime variable must also be declared in `src/env.ts`, which
  validates it at boot.
- Every protected `+page.server.ts` and `+server.ts` calls
  `getAccessToken(event)` from `src/lib/utils/session.ts`. It is the only auth
  guard and sends a signed-out visitor to sign in and back.
- Account pages live under `src/routes/a/[account=integer]/`. Request helpers
  call account-scoped resources by their bare path (`/transactions`), and
  `requestHelpers.ts` prefixes `/accounts/{id}` from the route's `account`
  parameter, throwing outside an `/a/` route. The scoped paths are listed in
  `src/lib/utils/accountScope.ts`. Components build links with
  `resolve("/a/[account=integer]/...", { account: pageAccount() })`; pure path
  rules are in `src/lib/utils/accountPaths.ts`.
- Types come from `src/lib/api-types.ts`, generated from the backend's
  OpenAPI file, and are named in `src/lib/api.ts`, which wraps responses in
  `Complete<...>` because the API writes every field.
- `event.locals.session` is set in `hooks.server.ts`. Never return it from a
  `load`, since load data is serialized into the page; return booleans, as
  `+layout.server.ts` does with `signedIn`.

## Conventions

- Runes everywhere: `$props`, `$state`, `$derived`, `$bindable`, snippets and
  `{@render}`. `page` comes from `$app/state`, not `$app/stores`.
- Routes are `+page.svelte` plus `+page.server.ts`, and dynamic segments use
  the `integer` matcher, as in `[id=integer]`. One root `+error.svelte`
  renders every error.
- Binary downloads are `+server.ts` endpoints that pass the API response
  through `proxyDownload`: the PDF is a `GET` with the filter query, the CSV
  export a `POST`, so its password stays out of the URL.
- Navigation is links, never a redirecting action. List state such as period,
  filters and limit lives in the URL and is read by `load`; the API gets dates
  through `apiQuery`, never the `month` key.
- Kit 3 ignores `data-sveltekit-noscroll` and `keepfocus` without an error
  outside dev; a link that must keep the scroll uses
  `data-sveltekit-reset="false"`. Links rendered on the server are relative,
  so compare them as URLs, as `navCurrent` does, never as strings.
- Forms post to actions with `use:enhance={createForm(...).enhance}` from
  `src/lib/utils/forms.svelte.ts`. Actions use `invalid`, `submit` and
  `loadOrFail` from `src/lib/utils/actions.ts` and are declared
  `satisfies Actions`. A single-form page uses the `default` action, and a
  save redirects to its list with `?saved=`.
- Schemas are zod 4 in `src/lib/utils/schemas.ts` and form-to-DTO mapping is
  in `src/lib/utils/builders.ts`, both tested. Keep new logic there, not in
  `+page.server.ts`, which cannot be tested.
- A field in a component that has other `$state` binds to its own `$state`,
  seeded once from the initial value. A one-way `value={initial.x}` is
  re-applied whenever the template effect it shares reruns, which wipes what
  the user typed.
- Visual primitives are in `src/lib/ui`, form widgets and the shell in
  `src/lib/components`. Widgets render native inputs, so a form posts the same
  names it always did.
- Display labels are in `src/lib/utils/labels.ts`; money and day labels are in
  `src/lib/utils/format.ts`, fixed to `en-US` so server and browser agree.
  Dates are ISO end to end; `formatDate` in `src/lib/utils/dates.ts` is for
  display only.
- Reads go through `readJson`, which throws `ApiError` on a non-2xx status.
  Creates return 201 and updates 204, so check `res.ok`, never `=== 200`.
- Imports use `#lib/...` with the file extension, also inside `src/lib`.
- Styling uses the tokens in `src/app.css` (`canvas`, `surface`, `subtle`,
  `line`, `fg`, `muted`, `accent`, `income`, `danger` and others), never raw
  palette colours. The accent is only for primary actions, the current place
  and focus; green, amber and red are reserved for money states. Icons are
  `@lucide/svelte` and dark mode is the `.dark` class on `<html>`.
- Sign in and sign out are plain POST forms to `/signin` and `/signout`, not
  enhanced: the response redirects to Keycloak, which needs a full page load.
- The CSP is set in `vite.config.ts`. Kit adds nonces to its own scripts; an
  inline script in `app.html` needs `nonce="%sveltekit.nonce%"`.
- UI strings are hardcoded English; there is no i18n layer.

## Tests

- `npm test` runs Vitest over the modules that do not import `$app/env`.
  Route files and `requestHelpers.ts` stay untested, which is why logic lives
  in testable modules: the auth flow in `src/lib/server/auth/oidc.ts` with its
  dependencies passed in, and the action helpers in `src/lib/utils/actions.ts`.
  Pages are covered by the browser suite in `e2e/`.
- A known defect gets an `it.fails` test of the correct behaviour, never a
  passing test of the broken one.
