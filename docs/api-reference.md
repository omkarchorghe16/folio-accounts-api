# API reference

Generated from `docs/openapi.json` by `scripts/openapi-to-md.py`. Do not edit by hand.

**Folio Accounts API** (v1). 55 endpoints. `*` marks a required parameter.

## Accounts

| Method | Path | Summary | Parameters | Body | Responses |
|---|---|---|---|---|---|
| GET | `/api/v1/accounts/me` | Get my account |  |  | 200 |

## Admin accounts

| Method | Path | Summary | Parameters | Body | Responses |
|---|---|---|---|---|---|
| GET | `/api/v1/admin/accounts` | List accounts, newest first | page (query), size (query), q (query) |  | 200 |
| DELETE | `/api/v1/admin/accounts/{accountId}` | Delete a person's account (soft) | accountId* (path) |  | 204 |
| POST | `/api/v1/admin/accounts/{accountId}/temporary-password` | Give a person a temporary password | accountId* (path) |  | 200 |
| POST | `/api/v1/admin/accounts/{accountId}/unlock` | Open a locked sign in | accountId* (path) |  | 200 |

## Admin activity

| Method | Path | Summary | Parameters | Body | Responses |
|---|---|---|---|---|---|
| GET | `/api/v1/admin/activity` | List sign-in activity, newest first | accountId (query), page (query), size (query) |  | 200 |
| GET | `/api/v1/admin/sessions` | List the active sign-ins of everyone |  |  | 200 |
| DELETE | `/api/v1/admin/sessions/{sessionId}` | End any sign-in | sessionId* (path) |  | 204 |

## Admin admins

| Method | Path | Summary | Parameters | Body | Responses |
|---|---|---|---|---|---|
| GET | `/api/v1/admin/admins` | List the admin accounts |  |  | 200 |
| POST | `/api/v1/admin/admins` | Add an admin |  | AdminCreateRequest | 201 |
| PUT | `/api/v1/admin/admins/{adminId}` | Change an admin's username, name and email | adminId* (path) | AdminUpdateRequest | 200 |
| POST | `/api/v1/admin/admins/{adminId}/disable` | Switch an admin off | adminId* (path) |  | 200 |
| POST | `/api/v1/admin/admins/{adminId}/enable` | Switch a disabled admin back on | adminId* (path) |  | 200 |
| POST | `/api/v1/admin/admins/{adminId}/invite` | Send the admin's invitation again | adminId* (path) |  | 202 |
| PUT | `/api/v1/admin/admins/{adminId}/password` | Set an admin's password | adminId* (path) | AdminPasswordRequest | 204 |

## Admin alerts

| Method | Path | Summary | Parameters | Body | Responses |
|---|---|---|---|---|---|
| GET | `/api/v1/admin/alerts` | The alerts of the last seven days |  |  | 200 |
| POST | `/api/v1/admin/alerts/seen` | Mark every alert as seen by this admin |  |  | 204 |

## Admin checks

| Method | Path | Summary | Parameters | Body | Responses |
|---|---|---|---|---|---|
| GET | `/api/v1/admin/checks` | Every check and how its last run went |  |  | 200 |
| PUT | `/api/v1/admin/checks/{check}` | Save that a check was run just now | check* (path) | CheckRunRequest | 200 |

## Admin features

| Method | Path | Summary | Parameters | Body | Responses |
|---|---|---|---|---|---|
| GET | `/api/v1/admin/features` | List every page with the access of each role | platform (query) |  | 200 |
| PUT | `/api/v1/admin/features` | Change several page and market switches at once | platform (query) | FeatureBatchRequest | 200 |
| PUT | `/api/v1/admin/features/{key}/roles/{role}` | Let a role open a page of the web app, or not | key* (path), role* (path) | FeatureUpdateRequest | 200 |
| PUT | `/api/v1/admin/features/{key}/roles/{role}/markets/{market}` | Let a role use one market (US or INDIA) on a page of the web app, or not | key* (path), role* (path), market* (path) | FeatureUpdateRequest | 200 |

## Admin industries

| Method | Path | Summary | Parameters | Body | Responses |
|---|---|---|---|---|---|
| GET | `/api/v1/admin/industries` | List all industries, including hidden ones |  |  | 200 |
| POST | `/api/v1/admin/industries` | Add an industry to a sector |  | IndustryRequest | 201 |
| PUT | `/api/v1/admin/industries/{industryId}` | Rename, hide or show an industry | industryId* (path) | IndustryRequest | 200 |

