"""Compare two complete Macrobenchmark runs on the same device."""

import json
import sys
from pathlib import Path

from record_benchmark import OPTIONAL_SCENARIOS, SCENARIOS


def compare(reference, candidate):
    if reference["device"] != candidate["device"]:
        raise ValueError("Benchmark devices or Android versions differ")
    for run in (reference, candidate):
        if not SCENARIOS <= set(
            run["results"]
        ) <= SCENARIOS | OPTIONAL_SCENARIOS or any(
            row["iterations"] != 5 for row in run["results"].values()
        ):
            raise ValueError("Expected four complete five-iteration scenarios")
    for scenario in sorted(reference["results"].keys() & candidate["results"].keys()):
        for metric in ("cpu_ms_p95", "overrun_ms_p95"):
            before = reference["results"][scenario][metric]
            after = candidate["results"][scenario][metric]
            if after - before > max(5, abs(before) * 0.20):
                yield f"{scenario} {metric} increased from {before} to {after}"


if __name__ == "__main__":
    baseline, *paths = sys.argv[1:]
    reference = json.loads(Path(baseline).read_text())
    failed = False
    for path in paths:
        candidate = json.loads(Path(path).read_text())
        if "experiment" in candidate and not SCENARIOS.issubset(candidate["results"]):
            continue
        for finding in compare(reference, candidate):
            print(f"{path} {finding}")
            if "experiment" not in candidate:
                failed = True
    sys.exit(int(failed))
