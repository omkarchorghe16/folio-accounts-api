# folio-accounts-api

Accounts for Folio Pro: registration, sign in with email and password, tokens, and the admin lists (professions,
industries, accounts). Spring Boot 3 (Java 21) on port **8083**. The Angular app (`../folio-pro-ui`) calls it; later the
other two services (`../folio-portfolio-api`, `../folio-market-feed-svc`) check its tokens so each person sees only their
own data. All tables live in the schema `accounts` of the shared `folio_pro` PostgreSQL database.

## Quick start

| I want to | Command or URL | Details |
|---|---|---|
| Run it | `mvn spring-boot:run` (needs PostgreSQL on 5432; `cp .env.example .env` for Docker) | [docs/setup.md](docs/setup.md) |
| Run it in Docker | `docker compose up --build -d` | [docs/setup.md](docs/setup.md) |
| Test it | `mvn test` (in-memory H2, no database needed, plus `PostgresMigrationIntegrationTest` on a throwaway PostgreSQL 16 in Docker; it is skipped when Docker is not running, and `-DexcludedGroups=postgres` leaves it out); `mvn verify` adds the coverage gate | |
| Try the API | http://localhost:8083/swagger-ui.html | [docs/api-reference.md](docs/api-reference.md) |
| See what is done and what is next | [docs/plan.md](docs/plan.md) | |

## Documentation

| Topic | File |
|---|---|
| Which file answers what | [docs/INDEX.md](docs/INDEX.md) |
| Code → files, services, endpoints, tables | [docs/code-map.md](docs/code-map.md) |
| Registration fields, rules, tables and tokens | [docs/accounts.md](docs/accounts.md) |
| Exact paths, bodies and status codes (generated) | [docs/api-reference.md](docs/api-reference.md) |
| Progress and to-do list | [docs/plan.md](docs/plan.md) |

## Known gaps

- The admin is an account row (`role ADMIN`, username `admin`, password `admin` for now), created at start-up when missing.
- Other services do not check tokens yet, so data is not separated per person yet ([docs/plan.md](docs/plan.md), phase 3).
- Emails (password reset, new address) are written to the service log until an SMTP server is configured: see `docs/setup.md`, "Sending real emails". There is no email check at registration yet.
