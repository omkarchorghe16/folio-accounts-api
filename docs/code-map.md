# Code map

Keep this file in step with the code: when a controller, table or migration is added, moved or removed, change it here in the same commit
(`scripts/check-docs.sh` checks this).

| Controller | Base path | Service | Tables |
|---|---|---|---|
| `registration/RegistrationController` | `/api/v1/registration` (`POST`, `GET /options`) | `RegistrationService`, `RegistrationOptionsService` | accounts, account_investment_focus; reads professions, countries, states, investment_sectors, investment_industries |
| `recovery/RecoveryController` | `/api/v1/auth` (`reset-with-code`, and the dormant `forgot-password`, `reset-password`, `confirm-email`; no sign in) | `recovery/RecoveryCodeResetService`, `identity/RecoveryCodes`, `common/security/PasswordPolicy`, `recovery/PasswordRecoveryService`, `recovery/EmailChangeService`, `mail/EmailSender` (`LoggingEmailSender` or `SmtpEmailSender`) | accounts, account_tokens, refresh_tokens |
| `auth/AuthController` | `/api/v1/auth` (`login`, `admin/login`, `refresh`, `logout`, `jwks`) | `AuthService`, `TokenService`, `LoginAttemptLimiter` | accounts (read), refresh_tokens |
| `account/AccountController` | `/api/v1/accounts/me` (`GET`) | `AccountService` | accounts, account_investment_focus |
| `account/ProfileController` | `/api/v1/accounts/me` (`PUT`, `password`, `recovery-code`, `email`, `sessions`, `sessions/{id}`, `activity`) | `account/ProfileService`, `account/AccountDetailsService` (the rules shared with registration), `session/SessionService`, `session/ActivityRecorder` | accounts, account_investment_focus, sessions, refresh_tokens, login_activity |
| `feature/FeatureController` | `/api/v1/accounts/features` | `feature/FeatureService` (answer cached per role and app in Caffeine, 5 minutes, dropped when an admin saves a switch); `?platform=WEB, IOS, ANDROID` | feature_flags, role_feature_access, mobile_feature_access |
| `admin/AdminFeatureController` | `/api/v1/admin/features` (batch `PUT`, `{key}/roles/{role}`, `{key}/roles/{role}/markets/{market}`) | `feature/FeatureService` | feature_flags, role_feature_access, mobile_feature_access |
| `preferences/PreferencesController` | `/api/v1/accounts/me/preferences` | `preferences/PreferencesService` | account_preferences |
| `site/SiteController` | `/api/v1/site` (no token) | `site/SiteService` | site_settings |
| `admin/AdminSiteController` | `/api/v1/admin/site` | `site/SiteService` | site_settings |
| `admin/AdminSessionController` | `/api/v1/admin` (`activity`, `sessions`, `sessions/{id}`) | `session/SessionService`, `session/ActivityRecorder` | sessions, login_activity |
| `admin/AdminProfessionController` | `/api/v1/admin/professions` | `reference/ProfessionService` | professions |
| `admin/AdminIndustryController` | `/api/v1/admin/industries` | `reference/IndustryService` | investment_industries, investment_sectors |
| `admin/AdminAccountController` | `/api/v1/admin/accounts` (list, `{id}/temporary-password`, `{id}/unlock`, DELETE `{id}`) | `AccountService`, `account/AccountDeletionService`, `account/TemporaryPasswordService`, `account/AccountUnlockService` | accounts |
| `admin/AdminSystemController` | `GET /api/v1/admin/system/status` | health of the three services (`/actuator/health`), their last five minutes from Prometheus and the accounts in numbers (`admin/system/SystemStatusService`; `app.monitoring.*`, env `MONITOR_*`) | accounts, user_sessions, login_activity |
| `admin/AdminAlertController` | `/api/v1/admin/alerts` (`GET`, `POST /seen`) | the alerts of the last seven days, read from the rules in Prometheus (`admin/alert/AlertService`, words in `AlertKind`), the last database backup, and when each admin last looked; `BackupMetrics` offers the backup time to Prometheus | alert_views, backup_runs |
| `admin/AdminCheckController` | `/api/v1/admin/checks` (`GET`, `PUT /{check}`) | when each health and service check of the Admin page last ran and whether it passed, reported by the web app (`admin/check/AdminCheckService`, names in `AdminCheck`) | admin_check_runs |
| `admin/AdminUserController` | `/api/v1/admin/admins` (list, add, `PUT {id}` change username, name and email, `{id}/invite`, `{id}/disable`, `{id}/enable`, set password) | `account/AdminManagementService`, `recovery/PasswordRecoveryService` (the invitation email) | accounts, account_tokens |

