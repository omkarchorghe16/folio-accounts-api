# Accounts, registration and sign in

## Registration fields

| Field | Required | Rule |
|---|---|---|
| firstName, lastName | yes | letters, spaces, apostrophes and hyphens; at most 60 |
| email | yes | valid, at most 254; saved in lower case; one account per email (409 otherwise) |
| password | yes | 8 to 72 characters (72 bytes), at least one letter and one digit, not a common password (`password1`, `Qwerty123`; list in `common-passwords.txt`) and without the email before the `@` or the first or last name in it; stored as a BCrypt hash |
| dateOfBirth | no | in the past; 18 to 120 years old; the age is worked out, never typed |
| countryCode | yes | one of `GET /registration/options` |
| stateCode | when the country has states | United States and India have lists; other countries must leave it blank |
| city, address | no | at most 80 and 200 |
| professionId | no | an active profession |
| annualIncome | no | 0 or more, in the currency of the country |
| riskTolerance, riskCapacity | no | 0 to 100 (what the person accepts; what the person can afford) |
| retirementTargetAmount, retirementTargetYear | no | amount 0 or more; year from this year to 80 years ahead |
| currentYearTarget | no | 0 or more |
| industryIds | no, up to 30 | active industries of the investment focus list |
| website | must stay empty | a hidden field for robots: a form-filling robot fills it and is refused (400 on `website`) |

All broken rules are returned together in `details` (field name to message), so a form can mark every field at once.

The answer (201) is the saved account plus `recoveryCode`, shown only now (see "Recovery code" below). The admin can close
registration (`registrationOpen` in the website details, `PUT /api/v1/admin/site`): then `POST /registration` answers 403.

Every error, of any endpoint, is an RFC 9457 problem (`application/problem+json`): `type`, `title`, `status`, `detail` and
`instance`, plus `message` (the same text as `detail`), `details` (`{}` when no field is meant) and `timestamp` for the web app.
Spring's own request errors (an unsupported media type, a missing parameter) keep their status, and a `429` carries `Retry-After`.

## Rate limits

The POST endpoints anyone can reach are limited per client address and minute (`ratelimit:` in `application.yml`): sign in, admin
sign in and refresh 30, registration 6, forgot and reset password, reset with the recovery code and email confirmation 6. Past a limit the answer is `429` with
`Retry-After` and the wait in `detail`. This adds to the lock of one email after 5 wrong passwords. nginx writes the address it sees
as the last `X-Forwarded-For` entry and that one is used; locally every browser shares one address.

## Tables (schema `accounts`)

`accounts`, `account_investment_focus`, `refresh_tokens`, `sessions`, `login_activity`, `feature_flags`, `role_feature_access`, `mobile_feature_access`, and the lists `professions`, `countries`, `states`,
`investment_sectors`, `investment_industries`. The lists are seeded by `V1__create_accounts.sql`; the admin endpoints add,
rename and hide professions and industries (hidden ones disappear from the form; accounts that chose them keep them).
The industry list is this service's own (11 sectors, about 55 industries), not a copy of the sector catalog of
folio-market-feed-svc, so the two services do not read each other's tables.

## Sign in and tokens

- `POST /api/v1/auth/login` gives an access token (RS256 JWT, 5 minutes, holds the account id and role) and an opaque
  refresh token (30 days; only its SHA-256 hash is stored). Send `Authorization: Bearer <access token>`.
- `POST /api/v1/auth/refresh` swaps a refresh token for a new pair; the old one stops working. `logout` ends it.
- A wrong email and a wrong password give the same 401 and take about the same time. Five wrong passwords for one email
  within 15 minutes give 429 with `Retry-After` (kept in memory, so a restart forgets it).
- `POST /api/v1/auth/admin/login` signs in the admin: an `accounts` row with `role = ADMIN` found by `username` (BCrypt
  password). The row is created at start-up by `AdminAccountSeeder` when no admin exists (account 1 in the dev database:
  username `admin`, password `admin` from `ADMIN_USERNAME` / `ADMIN_PASSWORD`, email `admin@folio-pro.local`, placeholder
  details: born 1990-01-01, US, risk 50 / 50, first industry as focus; replace them later). The token has role
  `ADMIN`; like anyone's sign in it is a session with a refresh token. More admins: `GET/POST /api/v1/admin/admins`, `POST /api/v1/admin/admins/{id}/invite`, `POST …/{id}/disable`, `POST …/{id}/enable` and `PUT /api/v1/admin/admins/{id}/password` (admin token; disabling switches an admin off without deleting it: status `DISABLED`, every sign-in ends, the admin sign in refuses it, and enabling brings it back with the old password; you cannot disable yourself or the last active admin (400 on `admin`); a new admin gets placeholder birth date and country; username has no `@`). The admin cannot use the people sign in, and a person cannot use this one. Paths under `/api/v1/admin` need it (403 for a normal token).