## Admin professions

| Method | Path | Summary | Parameters | Body | Responses |
|---|---|---|---|---|---|
| GET | `/api/v1/admin/professions` | List all professions, including hidden ones |  |  | 200 |
| POST | `/api/v1/admin/professions` | Add a profession |  | ProfessionRequest | 201 |
| PUT | `/api/v1/admin/professions/{professionId}` | Rename, reorder, hide or show a profession | professionId* (path) | ProfessionRequest | 200 |

## Admin site

| Method | Path | Summary | Parameters | Body | Responses |
|---|---|---|---|---|---|
| PUT | `/api/v1/admin/site` | Save the company details and store links |  | SiteSettings | 200 |

## Admin system status

| Method | Path | Summary | Parameters | Body | Responses |
|---|---|---|---|---|---|
| GET | `/api/v1/admin/system/ai` | How the AI analyses are doing | range (query) |  | 200 |
| GET | `/api/v1/admin/system/status` | Health, performance and usage of the system |  |  | 200 |

## Auth

| Method | Path | Summary | Parameters | Body | Responses |
|---|---|---|---|---|---|
| POST | `/api/v1/auth/admin/login` | Sign in as the admin |  | AdminLoginRequest | 200 |
| GET | `/api/v1/auth/jwks` | Get the public key that checks access tokens |  |  | 200 |
| POST | `/api/v1/auth/login` | Sign in with email and password |  | LoginRequest | 200 |
| POST | `/api/v1/auth/logout` | Sign out |  | RefreshRequest | 204 |
| POST | `/api/v1/auth/refresh` | Swap a refresh token for a new access token and refresh token |  | RefreshRequest | 200 |

## Features

| Method | Path | Summary | Parameters | Body | Responses |
|---|---|---|---|---|---|
| GET | `/api/v1/accounts/features` | List the pages and whether the caller's role may open them | platform (query) |  | 200 |

## Preferences

| Method | Path | Summary | Parameters | Body | Responses |
|---|---|---|---|---|---|
| GET | `/api/v1/accounts/me/preferences` | My Settings choices |  |  | 200 |
| PUT | `/api/v1/accounts/me/preferences` | Save my Settings choices |  | PreferencesRequest | 200 |

## Profile

| Method | Path | Summary | Parameters | Body | Responses |
|---|---|---|---|---|---|
| PUT | `/api/v1/accounts/me` | Change my profile |  | ProfileUpdateRequest | 200 |
| DELETE | `/api/v1/accounts/me` | Delete my account |  | AccountDeleteRequest | 204 |
| GET | `/api/v1/accounts/me/activity` | List my sign-in activity | page (query), size (query) |  | 200 |
| POST | `/api/v1/accounts/me/email` | Change my email address |  | EmailChangeRequest | 200 |
| POST | `/api/v1/accounts/me/password` | Change my password |  | PasswordChangeRequest | 204 |
| POST | `/api/v1/accounts/me/recovery-code` | Make a new recovery code |  | RecoveryCodeRequest | 200 |
| GET | `/api/v1/accounts/me/sessions` | List my active sign-ins |  |  | 200 |
| DELETE | `/api/v1/accounts/me/sessions/{sessionId}` | End one of my sign-ins | sessionId* (path) |  | 204 |

## Recovery

| Method | Path | Summary | Parameters | Body | Responses |
|---|---|---|---|---|---|
| POST | `/api/v1/auth/confirm-email` | Confirm a new email address with the emailed link |  | ConfirmEmailRequest | 200 |
| POST | `/api/v1/auth/forgot-password` | Email a link to reset the password |  | ForgotPasswordRequest | 202 |
| POST | `/api/v1/auth/reset-password` | Choose a new password with the emailed link |  | ResetPasswordRequest | 204 |
| POST | `/api/v1/auth/reset-with-code` | Choose a new password with the recovery code |  | ResetWithCodeRequest | 200 |

## Registration

| Method | Path | Summary | Parameters | Body | Responses |
|---|---|---|---|---|---|
| POST | `/api/v1/registration` | Register a new account |  | RegistrationRequest | 201 |
| GET | `/api/v1/registration/options` | Get the lists of the registration form |  |  | 200 |

## Site

| Method | Path | Summary | Parameters | Body | Responses |
|---|---|---|---|---|---|
| GET | `/api/v1/site` | The company details and app store links |  |  | 200 |
