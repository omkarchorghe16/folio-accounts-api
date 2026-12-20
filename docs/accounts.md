# Accounts, registration and sign in

## Registration fields

| Field | Required | Rule |
|---|---|---|
| firstName, lastName | yes | letters, spaces, apostrophes and hyphens; at most 60 |
| email | yes | valid, at most 254; saved in lower case; one account per email (409 otherwise) |
| password | yes | 8 to 72 characters (72 bytes), at least one letter and one digit; stored as a BCrypt hash |
| dateOfBirth | yes | in the past; 18 to 120 years old; the age is worked out, never typed |
| countryCode | yes | one of `GET /registration/options` |
| stateCode | when the country has states | United States and India have lists; other countries must leave it blank |
| city, address | no | at most 80 and 200 |
| professionId | no | an active profession |
| annualIncome | no | 0 or more, in the currency of the country |
| riskTolerance, riskCapacity | no | 0 to 100 (what the person accepts; what the person can afford) |
| retirementTargetAmount, retirementTargetYear | no | amount 0 or more; year from this year to 80 years ahead |
| currentYearTarget | no | 0 or more |
| industryIds | yes, 1 to 30 | active industries of the investment focus list |

All broken rules are returned together in `details` (field name to message), so a form can mark every field at once.

Every error, of any endpoint, is an RFC 9457 problem (`application/problem+json`): `type`, `title`, `status`, `detail` and
`instance`, plus `message` (the same text as `detail`), `details` (`{}` when no field is meant) and `timestamp` for the web app.
Spring's own request errors (an unsupported media type, a missing parameter) keep their status, and a `429` carries `Retry-After`.

## Rate limits

The POST endpoints anyone can reach are limited per client address and minute (`ratelimit:` in `application.yml`): sign in, admin
sign in and refresh 30, registration 6, forgot and reset password and email confirmation 6. Past a limit the answer is `429` with
`Retry-After` and the wait in `detail`. This adds to the lock of one email after 5 wrong passwords. nginx writes the address it sees
as the last `X-Forwarded-For` entry and that one is used; locally every browser shares one address.

## Tables (schema `accounts`)

`accounts`, `account_investment_focus`, `refresh_tokens`, `sessions`, `login_activity`, `feature_flags`, `role_feature_access`, and the lists `professions`, `countries`, `states`,
`investment_sectors`, `investment_industries`. The lists are seeded by `V1__create_accounts.sql`; the admin endpoints add,
rename and hide professions and industries (hidden ones disappear from the form; accounts that chose them keep them).
The industry list is this service's own (11 sectors, about 55 industries), not a copy of the sector catalog of
folio-market-feed-svc, so the two services do not read each other's tables.

## Sign in and tokens

- `POST /api/v1/auth/login` gives an access token (RS256 JWT, 15 minutes, holds the account id and role) and an opaque
  refresh token (30 days; only its SHA-256 hash is stored). Send `Authorization: Bearer <access token>`.
- `POST /api/v1/auth/refresh` swaps a refresh token for a new pair; the old one stops working. `logout` ends it.
- A wrong email and a wrong password give the same 401 and take about the same time. Five wrong passwords for one email
  within 15 minutes give 429 with `Retry-After` (kept in memory, so a restart forgets it).
- `POST /api/v1/auth/admin/login` signs in the admin: an `accounts` row with `role = ADMIN` found by `username` (BCrypt
  password). The row is created at start-up by `AdminAccountSeeder` when no admin exists (account 1 in the dev database:
  username `admin`, password `admin` from `ADMIN_USERNAME` / `ADMIN_PASSWORD`, email `admin@folio-pro.local`, placeholder
  details: born 1990-01-01, US, risk 50 / 50, first industry as focus; replace them later). The token has role
  `ADMIN`; like anyone's sign in it is a session with a refresh token. More admins: `GET/POST /api/v1/admin/admins`, `POST /api/v1/admin/admins/{id}/invite` and `PUT /api/v1/admin/admins/{id}/password` (admin token; a new admin gets placeholder birth date and country; username has no `@`). The admin cannot use the people sign in, and a person cannot use this one. Paths under `/api/v1/admin` need it (403 for a normal token).
