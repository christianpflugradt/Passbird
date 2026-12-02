import importlib.util
import json
import tempfile
import unittest
from pathlib import Path
from typing import Protocol, cast


def load_module(name: str, path: Path) -> object:
    spec = importlib.util.spec_from_file_location(name, path)
    if spec is None or spec.loader is None:
        raise ImportError(path)
    module = importlib.util.module_from_spec(spec)
    spec.loader.exec_module(module)
    return module


class CoverageMetrics(Protocol):
    def write_metrics(self, report_path: Path, output_dir: Path) -> None: ...


ROOT = Path(__file__).resolve().parents[2]
metrics = cast("CoverageMetrics", load_module("metrics", ROOT / ".github/scripts/write-coverage-metrics.py"))

REPORT = """<report name="passbird">
  <package name="a"><counter type="BRANCH" missed="1" covered="1"/></package>
  <counter type="INSTRUCTION" missed="25" covered="75"/>
  <counter type="BRANCH" missed="3" covered="9"/>
</report>
"""


class WriteCoverageMetricsTest(unittest.TestCase):
    def run_with(self, report: str) -> dict[str, dict[str, object]]:
        with tempfile.TemporaryDirectory() as directory:
            root = Path(directory)
            _ = (root / "report.xml").write_text(report, encoding="utf-8")
            metrics.write_metrics(root / "report.xml", root / "out")
            return {path.stem: json.loads(path.read_text()) for path in (root / "out").glob("*.json")}

    def test_writes_the_report_totals_as_badge_metrics(self) -> None:
        result = self.run_with(REPORT)
        self.assertEqual(
            result["branch-coverage"],
            {"id": "branch-coverage", "label": "branch coverage", "value": 75.0, "kind": "percent", "badge": True},
        )
        self.assertEqual(result["instruction-coverage"]["value"], 75.0)

    def test_reports_zero_for_an_empty_counter(self) -> None:
        report = REPORT.replace('missed="3" covered="9"', 'missed="0" covered="0"')
        self.assertEqual(self.run_with(report)["branch-coverage"]["value"], 0.0)

    def test_rejects_a_report_without_the_counter(self) -> None:
        with self.assertRaises(ValueError):
            _ = self.run_with("<report/>")


if __name__ == "__main__":
    _ = unittest.main()
