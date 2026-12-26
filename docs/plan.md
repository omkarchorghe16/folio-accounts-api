# Plan and progress

Tick a box when the task is done and tested; add new tasks as they appear.

## Decisions

- Own repository and service (`folio-accounts-api`, port 8083); tables in schema `accounts` of the shared `folio_pro` database.
- Real sign in: email and password, BCrypt, RS256 access tokens, rotating refresh tokens.
- Admin is an account row (account 1: username `admin`, password `admin`, placeholder details), seeded at start-up. Its tokens still carry no account id; what the admin account owns in the other services is decided in the next session (phase 3).
- One person, one account: only that person sees their data (US and India both). Needs phase 3.
- Risk profile is optional; at least one investment focus is required.

## Phase 1: the service

- [x] Repository from the shared standards (rules, skills, docs checks, CI)
- [x] Schema and starter lists (professions, countries, US and India states, sectors and industries)
- [x] Registration endpoint with validation and the options endpoint
- [x] Sign in, refresh, sign out, attempt limit, admin sign in, public key
- [x] Admin endpoints: professions, industries, account list
- [x] Tests (33) and coverage gate (90%)
- [x] Docs, OpenAPI snapshot, Postman collection
- [x] Publish the repository to GitHub and turn on its CI
- [x] Local Kubernetes deploy (`scripts/deploy-local-k8s.sh`, own secret `folio-accounts-secrets`, signing key kept in it; wired into the UI repo's `deploy-local-k8s.sh` and `folio-pro.sh`; running in `dev` 2026-12-18)
- [x] CI deploy workflow `.github/workflows/deploy-dev.yml` (no GitHub secrets needed; off until `KUBE_DEPLOY_ENABLED` is `true`)
- [x] Register the `folio-dev` self-hosted runner for this repository, set `KUBE_DEPLOY_ENABLED`, and watch the first deploy (every push to `main` now deploys)
- [ ] Dashboard panel for `accounts.logins` and `accounts.registrations` (in the observability repo)

## Phase 2: the web app

- [x] nginx entries (`ACCOUNTS_API_URL`, compose, k8s env) for `/api/v1/auth`, `registration`, `accounts`, `admin`; the dev server calls 8083 directly (CORS), so `proxy.conf.json` needs none
- [x] Registration page (new design, all sections)
- [x] Real sign in page, token storage (`sessionStorage`), guard for signed-in pages, sign out button
- [x] Run the whole flow in a browser against the running service (register, wrong password, sign in, reload; 2026-12-18)

## Phase 3: separate each person's data

- [x] folio-portfolio-api checks tokens (public key from `/api/v1/auth/jwks`). folio-market-feed-svc does not check them yet: it holds no personal data
- [x] Filter every endpoint by the signed-in account instead of the fixed user 1 (2026-12-19; `ALLOW_ANONYMOUS=true` still answers a call with no token as user 1, for the iOS app)
- [x] The existing user 1 data stays with account 1, the admin
- [x] Attach the token to every web call; handle expiry with a refresh
- [x] Set `ALLOW_ANONYMOUS=false` once the iOS app signs in (deployments 2026-12-22, code default 2026-12-26)

## Phase 4: the admin work

- [x] Every admin endpoint of the other services listed: only folio-market-feed-svc has them (`/api/prompts` for the AI prompts; the sync and run actions `/api/digest/run`, `/api/india/nse/sync`, `/api/us/nasdaq/sync`, `/api/mutual-funds/sync`; health checks). folio-portfolio-api has none.
- [x] Admin page is admin-only in the web app (`adminGuard`, Admin link hidden for people); the page has an Admin accounts section
- [x] The admin is stored in the accounts tables (V2 migration, seeder; done 2026-12-19)
- [x] More than one admin: list, add, set password (`/api/v1/admin/admins`, 2026-12-19)
- [ ] Move prompt editing and the sync/run actions into this service. Not done on purpose: they depend on folio-market-feed-svc's prompt files, `ai_prompts.prompts` logic and sync jobs, so moving them means duplicating that code, and that service must check admin tokens first (phase 3). Decide next session: move, or keep them there and protect them with the admin token.
- [x] Change own password (the admin has a profile like anyone, 2026-12-19)
- [ ] Real personal details for account 1 (now editable on the Profile page)
- [x] Disable and enable an admin (`POST /api/v1/admin/admins/{id}/disable|enable`, 2026-12-22)

## Later

- [x] Profile page and API: show and edit the saved details, change password (2026-12-19)
- [x] Sessions (one per sign in, token carries its id) and the activity log of sign-ins, sign-outs and password changes; admin view (V3, 2026-12-19)
- [x] Forgot password and email change with emailed one-time links (V11, 2026-12-19). Emails go to the log until SMTP is configured
- [ ] Email check at registration (the same links, not wired yet)
- [ ] Set `MAIL_MODE=smtp` with a real provider (owner), then check a reset email arrives
- [ ] Purge old `login_activity` lines and ended sessions (retention)
- [ ] Trusted client address (`X-Forwarded-For` only from the proxy); keep the sign-in limiter across restarts
- [ ] Notify by email on a new sign-in or password change; limit sessions per account; MFA
- [x] Per-role page access (V4, V5), crypto open to every role (V6), website details edited by the admin (V7)
- [x] Settings saved per account: start page, default market, hide amounts (V8); date and number format, compact tables, AI provider (V9); theme, dark by default (V10)
- [x] Delete my account, backend only and soft: `DELETE /api/v1/accounts/me` marks the account `DELETED`, ends its sign-ins and keeps its data (V9). No screen yet, on purpose
- [ ] iOS sign in

## Sign in and registration without email (2026-12-21)

- [x] Recovery code at registration, reset with the code, a new code from the profile (V13)
- [x] Admin temporary password (`must_change_password`)
- [x] Change the email at once with the password (no link)
- [x] Date of birth and investment focus optional; password policy (common passwords, name or email in it); hidden field for robots; admin switch to close registration
- [x] Admin unlock of a locked sign in (`POST /admin/accounts/{id}/unlock`) and recovery flags in the account list
- [ ] Web app: registration, forgot password, profile and admin screens for the above (next)
- [ ] Later: verified email, emailed reset links and alert emails (needs a domain and a mail provider), switched on from an admin toggle; the recovery code stays as the fallback
- [ ] iOS app: sign in, registration, recovery (after the web)
- [ ] Decide whether to delete the dormant emailed-link code (`PasswordRecoveryService.requestReset`, `confirm`) once nobody needs it