Other code: `auth/AuthInterceptor` (checks the token, and that its session is still active, on `/api/v1/accounts/**` and `/api/v1/admin/**`),
`common/config/RequestLoggingFilter` (request id and one log line per request), `common/exception/ApiExceptionHandler`
(error shape and status codes).

| Migration | What it does |
|---|---|
| `V1__create_accounts.sql` | Schema `accounts`: professions, countries, states, investment_sectors, investment_industries, accounts, account_investment_focus, refresh_tokens, with the starter lists |
| `V4__feature_flags.sql` | `feature_flags`: one on/off switch per menu page of the web app (all on at first) |
| `V5__role_page_access.sql` | `role_feature_access`: page access per role; the switches of V4 become the USER row, ADMIN gets all |
| `V6__crypto_for_users.sql` | opens the Crypto page to the USER role |
| `V7__site_settings.sql` | `site_settings`: company contact and app store links for the About page |
| `V8__account_preferences.sql` | `account_preferences`: start page, default market and hide-amounts choice of the Settings page |
| `V13__recovery_code.sql` | `accounts.recovery_code_hash` and `recovery_code_created_at` (the recovery code, hashed), `must_change_password` (an admin's temporary password), `date_of_birth` optional, and the `registrationOpen` site setting |
| `V14__deleted_account_email.sql` | `accounts.email_before_deletion`: a deleted account's address moves here and `email` gets a placeholder, so the address is free again |
| `V15__notes_page.sql` | the Notes page switch (`notes`), on for both roles |
| `V16__alerts_and_backups.sql` | `backup_runs` (written by folio-pro-ui `scripts/backup-db.sh`) and `alert_views` (when an admin last opened the alerts) |
| `V17__compare_page.sql` | the Compare page switch (`compare`), on for both roles |
| `V22__website_switches_per_app.sql` | website links: US ETFs apart from US stocks, two for the IPO page, and `mobile_feature_access.admin_enabled` (admins in the phone apps, for website links only); all on, earlier choices copied |
| `V21__website_link_switches.sql` | a switch for each website icon beside a stock, ETF or mutual fund (`link-…` in `feature_flags`): on in the web app, off for Android |
| `V20__admin_check_runs.sql` | `admin_check_runs`: the last run of each check of the Admin page |
| `V19__compare_more.sql` | the switch `compare-more` (Compare 3 or 4): on for admins, off for users and the phone apps |
| `V18__mobile_page_access.sql` | `mobile_feature_access`: page and market switches of the iOS and Android apps, for users only; iOS copied from the web app, Android off |
| `V12__market_access.sql` | `feature_flags.has_us/has_india` and `role_feature_access.us_enabled/india_enabled`: a switch per role and market on the pages that have markets |
| `V11__account_tokens.sql` | `account_tokens`: one-time emailed links (password reset, new email), stored as hashes |
| `V10__theme_preference.sql` | the colour theme (DARK or LIGHT) of the Settings page |
| `V9__display_preferences_and_account_deletion.sql` | date and number format, compact tables and AI provider choices; `accounts.deleted_at` for a soft delete |
| `V3__sessions_and_activity.sql` | `sessions` (one per sign in), `login_activity` (the log), and `refresh_tokens.session_id` |
| `V2__admin_account.sql` | Adds `username` and `role` to accounts (the admin is an account; `auth/AdminAccountSeeder` creates it at start-up) |
