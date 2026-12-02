"""Write lines of code and test counts as metrics for the Statistics workflow."""

import json
import sys
import xml.etree.ElementTree as ET
from pathlib import Path
from typing import cast

ARGUMENT_COUNT = 4


def lines_of_code(scc_report: list[dict[str, int]]) -> int:
    return sum(language["Code"] for language in scc_report)


def test_count(results_dir: Path) -> int:
    reports = sorted(results_dir.glob("TEST-*.xml"))
    if not reports:
        raise ValueError(f"No test results in {results_dir}")
    return sum(int(ET.parse(report).getroot().get("tests", "0")) for report in reports)


def write_metrics(scc_path: Path, results_dir: Path, output_dir: Path) -> None:
    metrics = {
        "loc": ("LOC", "loc", lines_of_code(cast("list[dict[str, int]]", json.loads(scc_path.read_text(encoding="utf-8"))))),
        "tests": ("tests", "tests", test_count(results_dir)),
    }
    output_dir.mkdir(parents=True, exist_ok=True)
    for metric_id, (label, kind, value) in metrics.items():
        metric = {"id": metric_id, "label": label, "value": value, "kind": kind, "badge": True}
        _ = (output_dir / f"{metric_id}.json").write_text(json.dumps(metric, indent=2) + "\n", encoding="utf-8")


def main(argv: list[str]) -> int:
    if len(argv) != ARGUMENT_COUNT:
        print("Usage: write-count-metrics.py <scc.json> <test-results-dir> <output-dir>", file=sys.stderr)
        return 2
    write_metrics(Path(argv[1]), Path(argv[2]), Path(argv[3]))
    return 0


if __name__ == "__main__":
    try:
        sys.exit(main(sys.argv))
    except Exception as error:  # A crash is a technical failure, never a FAIL verdict.
        print(f"ERROR: {type(error).__name__}: {error}", file=sys.stderr)
        sys.exit(2)