- Every sign in is a **session** (table `sessions`: device address and browser text, last active, expiry). The access
  token carries the session id (`sid`); a token works only while its session is active, so signing out, ending a session
  or changing the password stops a token at once, not after 5 minutes. Renewing a sign in keeps the session; `last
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

## Recovery code: getting back in without email

No email is sent (the mail mode stays `log`). Instead of an emailed link, a person who forgot the password uses a **recovery code**.
It has 16 characters from an alphabet without look-alikes (no 0, O, 1, I), shown as `K7QD-M2XP-9TBH-4WVE` (80 random bits). Only its
SHA-256 hash is stored (`accounts.recovery_code_hash`), so a copy of the table resets nobody. Case, spaces and hyphens do not matter
when it is typed.

- **Made** at registration (`recoveryCode` in the 201 answer), after every reset with a code (the answer holds the new one), and on
  request: `POST /api/v1/accounts/me/recovery-code {currentPassword}` (signed in; a wrong password is a 400 on `currentPassword` and
  counts toward the password limit; 403 for an admin). Making a new one stops the old one. It is never shown again.
- `POST /api/v1/auth/reset-with-code {email, recoveryCode, newPassword}` (no sign in) sets the password, uses the code up, ends every
  sign-in of the account, lifts a sign-in lock and answers `{recoveryCode}` (the new code). A wrong code and an unknown email give the
  same 400 on `recoveryCode`; wrong ones count per address (5, then 429 with `Retry-After`, even for the right code). A password that
  breaks the rules is a 400 on `newPassword` and the code is kept. Admins and deleted accounts cannot use it.
- Accounts made before the codes have none: `hasRecoveryCode` is false on `GET /api/v1/accounts/me`, and the client should ask the
  person to make one after signing in.
- **Admin help**, when both the password and the code are lost: `POST /api/v1/admin/accounts/{id}/temporary-password` answers a
  12-character password, shown only now, ends every sign-in of the account and sets `mustChangePassword` (also in the token answer
  of the sign in). Changing the password (`POST /accounts/me/password`) clears it. The flag is for clients to act on; the server does
  not block other calls until it is cleared. Admins' own passwords are set with `PUT /api/v1/admin/admins/{id}/password`.
- **Unlock:** `POST /api/v1/admin/accounts/{id}/unlock` clears the wrong-password and wrong-code counts of an active person's account
  (the lock is kept in memory for the lock time, 15 minutes by default) and answers `{wasLocked}`. It changes no password and ends no
  sign-in. `GET /api/v1/admin/accounts` shows per account `role`, `locked`, `hasRecoveryCode` and `mustChangePassword`, so the admin
  page can offer the right button (unlock, temporary password).
- Metric `accounts.recoveries{outcome=reset|failed|temporary|unlocked}`; panel "Password recoveries per outcome" on the accounts dashboard.

## Changing the email

`POST /api/v1/accounts/me/email {newEmail, password}` (signed in) checks the password (a wrong one counts toward the password limit),
refuses the current or a taken address (400 on `newEmail`) and changes it at once; no email is sent, other sign-ins stay and the next
sign in uses the new address. The answer is `{email}`. The address is only the sign-in name: it is not verified.

## Emailed links (dormant, table `account_tokens`)

`POST /api/v1/auth/forgot-password`, `POST /api/v1/auth/reset-password` and `POST /api/v1/auth/confirm-email` still exist and work,
for links already sent and for the admin invitation (`POST /api/v1/admin/admins` without a password emails a link to choose one), but
the web app and the iOS app do not offer them while no email is sent. A token is 256 random bits; only its SHA-256 hash is stored, a
link works once, and asking again closes the earlier link. Setting `MAIL_MODE=smtp` would turn them on again without code changes.

## Page access by role and app (tables `feature_flags`, `role_feature_access`, `mobile_feature_access`)

`feature_flags` lists the pages of the web app: `dashboard`, `portfolio`, `sectors`, `stocks`, `ipo`, `etfs`, `crypto`,
`mutual-funds`, `compare`, `notes`, `watchlist-us`, `watchlist-india`; and one part of a page, `compare-more` (a third and fourth item on Compare; off for users at first). The keys that start with `link-` are not pages either: each is one link to another website beside a stock, an ETF, a mutual fund or an IPO (`link-us-…` for US stocks, `link-us-etf-…`, `link-india-stock-…`, `link-india-etf-…`, `link-fund-…`, `link-ipo-…`; V21, V22, all on at first), which the web app shows below the pages on Admin > Page and website access. `role_feature_access` says, per role (`ADMIN`, `USER`), whether the role may
open each page; a missing row means on. `GET /api/v1/accounts/features` (any signed-in person) lists the pages as the caller's
role sees them (`isEnabled`). Admin only: `GET /api/v1/admin/features` is the matrix (each page with `access.ADMIN` and
`access.USER`), and `PUT /api/v1/admin/features` with `{"changes": [{"key": "crypto", "role": "USER", "isEnabled": false}, {"key": "ipo", "role": "USER", "indiaEnabled": false}]}` changes
several switches in one transaction (the Admin page's Submit button): only the switches named in a change are touched, all changes
are saved or none, and the whole matrix is answered. `PUT /api/v1/admin/features/{key}/roles/{role}` (and `.../markets/{market}`)
with `{"isEnabled": false}` still changes one cell. Everything is kept in the database across restarts. The web app hides a page that is off for the person's role from the menus and sends a direct visit
to the dashboard. **Markets:** a page that shows US or India data (`dashboard`, `portfolio`, `sectors`, `stocks`, `ipo`, `etfs`; `mutual-funds` is India only) also has a switch per role for each market (`role_feature_access.us_enabled`, `india_enabled`; `feature_flags.has_us`, `has_india` say which markets a page has). `GET /api/v1/accounts/features` adds `usEnabled` and `indiaEnabled` (true for a market the page does not have), the admin matrix adds `markets` and `marketAccess` (market, then role), and `PUT /api/v1/admin/features/{key}/roles/{role}/markets/{US|INDIA}` changes one. The page switch and the market switches are separate: turning a page off keeps its market choices. Crypto, Notes and the two watchlist pages have no market switches (the watchlist pages are one market each). Profile, Admin, Logs and Page access are not in the list: they cannot be switched off. This hides pages;
the data is protected by the token check of folio-portfolio-api (a user only ever gets their own data).

**Phone apps:** iOS and Android have their own switches (`mobile_feature_access`, one row per app and page, with the same market
switches), apart from the web app's. The three calls above take `platform=WEB`, `IOS` or `ANDROID`; without it they mean the web app.
In a phone app the page switches are for users only: an admin sees every page, `access.ADMIN` is always true and a change for ADMIN is a
400. The website links (`link-…`) have a switch for both roles there too (`mobile_feature_access.admin_enabled` is the admins'). iOS started as a copy of the web app's user switches, Android with every page off because there is no Android app yet. The iOS app
asks without `platform` for the pages, which so follow the web app's switches, and with `platform=IOS` for the website links.

## Adding an admin (and sending them their login)

`POST /api/v1/admin/admins` without a `password` creates the admin with a password nobody knows and emails them (to the email on the form) their username and a link, valid 24 hours, to choose their own password at `/reset-password?token=…`. The link is an `ADMIN_INVITE` row of `account_tokens`, stored as a hash and usable once; `POST /api/v1/admin/admins/{id}/invite` sends a fresh one and closes the earlier. A password is never sent or shown. With a `password` the admin is created as before and nothing is sent. In `MAIL_MODE=log` the email is only in the service log.

## Settings choices (table `account_preferences`)

What a person picks on the Settings page, kept with the account so it follows them to every device: `startPage` (a page key
of `feature_flags`, or empty for the app's own), `defaultMarket` (`US` or `INDIA`), `hideAmounts`, `dateFormat` (`DMY` 19 Dec 2026,
`MDY` Dec 19, 2026 or `ISO` 2026-12-19), `numberFormat` (`AUTO` by currency, `INTERNATIONAL` 1,234,567 or `INDIAN` 12,34,567),
`compactTables`, `aiProvider` (`GEMINI`, `GROQ` or `CLAUDE`, the paid one: the market feed refuses it for anyone but an admin) and `theme` (`DARK`, the default, or `LIGHT`; left out of a `PUT`, it stays as it was). `GET` and `PUT
/api/v1/accounts/me/preferences` (any signed-in person, own account only); no row means the defaults (empty, `US`, false, `DMY`, `AUTO`, false, `GEMINI`).

## Deleting an account

`DELETE /api/v1/accounts/me` with `{"password": "…"}` deletes the caller's own account softly: `accounts.status` becomes
`DELETED` (`deleted_at` is set), every sign in of the account ends and the activity log records `ACCOUNT_DELETED`. Nothing is
erased, so the data in the other services stays. Sign in and refresh already accept only `ACTIVE` accounts, so the person
cannot come back, and the email is free again (the address moves to `email_before_deletion`, V14, and `email` holds a placeholder nobody can use), so the same address can register a new account. A wrong password is a 400 on `password` and counts against the password limit;
an admin account answers 403. An admin deletes a person's account with `DELETE /api/v1/admin/accounts/{id}` (204; 404 for an admin or an account that is not active); the activity log then says "Deleted by an admin". The web app's Admin, People and recovery page has the button; there is no screen for the person's own delete yet.

## Website details (table `site_settings`)

Company legal name, registration, phone, email, address, website and the Android and iOS store links, one row each, for the
web app's About page. `GET /api/v1/site` is open to everyone (no token; an empty value means not set). Admin only:
`PUT /api/v1/admin/site` saves all eight values (empty clears one; a bad email, phone or non-http(s) link is a 400) and, when sent,
`registrationOpen` (`false` closes registration; leaving it out keeps the stored value; `GET /api/v1/site` returns it, true by default).

## Activity log (table `login_activity`)

Events: `LOGIN_SUCCESS`, `LOGIN_FAILED` (detail: unknown email, wrong password, not a person account), `LOGIN_BLOCKED`
(too many wrong passwords), `LOGOUT`, `SESSION_ENDED` (by the person, from another device, or by an admin),
`PASSWORD_CHANGED`, `PASSWORD_CHANGE_FAILED`, `PROFILE_UPDATED`, `ACCOUNT_DELETED`, `PASSWORD_RESET_REQUESTED`, `PASSWORD_RESET` (detail: with the recovery code), `PASSWORD_RESET_BY_ADMIN`, `ACCOUNT_UNLOCKED`, `ADMIN_DISABLED`, `ADMIN_ENABLED`, `RECOVERY_CODE_CREATED`, `EMAIL_CHANGE_REQUESTED`, `EMAIL_CHANGED`. Each line has the account (empty when the email of a
failed sign in is nobody's), the session, the time, the device address and the browser text. The email, password and
tokens are never stored there. The address is the first `X-Forwarded-For` value or the connection's address; a caller can
set that header, so it is for people to read and never decides anything. Lines are never deleted yet (see
`docs/plan.md`).

## Privacy

Passwords, tokens, emails and request bodies are never logged (the one exception is `MAIL_MODE=log`, a development setting that writes whole emails, links included, to the log); error logs name fields only. The admin account list shows
no income, address or targets. Metrics: `accounts.registrations` and `accounts.logins` (tag `outcome`), `accounts.activity` (tag `event`), plus the
framework's request metrics at `/actuator/prometheus`.

## System status

`GET /api/v1/admin/system/status` (admin) feeds the web page Admin > System status. It calls `/actuator/health` of the three services (a service that does not answer in `app.monitoring.timeout-millis` is DOWN) and, when `MONITOR_PROMETHEUS_URL` is set, asks Prometheus for each service's last five minutes: calls per second, the share of 5xx, the 95th percentile, heap, database pool and uptime. It also counts accounts by status, open sessions, and sign-ins, failures, blocked sign-ins and registrations of the last 24 hours. In the cluster the URLs are set in `k8s/deployment.yaml`.

## Editing admins and finding people

`PUT /api/v1/admin/admins/{id}` changes an admin's username, first name, last name and email (all required; a username or email another account has is a 409). `GET /api/v1/admin/accounts` takes `page`, `size` and `q`: with `q`, only accounts whose email, first name, last name or full name contains the text (case ignored), newest first.
