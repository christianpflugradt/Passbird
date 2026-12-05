# Repository governance

The independently published governor in `mise.toml` governs Passbird.
Candidate binaries never govern their own validation. The shared Rule Sets
and the Gemini adapters use immutable revisions pinned in `config.toml`.
The imported repository-conventions set limits AGENTS.md to 1500
approximate tokens at pre-commit and check. Local Rules contain Passbird requirements only.

## Preparation and hooks

Run `mise trust` and `mise install` to prepare the exact Java, Node, Python,
actionlint, Gitleaks, ShellCheck and shfmt versions from `mise.toml` and its
includes. Git and Bash remain host prerequisites. Linux desktop tests and smoke
tests also need Xvfb, xauth and xclip. Local macOS checks require a desktop session.

Run `mise run setup` explicitly before validation. It installs the locked
release-tool dependencies and resolves Gradle verification dependencies. It then
resolves the native task graph online with `--dry-run` to cache signature metadata
before offline checks; this executes no build or test tasks. The `gradle` mode
prepares only Gradle inputs. Gradle
Wrapper and signed/checksummed dependency verification remain in use. Refresh
preparation after dependency or toolchain changes. CI performs this preparation
before checks. Tests and governed compilation/build commands run offline.

Use `mise exec -- please sync --yes` for hook setup. For manual checks without shell
activation, use `mise exec -- please run --at pre-commit` or
`mise exec -- please run --at pre-push`. Run Git as `mise exec -- git commit` and
`mise exec -- git push` so hooks inherit the same configured tools. Plain commands
require mise shell activation or equivalent PATH setup; `mise install` alone does
not activate tools. The separately installed published governor must remain on
PATH, and credentials are supplied externally.

CI uses the published Please Behave
Action with install false and sync true; mise owns installation.

Run `please sync --yes`. It installs Please Behave wrappers at Git's effective hook path.
Custom hooks remain untouched and require explicit integration. Synchronization resolves external packages; normal execution uses their
immutable cache. Reports under `.please/reports/` remain ignored. The generated
OWASP database under `.dependency-check/` is also ignored, so restoring it before
CI checks does not add a large database to the source snapshot. Tracked and
nonignored source files remain covered.

Git hooks are the final local gates. Pre-commit checks Python and shell formatting,
agent-spec wiring and the imported repository conventions, including Why.
Pre-push runs the complete local gate, including Kotlin formatting, Detekt and compilation.
The shared shell ruleset runs POSIX shfmt at pre-commit, pre-push and check.
Stack, ShellCheck and inline suppression checks run at pre-push and check.
Do not manually repeat those gates before Git operations. Targeted diagnosis and
`mise run format` (the rewriting counterpart of the formatting rules) remain available. Fix failures and retry Git; inspect
saved results with `please status --details`. Normal checks collect complete
results without cancelling running work. Stop after successful push; remote
workflow monitoring belongs to the maintainer.

## Local Rules

| Rule | Execution points |
| --- | --- |
| agent-specs | pre-commit, pre-push, check |
| format-kotlin, static-analysis, compile, tests, coverage, dependency-license | pre-push, check |
| jar-build, jar-smoke | pre-push, check, release |
| jar-manifest | release |
| python-tests | pre-push, check |
| mutation | check |

`allTests` is the single complete native test suite, including unit, property,
integration, architecture and desktop clipboard tests. Focused Gradle task
entrypoints remain available. Coverage depends on successful tests, requires a
nonempty `allTests.exec`, and enforces 90% instructions and 85% branches. It also
retains HTML/XML diagnostics. Only full-suite coverage is consumed, so stale
execution data from focused tests cannot satisfy the gate. Dependency-license
checks disable Gradle configuration caching because that plugin retains Project
state. Preparation explicitly caches runtime POMs used for license discovery.
The license command bypasses the build cache and reruns its report tasks so an
incomplete report cannot be restored from another machine. Gradle commands share a resource lock for common build outputs. Smoke
depends on the JAR build; packaging depends on the versioned JAR build.

PIT runs as the mutation Rule in the same Check invocation, with the same high-risk classes, target tests,
timeout settings, reports and line-coverage export. Local hooks do not add mutation
testing. Native `preCommitCheck` and `prePushCheck` convenience
tasks remain; `mise run verify` runs the deterministic pre-push checks and stops at the first failure.

