# Setup

## Run locally

1. PostgreSQL with the shared database `folio_pro` on `localhost:5432` (user `folio_pro`). The user needs `CREATE` on the
   database: the service creates its own schema `accounts` on first start.
2. `mvn spring-boot:run` serves http://localhost:8083 (Swagger UI at `/swagger-ui.html`, health at `/actuator/health`).
3. Flyway keeps its history in schema `accounts`, so it never touches the tables of the other services.

## Run on Kubernetes (Docker Desktop)

`docker build --tag folio-accounts-api:<tag> .` then `bash scripts/deploy-local-k8s.sh <tag>`. The script creates the
git-ignored `application-k8s.env` when missing (database values copied from `../folio-portfolio-api/application-k8s.env`,
admin `admin` / `admin`, a new RSA key pair so tokens survive restarts), keeps it in the secret `folio-accounts-secrets`
and smoke-tests readiness and the registration lists. There is no ingress: the UI's nginx forwards `/api/v1/auth`,
`registration`, `accounts` and `admin` to the service.

## Run in Docker

`cp .env.example .env`, then `docker compose up --build -d`. Compose runs only this API; the database stays on the Mac.

## Settings (environment variables)

| Variable | Default | Meaning |
|---|---|---|
| `POSTGRES_URL`, `POSTGRES_USER`, `POSTGRES_PASSWORD` | local `folio_pro` | database |
| `SERVER_PORT` | 8083 | port |
| `FRONTEND_ORIGIN` | http://localhost:4200 | the origin allowed by CORS |
| `ADMIN_USERNAME`, `ADMIN_PASSWORD` | admin, admin | the admin account's username and password, used only when the admin account is first created; change outside local use |
| `AUTH_PRIVATE_KEY_PEM`, `AUTH_PUBLIC_KEY_PEM` | empty | RSA key pair (PKCS#8 and X.509 PEM) that signs tokens. Empty creates a key per start, so tokens stop working after a restart |
| `AUTH_ACCESS_TOKEN_MINUTES`, `AUTH_REFRESH_TOKEN_DAYS` | 5, 30 | token lifetimes; an ended session works in the other two services until its access token expires |
| `MAIL_MODE` | `log` | `log` writes each email (a reset or confirmation link included) to the service log instead of sending it, for development; `smtp` sends it |
| `MAIL_FROM` | no-reply@folio-pro.local | sender address of every email |
| `APP_PUBLIC_URL` | http://localhost:4200 | where people open the web app; the links in emails start with it (the Kubernetes deployment sets http://localhost:8090) |
| `SPRING_MAIL_HOST`, `SPRING_MAIL_PORT`, `SPRING_MAIL_USERNAME`, `SPRING_MAIL_PASSWORD` | empty, 587 | the SMTP server, used only when `MAIL_MODE=smtp` (also set `SPRING_MAIL_PROPERTIES_MAIL_SMTP_AUTH=true` and `..._STARTTLS_ENABLE=true` for most providers) |

Make a key pair: `openssl genpkey -algorithm RSA -pkeyopt rsa_keygen_bits:2048 -out private.pem`, then
`openssl pkcs8 -topk8 -nocrypt -in private.pem -out private-pkcs8.pem` and `openssl rsa -in private.pem -pubout -out public.pem`.
Put the PEM text in `.env` (never commit it).

**Sending real emails.** The app does not need email today: a forgotten password is reset with the recovery code and an admin can unlock a sign in or give a temporary password (`docs/accounts.md`). The rest of this paragraph is for the day the emailed links are switched on, and for the admin invitation. Until `MAIL_MODE=smtp` is set with a provider's SMTP details, a reset link is only written to the log: open Grafana > Logs (see the UI repository's `docs/logs.md`) and search for `Email not sent (log mode)`. Never leave `log` on where other people use the app, because the log would hold their reset links. On Kubernetes put the `MAIL_*` and `SPRING_MAIL_*` values in the secret `folio-accounts-secrets`.

Configuration changes take effect only after a restart.
