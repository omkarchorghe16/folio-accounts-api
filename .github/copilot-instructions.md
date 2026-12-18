# Copilot instructions — folio-accounts-api

## Product context

Folio Pro is a personal investing app (US and India). This service owns accounts: registration, sign in with email and
password, tokens, and the admin lists. Two rules a newcomer must know: personal data and credentials are never logged or
returned (no password in any response), and a sign in failure never says which part was wrong. Start from `docs/INDEX.md`.

## Rules

For every code change, follow:

- `.github/instructions/project.instructions.md`: rules for this repository only. Edited here.
- Shared standards, copied from https://github.com/omkarchorghe16/dev-standards (do not edit them here; change them
  there and run its `sync.sh`): every other file in `.github/instructions/`.

Reusable workflows are in `.github/skills/*/SKILL.md`. Use the relevant skill; `project.instructions.md` wins where it
is more specific.