- Every sign in is a **session** (table `sessions`: device address and browser text, last active, expiry). The access
  token carries the session id (`sid`); a token works only while its session is active, so signing out, ending a session
  or changing the password stops a token at once, not after 15 minutes. Renewing a sign in keeps the session; `last
  active` is the time of the last renewal.
- `GET /api/v1/auth/jwks` is the public key as a JWK Set. Other services will check tokens with it, so only this service
  can make one.

## Profile

All under `/api/v1/accounts/me`, for the signed-in person (the admin has a profile too):

- `GET` the account; `PUT` changes it. `PUT` takes the whole form (everything except email and password), follows the same
  rules as registration (`AccountDetailsService`), and clears an optional value that is left out. The email is changed
  with `POST /email` (below).
- `POST /password` with the current and the new password: a wrong current password is a 400 on `currentPassword` (and
  counts toward the same 5-attempt limit); on success every other session of the account is ended.
- `GET /sessions` lists the active sign-ins (`current` marks the one that asked); `DELETE /sessions/{id}` ends one
  (404 for anyone else's id).
- `GET /activity` is the person's own activity log, newest first.

Admin: `GET /api/v1/admin/activity?accountId=` (everyone's, or one account's), `GET /api/v1/admin/sessions` (the 200 most
recently active), `DELETE /api/v1/admin/sessions/{id}`.

## Forgot password and changing the email (table `account_tokens`)

Both start from a one-time link sent by email (`mail/EmailSender`; in `log` mode the email is written to the service log).
A token is 256 random bits; only its SHA-256 hash is stored, a link works once, and asking again closes the earlier link.

- `POST /api/v1/auth/forgot-password {email}` always answers 202, whatever the address, so it cannot show who has an account.
  An active person's account gets a link valid for 60 minutes; the admin account (its address is not a real mailbox; another
  admin sets its password) and deleted accounts get nothing. More than 5 requests for one address in the lock window give 429.
- `POST /api/v1/auth/reset-password {token, newPassword}` sets the password (same rules as a password change), uses the link
  up, ends every sign-in of the account, lifts a sign-in lock and emails a notice. A bad, used or expired link is a 400 on `token`.
- `POST /api/v1/accounts/me/email {newEmail, password}` (signed in) checks the password (a wrong one counts toward the password
  limit), refuses the current or a taken address (400 on `newEmail`), emails a confirmation link to the NEW address (valid 24
  hours) and a notice, with the new address partly hidden, to the old one. The address does not change yet.
- `POST /api/v1/auth/confirm-email {token}` (no sign in: the link is the proof) makes the new address the account's, tells the
  old address, and answers `{email}`. Other sign-ins stay; the next sign in uses the new address.

## Page access by role (tables `feature_flags`, `role_feature_access`)

