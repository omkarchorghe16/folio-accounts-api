# Documentation index

Open the one file that answers your question; do not read the whole README.

| Question | File |
|---|---|
| I am new: what does it talk to, how do sessions and tokens flow, why is it built so? | `docs/architecture.md` (Mermaid diagrams) |
| Where is the code for X, and what does it call or store? | `docs/code-map.md` |
| What are the registration fields, the rules, the tables and how do tokens work? | `docs/accounts.md` |
| What are the exact paths, parameters, bodies and status codes? (generated) | `docs/api-reference.md` (from `docs/openapi.json`) |
| How do I run it locally or in Docker? | `docs/setup.md` |
| What is done, what is next? | `docs/plan.md` |
| What rules must code follow? | `.github/instructions/*.instructions.md` and `.github/skills/*/SKILL.md` |

## Keeping them current

| Change | Update |
|---|---|
| Controller, endpoint, DTO, table or migration | `docs/code-map.md`, `docs/openapi.json` and `docs/api-reference.md` (regenerate), `docs/accounts.md`, the Postman collection, and `../folio-pro-ui` (its `proxy.conf.json`, nginx template and `docs/code-map.md`) if the contract changed |
| Commands, URLs, ports | `README.md` quick start and `docs/setup.md` |
| A finished or new task | tick it in `docs/plan.md` |
| Technology, main flow or design decision | `docs/architecture.md`; token and field rules in `docs/accounts.md` |

Every endpoint, parameter and request field needs a description in Swagger: `@Operation(description = ...)` for the endpoint, and an annotation or
`src/main/resources/openapi/descriptions.properties` (read by `common/config/OpenApiDescriptions`) for the others. `OpenApiSnapshotTest` names what is
missing.

Regenerate the API reference: `mvn test -Dtest=OpenApiSnapshotTest -Dopenapi.update=true`, then
`python3 scripts/openapi-to-md.py`, and commit `docs/openapi.json` and `docs/api-reference.md`.
`bash scripts/check-docs.sh` (also run by the pipeline) checks the code map, the links and the generated reference.
