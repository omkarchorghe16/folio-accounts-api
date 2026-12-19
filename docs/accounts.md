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

## Tables (schema `accounts`)

`accounts`, `account_investment_focus`, `refresh_tokens`, and the lists `professions`, `countries`, `states`,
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
  `ADMIN`, no account id and no refresh token yet. More admins: `GET/POST /api/v1/admin/admins` and `PUT /api/v1/admin/admins/{id}/password` (admin token; a new admin gets placeholder birth date and country; username has no `@`). The admin cannot use the people sign in, and a person cannot use this one. Paths under `/api/v1/admin` need it (403 for a normal token).
- `GET /api/v1/auth/jwks` is the public key as a JWK Set. Other services will check tokens with it, so only this service
  can make one.

## Privacy

Passwords, tokens, emails and request bodies are never logged; error logs name fields only. The admin account list shows
no income, address or targets. Metrics: `accounts.registrations` and `accounts.logins` (tag `outcome`), plus the
framework's request metrics at `/actuator/prometheus`.
