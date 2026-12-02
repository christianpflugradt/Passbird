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


class CountMetrics(Protocol):
    def write_metrics(self, scc_path: Path, results_dir: Path, output_dir: Path) -> None: ...

    def test_count(self, results_dir: Path) -> int: ...


ROOT = Path(__file__).resolve().parents[2]
count_metrics = cast("CountMetrics", load_module("count_metrics", ROOT / ".github/scripts/write-count-metrics.py"))

SCC = [{"Name": "Kotlin", "Code": 1200}, {"Name": "Java", "Code": 34}]


def suite(tests: int) -> str:
    return f'<testsuite name="s" tests="{tests}" skipped="0" failures="0"/>'


class WriteCountMetricsTest(unittest.TestCase):
    def test_writes_lines_of_code_and_test_counts_as_badge_metrics(self) -> None:
        with tempfile.TemporaryDirectory() as directory:
            root = Path(directory)
            _ = (root / "scc.json").write_text(json.dumps(SCC), encoding="utf-8")
            (root / "results").mkdir()
            _ = (root / "results" / "TEST-a.xml").write_text(suite(5), encoding="utf-8")
            _ = (root / "results" / "TEST-b.xml").write_text(suite(7), encoding="utf-8")
            count_metrics.write_metrics(root / "scc.json", root / "results", root / "out")
            loc = cast("object", json.loads((root / "out" / "loc.json").read_text()))
            tests = cast("object", json.loads((root / "out" / "tests.json").read_text()))
        self.assertEqual(loc, {"id": "loc", "label": "LOC", "value": 1234, "kind": "loc", "badge": True})
        self.assertEqual(tests, {"id": "tests", "label": "tests", "value": 12, "kind": "tests", "badge": True})

    def test_rejects_missing_test_results(self) -> None:
        with tempfile.TemporaryDirectory() as directory, self.assertRaises(ValueError):
            _ = count_metrics.test_count(Path(directory))


if __name__ == "__main__":
    _ = unittest.main()
