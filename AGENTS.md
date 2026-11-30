# AGENTS.md

Repository entrypoint for Passbird, an offline terminal password manager.

## Why

- Start with [Why](why/README.md). Read the relevant requirements, decisions, components and contracts before changing product behavior, responsibilities or interfaces.
- Treat Why as the agreed product specification. Use `specs/manifest.yaml` and `specs/project.yaml` to find detailed agent guidance and workflows. If Why and another source disagree, resolve the discrepancy with the maintainer before changing the intended behavior.
- Update affected artifacts and test citations in the same change. Use `mise exec -- please run --at pre-commit --checks-only` for early conformance feedback and `mise run verify` for the deterministic pre-push gate.

## GitHub issues

- Start every product change and every fix for a discrepancy between Why and the implementation from an open Passbird GitHub issue. Use the issue to agree on intended behavior and acceptance criteria before implementation.
- Link the relevant Why artifacts in the issue using IDs and repository links. When an obligation is missing, link the affected component or contract and describe the gap. Include the Why links in the issue body for review findings.
- Add or refine requirements and record significant decisions as the product changes. Update their contracts, component references and test citations as applicable, even when the issue does not list Why updates separately.

## Read first

- `specs/interaction.yaml` before touching prompts, confirmations, CLI input parsing, blank-line layout or user-interaction defaults.
- `specs/security.yaml` before touching crypto, keystore handling, password tree persistence, backup, import/export, secure input or configuration defaults.
- `specs/delivery.yaml` to choose validation, `specs/issue.yaml` for the `issue` task and `specs/review.yaml` for `review <area>`.
- When behavior, architecture, security posture, persistence, configuration or verification rules change, update the matching `specs/` files and Why artifacts in the same change.

## Working agreement

- Preserve the onion architecture enforced by `src/test/kotlin/de/pflugradts/passbird/PassbirdTest.kt` and the offline-first posture. Add no network or browser integration unless the maintainer asks.
- Escalate before changing persistence formats, cryptographic parameters or user-visible security defaults.
- Get maintainer approval for the exact wording before changing any user-visible text.
- Prefer the deterministic helpers in `.agent/scripts` (see `.agent/README.md`) over composing multi-step operations by hand.
- When creating a GitHub issue, apply the most specific existing type label, add `migration` for compatibility-preserving work and verify before retrying `gh issue create`.
- Formatting checks do not rewrite files. When one fails, run `mise run format` and retry.
- Never run `./gradlew dependencyCheckAnalyze` locally; OWASP runs in the scheduled Dependency Audit workflow unless the maintainer asks.

## Tasks

- `issue`: resolve one open GitHub issue end to end as `specs/issue.yaml` describes. Never select issue `#22` (Dependency Dashboard). Add a `Closes #<issue-number>` footer to the resolving commit.
- `review <area>` with `security`, `architecture`, `integrity`, `behavior` or `delivery`: follow `specs/review.yaml`, report findings as `P0` to `P3` with a proposed fix each, and create or update one issue per unique finding with `.agent/scripts/agent-review-finding.sh`.
