"""Archive numeric LauncherBenchmark results without storing device logs."""

import argparse
import json
import re
from datetime import date
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1] / "benchmarks"
SCENARIOS = {"openSearch", "dismissKeyboard", "typeQuery", "scrubAlphabet"}
OPTIONAL_SCENARIOS = {"singleKey"}


def parse(log):
    starts = list(
        re.finditer(r"additionalTestOutputFile_LauncherBenchmark_(\w+?)_iter000_", log)
    )
    if (
        not starts
        or not re.search(rf"(?m)^OK \({len(starts)} tests?\)\s*$", log)
        or "FAILURES!!!" in log
    ):
        raise ValueError("Expected one successful instrumentation run")
    results = {}
    for i, start in enumerate(starts):
        name = start[1]
        block = log[
            start.start() : starts[i + 1].start() if i + 1 < len(starts) else None
        ]
        iterations = re.findall(
            rf"additionalTestOutputFile_LauncherBenchmark_{name}_iter(\d+)_", block
        )
        if (
            name not in SCENARIOS | OPTIONAL_SCENARIOS
            or name in results
            or list(map(int, iterations)) != list(range(5))
        ):
            raise ValueError(f"Unexpected or incomplete scenario: {name}")
        metrics = {"iterations": len(iterations)}
        for key, label in [("duration_cpu", "cpu_ms"), ("overrun", "overrun_ms")]:
            for p in (50, 90, 95, 99):
                values = re.findall(
                    rf"INSTRUMENTATION_STATUS: frame_{key}_millis_p{p}=(-?\d+(?:\.\d+)?)\s",
                    block,
                )
                if len(values) != 1:
                    raise ValueError(
                        f"Missing or duplicate metric for {name}: {label} p{p}"
                    )
                metrics[f"{label}_p{p}"] = round(float(values[0]), 3)
        results[name] = metrics
    return results


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("log", type=Path)
    parser.add_argument("revision", help="Commit matching the installed build")
    parser.add_argument(
        "--device", required=True, help="Model and Android version only"
    )
    parser.add_argument("--date", type=date.fromisoformat, default=date.today())
    parser.add_argument("--experiment", help="Short name for an uncommitted experiment")
    args = parser.parse_args()
    if not re.fullmatch("[0-9a-f]{7,40}", args.revision) or (
        args.experiment and not re.fullmatch("[a-z0-9-]+", args.experiment)
    ):
        parser.error("Use a Git SHA and an optional lowercase experiment slug")
    results = parse(args.log.read_text())
    if not args.experiment and not SCENARIOS.issubset(results):
        parser.error(
            "A comparison requires the full suite. Use --experiment for partial runs."
        )
    record = dict(
        date=str(args.date), device=args.device, revision=args.revision, results=results
    )
    suffix = ""
    if args.experiment:
        record["experiment"] = args.experiment
        suffix = "-" + args.experiment
    path = ROOT / "history" / f"{args.date}-{args.revision}{suffix}.json"
    with path.open("x") as output:
        json.dump(record, output, indent=2, allow_nan=False)
        output.write("\n")
    print(path)
