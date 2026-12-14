# AGENTS.md

Repository entrypoint for Passbird, an offline terminal password manager.

## Why

- Start with [Why](why/README.md). Read the relevant requirements, decisions, components and contracts before changing product behavior, responsibilities or interfaces.
- Use `specs/manifest.yaml` and `specs/project.yaml` to find detailed agent guidance and workflows.

## Read first

- `specs/interaction.yaml` before touching prompts, confirmations, CLI input parsing, blank-line layout or user-interaction defaults.
- `specs/security.yaml` before touching crypto, keystore handling, password tree persistence, backup, import/export, secure input or configuration defaults.
- `specs/delivery.yaml` to choose validation, `specs/issue.yaml` for work on an issue and `specs/review.yaml` for `review <area>`.

## Working agreement

- Preserve the onion architecture enforced by `src/test/kotlin/de/pflugradts/passbird/PassbirdTest.kt` and the offline-first posture. Add no network or browser integration unless the maintainer asks.
- Escalate before changing persistence formats, cryptographic parameters or user-visible security defaults.
- Get maintainer approval for the exact wording before changing any user-visible text.
- Prefer the deterministic helpers in `.agent/scripts` (see `.agent/README.md`) over composing multi-step operations by hand.
- Create issues as `specs/issue.yaml` describes; before retrying `gh issue create`, verify that the issue was not already created.
- Never run `./gradlew dependencyCheckAnalyze` locally; OWASP runs in the scheduled Dependency Audit workflow unless the maintainer asks.

## Tasks

- `review <area>` with `security`, `architecture`, `integrity`, `behavior` or `delivery`: follow `specs/review.yaml`, report findings as `P0` to `P3` with a proposed fix each, and create or update one issue per unique finding with `.agent/scripts/agent-review-finding.sh`.