The shared Why rules run at pre-commit, pre-push and in CI at the check
execution point. They validate artifact structure and references, documentation
links, test citations and exclusive ownership of the Kotlin product source.
`mise.toml` imports the ruleset's tool requirements at the same revision.

## Shared checks and commit messages

External security and repository conventions run at check and pre-push. Check
reads the worktree; pre-push reads HEAD. Readiness requires successful trusted push CI for the exact SHA, repository, workflow, main branch and complete Check invocation, including mutation. It reuses source-security results from CI.

Apache-2.0 remains the license. LICENSE matches the external reference byte-for-byte;
the original terms are retained with normalized whitespace and the standard
application appendix added. No attribution was removed.

`.gitleaksignore` records exact current-snapshot false-positive fingerprints
for three AES strength enum assignments in exchange code and tests, synthetic
key bytes in the keystore cleanup test, and a fixed TOTP test vector.
No files or directories are excluded, and no real credential values are recorded.
Update a fingerprint only after reviewing the new match. Historical Git contents
are outside the shared scanner's current-snapshot contract.

Commit-msg uses only the external Conventional Commits Check and advisory
header-only wording Review. Scopes come from `commit-scopes.txt`; the independent
provider import supplies the adapter. No local header, commit-range or PR-title
checks are added. Use `!` or a BREAKING CHANGE footer for breaking commits.
Export GEMINI_API_KEY in the shell invoking Git. Review FAIL/ERROR stays visible
without blocking commits. Offline tests use synthetic data and mocked APIs;
only the normal advisory commit hook may call its provider. The shipping helper
removes that credential before pre-push tests. Repository scope integration tests
invoke only the cached imported Check with synthetic hook arguments and an
isolated environment; they never execute the installed live commit hook.

## CI, badges and security automation

CI and Candidate use the published Action with install false, sync true
and summaries. The CLI pin remains solely in mise.toml. Readiness
verifies exact-source CI through the shared check-ci release action; Plan and Publish
never install or invoke governance or Git hooks. The only custom point is release.
Python and the default build JDK are exactly pinned in mise. Java 17/21/25 in the
compatibility matrix intentionally select their latest supported patch versions;
mise exec selects each runtime explicitly. Xvfb, xauth and xclip remain runner
OS dependencies installed by Actions. Preparation resolves dependencies and warms
the Gradle task graph without executing build or quality tasks.

`ci.yml` is CI with `check` / `Check`, retaining main pushes, Renovate PRs and
manual dispatch. Check runs all deterministic governance checks and mutation tests
through the SHA-pinned Please Behave Action with
reviews and a Job Summary. Xvfb starts before the Action.
Java compatibility is tested only on the versioned release candidate. Native test diagnostics are consolidated into
`test-reports`; lint, Detekt, dependency-license, PIT and smoke diagnostics
remain available after failures, including dependency-verification diagnostics.

`statistics.yml` is independent. Its `collect` job repeats full-suite coverage calculation and
verification, counts production Kotlin lines with scc and tests from the `allTests` results, and
keeps the HTML report as a workflow artifact. Its `publish` job sends these metrics to
badges-and-stuff, which renders the badges and owns GitHub Pages. Only `publish` receives the
`STATISTICS_TOKEN` secret. Coverage thresholds remain unchanged.

Mutation testing is a blocking Rule at check, with no assignments to
pre-commit or pre-push. CI invokes check once. Release Readiness relies on exact-source CI proof without scanning again.

OWASP is not a Rule: its result depends on the day's advisory data, not on the commit. The daily `dependency-audit.yml` is the single audit entry point; the imported Security Rule Set only verifies that it exists and follows the shared structure. It refreshes the OWASP advisory database incrementally each day and analyzes the default branch with one Dependency-Check scan, normalizes it into one findings report and renders it as a step summary. The first successful run of each month (or a manual dispatch with `rebuild`) discards the cached database and rebuilds it before analyzing. The workflow fails from the severity in its `AUDIT_FAIL_ON` variable; unknown severities always fail, and a scan that cannot complete fails as a technical error. Dependency-Check itself never fails the build (`failBuildOnCVSS = 11.0f`) and also writes a JSON report that is normalized. Its explicit scan set retains the two runtime resource roots alongside
Gradle runtimeClasspath. The plugin's explicit setScanSet setter marks that configuration
as intentional; assigning the file collection alone leaves its default scan active.
No vulnerability suppression is changed.

