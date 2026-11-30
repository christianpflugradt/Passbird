# Why

Passbird is a local, terminal-based password manager. This directory specifies
its intended behavior, the reasoning behind deliberate choices, and the
responsibilities and interface obligations that guide changes.

The [Why specification](https://github.com/why-first/why/tree/main/spec)
defines the artifact formats. [repository.yaml](repository.yaml) declares the
checkout identity and the locations of source, tests, and documentation.
Requirements and decisions have permanent IDs. Tests cite the requirements
their assertions exercise using `@verifies`.

## Find the relevant artifacts

- [Requirements](requirements) state the behavior and its rationale. [Decisions](decisions)
  explain choices that shape it.
- [Startup and configuration](components/COMP-0001.yaml) and [command dispatch](components/COMP-0002.yaml)
  cover entering and running a session.
- [Vault state](components/COMP-0003.yaml) and [local storage](components/COMP-0007.yaml)
  cover in-session consistency and native files.
- [Password lifecycle](components/COMP-0004.yaml), [organization and navigation](components/COMP-0005.yaml)
  and [credential details and guided use](components/COMP-0006.yaml) cover credential workflows.
- [Terminal integration](components/COMP-0008.yaml) owns local I/O and key events.
  [Encrypted exchange](components/COMP-0009.yaml) owns portable archive workflows.
- The contracts define the [terminal interface](contracts/terminal/api.yaml),
  [YAML settings](contracts/configuration/api.yaml), [exchange archive](contracts/exchange/api.yaml)
  and [release distribution](contracts/release/api.yaml).

## Maintain Why

Use an open [Passbird GitHub issue](https://github.com/christianpflugradt/Passbird/issues)
for every product change, including fixes when the implementation differs
from Why. Link the affected requirements, decisions, components and contracts
in the issue. If an obligation is missing, link its component or contract
and describe the gap. Agree on the intended behavior with the maintainer
through the issue before implementing it.

State independently testable product obligations in separate requirements.
Add or refine the relevant requirements and record significant decisions with
their rationale as the product evolves. Update affected Why artifacts, tests,
test citations and user documentation together. Use
`mise exec -- please run --at pre-commit --checks-only` for local conformance.
