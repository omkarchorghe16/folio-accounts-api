# Architecture of folio-accounts-api

Who a person is: registration, sign in, sessions, roles, page access, preferences and the site's contact details. It is the
only service that issues tokens; the others only check them. The whole system:
`../folio-pro-ui/docs/architecture.md`.

## Where it sits

```mermaid
flowchart LR
    apps[Web and iPhone apps] -->|/api/v1/auth, registration,<br/>accounts, admin, site| nginx[nginx of folio-pro-ui]
    nginx --> api[folio-accounts-api<br/>8083]
    api --> db[(PostgreSQL folio_pro<br/>schema accounts)]
    portfolio[folio-portfolio-api] -->|GET /auth/jwks| api
    feed[folio-market-feed-svc] -->|GET /auth/jwks| api
    api -->|health| portfolio
    api -->|health| feed
    api -->|status and AI figures| prom[Prometheus]
```

## Technologies

Java 21, Spring Boot 4.2, Spring Data JPA with `ddl-auto: validate`, Flyway, Nimbus JOSE (RS256 tokens), BCrypt, Caffeine,
Bucket4j, Micrometer. Checked by JUnit 5, Testcontainers, ArchUnit, SpotBugs, JaCoCo and an OpenAPI snapshot.

## A request

```mermaid
flowchart LR
    req[Request] --> log[RequestLoggingFilter<br/>X-Request-ID, one log line]
    log --> limit[PublicRateLimitFilter<br/>sign in, registration, recovery]
    limit --> auth[AuthInterceptor<br/>signature, session active,<br/>role for /admin]
    auth --> controller[Controller] --> service[Service<br/>transaction] --> repo[Repository]
    service -.->|exception| problem[ApiExceptionHandler<br/>RFC 9457 body]
```

`/auth`, `/registration` and `/site` are open and skip the interceptor. `/accounts/**` needs any signed-in person,
`/admin/**` an admin.

## Main flow: a session

```mermaid
sequenceDiagram
    participant C as App
    participant A as accounts
    participant D as Database
    C->>A: login (email, password)
    A->>D: account, failed attempts
    A->>D: new session, hash of the refresh token
    A-->>C: access token (15 min) and refresh token (30 days)
    C->>A: refresh (refresh token)
    A->>D: spend the old token, store the hash of the new one
    A-->>C: new pair
    C->>A: logout, or an admin ends the session
    A->>D: session ended
```

## Packages

One package per feature: `registration`, `recovery`, `auth`, `session`, `account`, `feature`, `preferences`, `site`, `admin`,
`reference`, with `identity` (the account and its recovery code), `mail` and `common` below them. Which class serves which
path: [code-map.md](code-map.md). Fields and token rules: [accounts.md](accounts.md).

## Decisions

| Decision | Why |
|---|---|
| Asymmetric tokens and a public key endpoint | The other services check a token without a shared secret and without a call per request |
| A refresh token works once and only its hash is stored | A stolen database gives no usable token |
| Sessions in the database, checked here on every call | Ending a session works at once here; the other services follow when the access token ends (15 minutes at most) |
| Recovery by a code instead of email | No mail provider is needed; the email way is kept dormant |
| Deleting an account is soft | The data stays and the address becomes free again |

## Known limits

- The attempt limiter and the rate limits are in memory: a restart clears them, and a second instance would count on its own.
- A refresh token used twice is refused, but the session it belongs to is not ended.
- Old sign-in activity and ended sessions are never purged.