CodeQL retains its security-extended queries, nightly Kotlin toolchain and weekly
schedule. The Dependency Audit workflow keeps manual dispatch, serializes its runs and uses the
existing OWASP secret names. OWASP maintenance and analysis run without configuration caching. Renovate cooldowns, automerge policy and
Gradle metadata-refresh automation remain unchanged.

## Release contract

`release.yml` retains Monday 03:23 Europe/Berlin stable publication and manual
development prereleases. `publishPreview` and `mise run preview` still wait for
successful main CI before dispatching that workflow. Plan determines the version
without preparing, tagging or publishing. Readiness and Candidate depend only on
Plan and run in parallel; Publish requires both to succeed.

Stable releases retain plain tags in the existing 7.x series. Feat is minor;
fix, perf, chore, refactor, build, config and effective revert are patch; breaking changes
are major. Test, ci, docs and style do not release unless breaking.
Generated `build(release)` commits are ignored. Scoped reverts cancel unreleased originals in analysis and notes.
There are no generated version commits. Development versions retain the latest
official stable base, Berlin date and increasing sequence, with `dev-` tags and
unprefixed visible/JAR versions. Monthly cleanup still removes prereleases older
than 30 days and their tags.

Candidate runs the `release` rules once per Java version 17/21/25: `jar-build`, `jar-manifest` and `jar-smoke`. Each leg reports its attestation to the gateway with the context `JDK <version>`. The native suite and other source checks are reused from CI. Metadata,
checksums and smoke receipts bind JAR bytes, payload, source, repository, version
and workflow run/attempt. Verification rejects missing/foreign artifacts, unsafe
or duplicate ZIP entries, symlinks, altered manifests and incomplete smoke sets.
Publish downloads only the current run/attempt's complete candidate. Partial
Release reruns missing that attempt's candidate fail; rerun all jobs.

The workflow readiness proof accepts retained successful jobs from partial reruns
of the same CI run. Its report supplies the producing Check attempt, so Publish
can verify the trusted CI artifact's identity and compare payloads. Only manifest
differences from the CI JAR are allowed. Publish never builds; it invokes the published governor to verify common release evidence. It verifies the complete candidate again and rechecks planned version,
checkout SHA and remote main before publication.

The platform-independent `passbird.jar`, executable-JAR metadata, asset name/label,
stable/latest selection and opt-in development channel remain compatible with
Passbird-Updater. Releases additionally include SHA256SUMS and metadata.json.
No Docker images, registries, signing or notarization are introduced. Existing
disabled release comments/labels remain disabled. Only Plan and Publish receive
contents writes; readiness and cross-run artifact download receive actions:read.
Existing OWASP secrets are retained; no new secret is required.

Release serialization prevents competing workflow publications but cannot lock
main pushes atomically with Git tag, release and asset publication. Service
failures may leave partial publication and must be reported. Agents do not trigger
Release, publish artifacts or monitor remote runs without an explicit request.

## Shared release evidence

The release plan, CI proof, candidate evidence and publication are the pinned release actions of the governance repository;
.github/release-artifacts.json lists the candidate artifacts. The CI proof preserves retained successful jobs from partial reruns and exports
the selected Check attempt for the trusted CI JAR download. Candidate packaging,
JAR payload verification, Java runtime receipts and evidence recording run directly
in Actions; the shared evidence action verifies the complete current-attempt
manifest set before publication. Native build remains governance at release,
with explicit build/smoke dependencies retained at ordinary points.
The shared publish action checks the version, source and current remote
main without relying on imported caches. Stable and development publication retain
their existing triggers, CI payload binding and runtime compatibility gates.

## Published governor updates

`mise.toml` records the exact latest stable published governor. The shared
`renovate-governor` preset in the external ruleset repository tracks GitHub
Releases and auto-merges newer stable versions, including major updates, after
checks pass. Governor updates have no dependency cooldown; ordinary dependency
policies remain unchanged. CI installs the proposed pin before running checks.
Renovate runs determine update timing. Local governor preparation uses the same
pin; candidate binaries never become the governor.

## Governor version source

The exact published governor version is the `github:please-behave/cli` tool entry
in `mise.toml`. `mise install` installs the released executable through the GitHub
backend with checksum and available artifact-attestation verification. Run
`mise exec -- please --version` to inspect it. CI installs it through mise; the published Action reuses it
without a second installation or workflow version extraction. Candidate binaries never become the governor.
