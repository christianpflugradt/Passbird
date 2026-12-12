"""The agent specification check needs no shell, only Python."""

import shutil
import subprocess
import sys
import tempfile
import unittest
from pathlib import Path

ROOT = Path(__file__).resolve().parents[3]
SCRIPT = Path(__file__).resolve().with_name("check.py")


class AgentSpecsTests(unittest.TestCase):
    def copy_repository(self) -> Path:
        repo = Path(self.enterContext(tempfile.TemporaryDirectory()))
        for directory in (".agent", "specs"):
            _ = shutil.copytree(ROOT / directory, repo / directory)
        for name in ("AGENTS.md", "settings.gradle.kts"):
            _ = shutil.copy2(ROOT / name, repo / name)
        return repo

    def run_check(self, cwd: Path) -> subprocess.CompletedProcess[str]:
        with tempfile.TemporaryDirectory() as directory:
            return subprocess.run(
                [sys.executable, str(SCRIPT)],
                check=False,
                cwd=cwd,
                env={"PATH": directory},
                capture_output=True,
                text=True,
            )

    def test_check_runs_without_any_shell_on_path(self) -> None:
        result = self.run_check(ROOT)
        self.assertEqual(result.returncode, 0, result.stderr)
        self.assertIn("governor wiring checks passed", result.stdout)

    def test_documented_executable_helper_can_be_added_and_removed(self) -> None:
        repo = self.copy_repository()
        readme = repo / ".agent/README.md"
        new_helper = repo / ".agent/scripts/new-helper.sh"
        new_helper.touch()
        new_helper.chmod(0o755)
        _ = readme.write_text(f"{readme.read_text()}\n- `.agent/scripts/{new_helper.name}`: Test helper.\n")

        added = self.run_check(repo)
        self.assertEqual(added.returncode, 0, added.stderr)

        old_helper = repo / ".agent/scripts/agent-context.sh"
        old_helper.unlink()
        readme_lines = readme.read_text().splitlines(keepends=True)
        _ = readme.write_text("".join(line for line in readme_lines if old_helper.name not in line))

        removed = self.run_check(repo)
        self.assertEqual(removed.returncode, 0, removed.stderr)

    def test_undocumented_executable_helper_is_reported_by_name(self) -> None:
        repo = self.copy_repository()
        readme = repo / ".agent/README.md"
        helper = repo / ".agent/scripts/new-helper.sh"
        helper.touch()
        helper.chmod(0o755)
        _ = readme.write_text(f"{readme.read_text()}\n- `.agent/scripts/old-{helper.name}`: Other helper.\n")

        result = self.run_check(repo)

        self.assertEqual(result.returncode, 1, result.stderr)
        self.assertEqual(result.stderr.strip(), f".agent/README.md does not mention {helper.name}")

    def test_documented_non_executable_helper_is_reported_by_path(self) -> None:
        repo = self.copy_repository()
        readme = repo / ".agent/README.md"
        helper = repo / ".agent/scripts/new-helper.sh"
        helper.touch()
        helper.chmod(0o644)
        _ = readme.write_text(f"{readme.read_text()}\n- `.agent/scripts/{helper.name}`: Test helper.\n")

        result = self.run_check(repo)

        self.assertEqual(result.returncode, 1, result.stderr)
        self.assertEqual(result.stderr.strip(), f"Missing executable helper: .agent/scripts/{helper.name}")

    def test_sourced_library_needs_neither_execute_permission_nor_a_readme_entry(self) -> None:
        repo = self.copy_repository()
        (repo / ".agent/scripts/agent-common.sh").chmod(0o644)

        result = self.run_check(repo)

        self.assertEqual(result.returncode, 0, result.stderr)


if __name__ == "__main__":
    _ = unittest.main()
