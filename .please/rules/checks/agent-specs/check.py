import os
import re
import sys
from pathlib import Path

root = Path.cwd()
failures: list[str] = []


def read(path: str) -> str:
    return (root / path).read_text()


agent_readme = read(".agent/README.md")
for path in sorted((root / ".agent/scripts").glob("*")):
    if not path.is_file() or path.name == "agent-common.sh":
        continue
    if not os.access(path, os.X_OK):
        failures.append(f"Missing executable helper: {path.relative_to(root)}")
    if not re.search(rf"(?<![\w.-]){re.escape(path.name)}(?![\w.-])", agent_readme):
        failures.append(f".agent/README.md does not mention {path.name}")

failures.extend(
    f"{name} does not wire .agent/scripts"
    for name in ["AGENTS.md", "specs/project.yaml", "specs/delivery.yaml", "specs/review.yaml"]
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
