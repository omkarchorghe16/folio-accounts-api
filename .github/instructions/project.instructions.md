---
applyTo: "**"
---

# Project rules: folio-accounts-api

Repository-specific rules. The shared rules in the other `.github/instructions/` files (managed by dev-standards)
also apply; where this file is more specific, it wins. Edit this file here.

## Database

Local and dev (Docker, and Kubernetes namespace `dev`) use one database: `folio_pro` on the Mac's PostgreSQL.
Never create another one in Docker or Kubernetes (no database service, StatefulSet or volume). Tests keep their
throwaway databases.

## Layout and reference classes

- Base package `com.foliopro.accounts`, one package per feature: `registration`, `auth`, `account`, `reference` (professions,
  countries, states, sectors, industries), `admin` (controllers only) and `common` (`config`, `exception`). Reference
  classes to copy: `registration/RegistrationService` (rules collected into one `InvalidRegistrationException`),
  `auth/AuthService` and `auth/TokenService`, `reference/ProfessionService`.
- Plain Java, no Lombok. JPA entities are the domain noun without a suffix (`Account`, `Profession`). Public methods are
  verb + noun (`registerAccount`, `listProfessions`).
- Tables live in schema `accounts` (Flyway `schemas: accounts`, Hibernate `default_schema`). Flyway owns the schema
  (`ddl-auto: validate`); every change is a new `V<n>__*.sql`. Never read or map the tables of the other services.
- Security: passwords are BCrypt hashes (`spring-security-crypto` only, no Spring Security filter chain). Access tokens are
  RS256 JWTs made by `TokenService`; `AuthInterceptor` guards `/api/v1/accounts/**` and `/api/v1/admin/**`. Refresh tokens
  are stored as SHA-256 hashes. Never log a password, token, email or request body; error logs name fields only. A wrong
  email and a wrong password must stay indistinguishable (same message, status and rough timing).
- The admin is an `accounts` row with role ADMIN, created by `AdminAccountSeeder` from `app.auth.admin-username` and
  `admin-password` when no admin exists (development defaults admin / admin; its personal details are placeholders).
  Do not give it more logic until the next session decides what it owns.
- Tests: MockMvc against in-memory H2 with the `test` profile (set by surefire, `application-test.yml`). The H2 URL needs
  `DATABASE_TO_LOWER=TRUE;CASE_INSENSITIVE_IDENTIFIERS=TRUE` for the lower-case schema. Use a new email per test.
  `PostgresMigrationIntegrationTest` (Testcontainers, tag `postgres`, profile `postgres`) runs the real migrations on PostgreSQL 16
  in Docker; `-DexcludedGroups=postgres` leaves it out.
- Observability: Micrometer counters `accounts.registrations`, `accounts.logins` and `accounts.recoveries` (tag `outcome`: reset, failed, temporary, unlocked); request metrics
  come from the framework. No personal data in tags. Caches (Caffeine, `common/config/CacheConfig`) report `cache.gets` per
  cache; the Grafana panel "Cache hit ratio" is in `../folio-pro-ui/k8s/logging/folio-overview-dashboard.json`.
- Rate limit: `common/ratelimit/PublicRateLimitFilter` (Bucket4j) limits the POST endpoints anyone can call, per client
  address per minute: `login` (sign in, admin sign in, refresh: 30), `registration` (6) and `recovery` (forgot and reset password,
  reset with the recovery code, confirm email: 6), settings under `ratelimit:`. The address is the LAST `X-Forwarded-For` entry (what nginx appended; earlier
  entries can be forged, so keep the service port closed to the outside). Past the limit: 429, `Retry-After` and the standard
  problem. It adds to the per-email lock of `LoginAttemptLimiter`. The address is never logged. A new public POST goes into
  `GROUP_OF_PATH` and `PublicRateLimitFilterTest`. Tests run with `ratelimit.enabled=false` (`application-test.yml`);
  `RateLimitWiringTest` turns it on. The filter reads the path with
  `common/config/RequestPaths.of(request)`, never `getRequestURI()`: Spring decodes the path before it finds the controller, so an
  encoded letter would otherwise get past the limit. Metric `ratelimit_requests_total{group,scope,result}`, panel on the overview dashboard.
