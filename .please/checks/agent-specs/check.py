import os
import re
import sys
from pathlib import Path

root = Path.cwd()
failures: list[str] = []


def read(path: str) -> str:
    return (root / path).read_text()


public_scripts = [
    "agent-context.sh",
    "agent-pick-issue.sh",
    "agent-validate.sh",
    "agent-ship.sh",
    "agent-review-preflight.sh",
    "agent-review-finding.sh",
    "check-agent-specs.sh",
    "agent-release-artifact-check.sh",
]
for name in public_scripts:
    path = root / ".agent/scripts" / name
    if not path.is_file() or not os.access(path, os.X_OK):
        failures.append(f"Missing executable helper: {path.relative_to(root)}")
    if name not in read(".agent/README.md"):
        failures.append(f".agent/README.md does not mention {name}")

failures.extend(
    f"{name} does not wire .agent/scripts"
    for name in ["AGENTS.md", "specs/project.yaml", "specs/delivery.yaml", "specs/issue.yaml", "specs/review.yaml"]
    if ".agent/scripts" not in read(name)
)
failures.extend(
    f"Missing manifest reference: {match[1]}"
    for match in re.finditer(r"file:\s+(specs/[^\s]+)", read("specs/manifest.yaml"))
    if not (root / match[1]).is_file()
)

if "gitHooks" in read("settings.gradle.kts") or "gradle-pre-commit-git-hooks" in read("settings.gradle.kts"):
    failures.append("Gradle must not generate competing hooks")

if failures:
    sys.exit("\n".join(failures))
print("Agent script, scope, specification and governor wiring checks passed.")
