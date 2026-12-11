# Agent Internals

`.agent/scripts` contains deterministic helper workflows for agents. Use these scripts when a task matches their purpose instead of manually composing the same shell or GitHub steps.

## Scripts

- `.agent/scripts/agent-context.sh`: print the spec files for a known task route.
- `.agent/scripts/agent-pick-issue.sh`: select the eligible GitHub issue for the `issue` task.
- `.agent/scripts/agent-review-preflight.sh`: gather deterministic review-area context and GitHub triage state.
- `.agent/scripts/agent-review-finding.sh`: create or update a GitHub issue for a review finding. Pass links to the relevant Why artifacts as `--evidence` entries.
- `.agent/scripts/check-agent-specs.sh`: verify agent instruction and script wiring consistency.
- `.agent/scripts/agent-release-artifact-check.sh`: verify the manifest of an existing release JAR without rebuilding.

See `.please/README.md` for the release and badge contracts.
