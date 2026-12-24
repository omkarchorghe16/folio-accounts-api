# folio-accounts-api — guide for Claude Code

`README.md` starts with a table of the URLs and commands. Read `docs/INDEX.md` to find the one file that answers a
question (`docs/code-map.md` maps the code to its files, services and endpoints); do not read the whole README.

## Database

Local and dev (Docker, and Kubernetes namespace `dev`) use one database: `folio_pro` on the Mac's PostgreSQL.
Never create another one in Docker or Kubernetes (no database service, StatefulSet or volume). Tests keep their
throwaway databases.

## Rules

Before any code change, use the `java-coding-standards` skill (`.claude/skills/java-coding-standards/SKILL.md`). It loads the
project rules, which live in `.github/` and are shared with GitHub Copilot:

- `.github/copilot-instructions.md`: product context and the list of rule files.
- `.github/instructions/project.instructions.md`: rules for this repository only.
- `.github/instructions/*.instructions.md` (the rest) and `.github/skills/*/SKILL.md`: shared standards and workflows.

### Where to change a rule

- Rules for this repository only: edit `project.instructions.md` or `copilot-instructions.md` here.
- Shared rules and skills (every file that starts with a `Managed by dev-standards` comment) are copied from
  https://github.com/omkarchorghe16/dev-standards (cloned at `../dev-standards`) and listed in
  `.github/dev-standards.lock`. Do not edit those copies here: change them in `../dev-standards`, run `./sync.sh --all`
  there and commit the result in each repository. `../dev-standards/sync.sh --check .` reports drift.

## What this is

Accounts for Folio Pro (port 8083): registration, sign in, tokens, admin lists. Sibling repositories in `../`:
`folio-pro-ui` (the Angular app that calls it), `folio-portfolio-api` (8081) and `folio-market-feed-svc` (8082), which
will check its tokens. `docs/plan.md` lists what is done and what is next: tick it when a task is finished.

## Commands

```bash
mvn spring-boot:run                         # run on 8083 (needs the shared PostgreSQL)
mvn test                                    # tests (in-memory H2, plus the Postgres Testcontainers test: needs Docker, skipped without it; -DexcludedGroups=postgres leaves it out)
mvn verify                                  # tests plus the coverage gate
docker compose up --build -d                # run in Docker
bash scripts/check-docs.sh                  # docs match the code (also run by the pipeline)
```