- No email is sent (`MAIL_MODE=log`), so getting back in uses the recovery code (`identity/RecoveryCodes`, only its SHA-256 hash is
  stored; `recovery/RecoveryCodeResetService`; wrong codes count in `LoginAttemptLimiter` under `code:<email>`) and, when both the
  password and the code are lost, an admin's temporary password (`account/TemporaryPasswordService`, flag `must_change_password`). A
  wrong email and a wrong code must stay indistinguishable. Every new password goes through `common/security/PasswordPolicy`
  (72 bytes, common passwords, no name or email in it). The emailed-link endpoints stay but are dormant (`docs/accounts.md`).
- Errors: always `Problems.of(status, message, details)` (RFC 9457 `application/problem+json` plus `message`, `details` and
  `timestamp` that the web app reads); never a hand-built map or a record. A new handler goes in `ApiExceptionHandler`;
  `ErrorContractTest` shows the shape.
- Caching: `@Cacheable` on a read that is asked for often and changes rarely, `@CacheEvict` on every method that writes the
  same data, and a short expiry as the safety net. `FeatureService.listFeatures` (per role and app) is cached for 5 minutes and
  dropped by `setEnabled`, `setMarketEnabled` and `applyChanges`. The caches live in one instance's memory, so with more
  than one replica a change reaches the others only when their entries expire.
- Page switches: `role_feature_access` is the web app per role, `mobile_feature_access` the iOS and Android apps for users (an admin
  sees every page on a phone). A migration that adds a page adds its rows to both; the Android rows stay off until there is an app.
  Keys that start with `link-` are links to other websites: on everywhere at first, with a switch for both roles in every app
  (`admin_enabled` in `mobile_feature_access`).
- The Angular app (`../folio-pro-ui`) calls this service; a contract change also needs its `proxy.conf.json`, nginx
  template and `docs/code-map.md`.

## Documentation

Start from `docs/INDEX.md`. When behavior, routes, services, endpoints or setup change, update the matching file in the
same commit; `docs/code-map.md` lists the code, and `bash scripts/check-docs.sh` checks it.

## JSON (Jackson 3)

- Spring Boot 4 uses Jackson 3: classes are in `tools.jackson.*` (annotations stay in `com.fasterxml.jackson.annotation`) and
  its exceptions are unchecked. Read a `JsonNode` with a default (`asString("")`, `asInt(0)`): the forms without one throw on
  a missing or odd value. Keep `spring.jackson.use-jackson2-defaults: true`; tests build theirs with
  `JsonMapper.builderWithJackson2Defaults()`.

## Static checks (SpotBugs and ArchUnit)

Both run in `mvn verify` (and so in CI) and fail the build.

- **SpotBugs** (with FindSecBugs, medium confidence and above) scans the compiled main code. Run it alone with
  `mvn compile spotbugs:check`. Fix a finding first. Only when it is not a bug here, accept it in `spotbugs-exclude.xml` with the
  reason written above the entry, as narrow as possible (a bug pattern and a class), never a package.
- **ArchUnit** `ArchitectureTest` holds the structure rules of these instructions: controllers do not use repositories, services
  and repositories do not know controllers, no `@Transactional` on controllers or repositories, names, and no application-wide
  `controller`, `service`, `dto` or `model` package. No field injection and no Lombok; entities have no `Entity` suffix.
- Feature packages have no cycles (`common` is left out): the rule is strict. `identity` (`Account`) is the base that `auth`,
  `recovery` and `session` build on; `account`, `registration` and the admin packages sit above them. The token types
  (`AuthenticatedUser`, `Role`, `AuthProperties`, `LoginAttemptLimiter`) are in `common.security` so any package can use them.
  A new rule goes into `ArchitectureTest`; fix the code before you add an exception.

## Before finishing

- [ ] Tests pass (`mvn test`).
- [ ] `bash scripts/check-docs.sh` passes.
- [ ] Affected docs and skills updated.
