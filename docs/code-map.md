# Code map

Keep this file in step with the code: when a controller, table or migration is added, moved or removed, change it here in the same commit
(`scripts/check-docs.sh` checks this).

| Controller | Base path | Service | Tables |
|---|---|---|---|
| `registration/RegistrationController` | `/api/v1/registration` (`POST`, `GET /options`) | `RegistrationService`, `RegistrationOptionsService` | accounts, account_investment_focus; reads professions, countries, states, investment_sectors, investment_industries |
| `auth/AuthController` | `/api/v1/auth` (`login`, `admin/login`, `refresh`, `logout`, `jwks`) | `AuthService`, `TokenService`, `LoginAttemptLimiter` | accounts (read), refresh_tokens |
| `account/AccountController` | `/api/v1/accounts/me` | `AccountService` | accounts, account_investment_focus |
| `admin/AdminProfessionController` | `/api/v1/admin/professions` | `reference/ProfessionService` | professions |
| `admin/AdminIndustryController` | `/api/v1/admin/industries` | `reference/IndustryService` | investment_industries, investment_sectors |
| `admin/AdminAccountController` | `/api/v1/admin/accounts` | `AccountService` | accounts |
| `admin/AdminUserController` | `/api/v1/admin/admins` (list, add, set password) | `account/AdminManagementService` | accounts |

Other code: `auth/AuthInterceptor` (checks the token on `/api/v1/accounts/**` and `/api/v1/admin/**`),
`common/config/RequestLoggingFilter` (request id and one log line per request), `common/exception/ApiExceptionHandler`
(error shape and status codes).

| Migration | What it does |
|---|---|
| `V1__create_accounts.sql` | Schema `accounts`: professions, countries, states, investment_sectors, investment_industries, accounts, account_investment_focus, refresh_tokens, with the starter lists |
| `V2__admin_account.sql` | Adds `username` and `role` to accounts (the admin is an account; `auth/AdminAccountSeeder` creates it at start-up) |