`feature_flags` lists the pages of the web app: `dashboard`, `portfolio`, `sectors`, `stocks`, `ipo`, `etfs`, `crypto`,
`mutual-funds`, `watchlist-us`, `watchlist-india`. `role_feature_access` says, per role (`ADMIN`, `USER`), whether the role may
open each page; a missing row means on. `GET /api/v1/accounts/features` (any signed-in person) lists the pages as the caller's
role sees them (`isEnabled`). Admin only: `GET /api/v1/admin/features` is the matrix (each page with `access.ADMIN` and
`access.USER`), and `PUT /api/v1/admin/features` with `{"changes": [{"key": "crypto", "role": "USER", "isEnabled": false}, {"key": "ipo", "role": "USER", "indiaEnabled": false}]}` changes
several switches in one transaction (the Admin page's Submit button): only the switches named in a change are touched, all changes
are saved or none, and the whole matrix is answered. `PUT /api/v1/admin/features/{key}/roles/{role}` (and `.../markets/{market}`)
with `{"isEnabled": false}` still changes one cell. Everything is kept in the database across restarts. The web app hides a page that is off for the person's role from the menus and sends a direct visit
to the dashboard. **Markets:** a page that shows US or India data (`dashboard`, `portfolio`, `sectors`, `stocks`, `ipo`, `etfs`; `mutual-funds` is India only) also has a switch per role for each market (`role_feature_access.us_enabled`, `india_enabled`; `feature_flags.has_us`, `has_india` say which markets a page has). `GET /api/v1/accounts/features` adds `usEnabled` and `indiaEnabled` (true for a market the page does not have), the admin matrix adds `markets` and `marketAccess` (market, then role), and `PUT /api/v1/admin/features/{key}/roles/{role}/markets/{US|INDIA}` changes one. The page switch and the market switches are separate: turning a page off keeps its market choices. Crypto and the two watchlist pages have no market switches (the watchlist pages are one market each). Profile, Admin, Logs and Page access are not in the list: they cannot be switched off. This hides pages;
the data is protected by the token check of folio-portfolio-api (a user only ever gets their own data).

## Adding an admin (and sending them their login)

`POST /api/v1/admin/admins` without a `password` creates the admin with a password nobody knows and emails them (to the email on the form) their username and a link, valid 24 hours, to choose their own password at `/reset-password?token=…`. The link is an `ADMIN_INVITE` row of `account_tokens`, stored as a hash and usable once; `POST /api/v1/admin/admins/{id}/invite` sends a fresh one and closes the earlier. A password is never sent or shown. With a `password` the admin is created as before and nothing is sent. In `MAIL_MODE=log` the email is only in the service log.

## Settings choices (table `account_preferences`)

What a person picks on the Settings page, kept with the account so it follows them to every device: `startPage` (a page key
of `feature_flags`, or empty for the app's own), `defaultMarket` (`US` or `INDIA`), `hideAmounts`, `dateFormat` (`DMY` 19 Dec 2026,
`MDY` Dec 19, 2026 or `ISO` 2026-12-19), `numberFormat` (`AUTO` by currency, `INTERNATIONAL` 1,234,567 or `INDIAN` 12,34,567),
`compactTables`, `aiProvider` (`GEMINI` or `GROQ`) and `theme` (`DARK`, the default, or `LIGHT`; left out of a `PUT`, it stays as it was). `GET` and `PUT
/api/v1/accounts/me/preferences` (any signed-in person, own account only); no row means the defaults (empty, `US`, false, `DMY`, `AUTO`, false, `GEMINI`).

## Deleting an account

`DELETE /api/v1/accounts/me` with `{"password": "…"}` deletes the caller's own account softly: `accounts.status` becomes
`DELETED` (`deleted_at` is set), every sign in of the account ends and the activity log records `ACCOUNT_DELETED`. Nothing is
erased, so the data in the other services stays. Sign in and refresh already accept only `ACTIVE` accounts, so the person
cannot come back, and the email stays taken. A wrong password is a 400 on `password` and counts against the password limit;
an admin account answers 403. There is no screen for it yet.

## Website details (table `site_settings`)

Company legal name, registration, phone, email, address, website and the Android and iOS store links, one row each, for the
web app's About page. `GET /api/v1/site` is open to everyone (no token; an empty value means not set). Admin only:
`PUT /api/v1/admin/site` saves all eight values (empty clears one; a bad email, phone or non-http(s) link is a 400).

## Activity log (table `login_activity`)

Events: `LOGIN_SUCCESS`, `LOGIN_FAILED` (detail: unknown email, wrong password, not a person account), `LOGIN_BLOCKED`
(too many wrong passwords), `LOGOUT`, `SESSION_ENDED` (by the person, from another device, or by an admin),
`PASSWORD_CHANGED`, `PASSWORD_CHANGE_FAILED`, `PROFILE_UPDATED`, `ACCOUNT_DELETED`, `PASSWORD_RESET_REQUESTED`, `PASSWORD_RESET`, `EMAIL_CHANGE_REQUESTED`, `EMAIL_CHANGED`. Each line has the account (empty when the email of a
failed sign in is nobody's), the session, the time, the device address and the browser text. The email, password and
tokens are never stored there. The address is the first `X-Forwarded-For` value or the connection's address; a caller can
set that header, so it is for people to read and never decides anything. Lines are never deleted yet (see
`docs/plan.md`).

## Privacy

Passwords, tokens, emails and request bodies are never logged (the one exception is `MAIL_MODE=log`, a development setting that writes whole emails, links included, to the log); error logs name fields only. The admin account list shows
no income, address or targets. Metrics: `accounts.registrations` and `accounts.logins` (tag `outcome`), `accounts.activity` (tag `event`), plus the
framework's request metrics at `/actuator/prometheus`.
