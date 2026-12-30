# Kyro performance history

[Startup and first interaction](reports/startup.md)

[Baseline](baseline.json) · [Saved runs](history/) · [Performance report](reports/performance.md)

## Record a run

Follow the [phone setup and installation steps](../docs/development.md#isolate-frame-costs). Use a clean checkout and install its benchmark APK before recording. The revision identifies the code under test. Record the model and OS without a serial number.

```sh
mkdir -p benchmarks/raw
nix develop -c adb shell am instrument -w -e class io.github.vimlinuz.benchmark.LauncherBenchmark io.github.vimlinuz.benchmark/androidx.test.runner.AndroidJUnitRunner > benchmarks/raw/run.log
nix develop -c python3 tools/record_benchmark.py benchmarks/raw/run.log "$(git rev-parse --short HEAD)" --device "Samsung Galaxy A32 (SM-A325F), Android 13"
```

The recorder saves a dated JSON file in `history/` and refuses to overwrite it. Use `--date YYYY-MM-DD` for earlier runs. Add `--experiment short-name` for a partial suite or local changes, with the base commit as the revision. Compare runs under matching device conditions. Commit the JSON and update the report for meaningful changes. Keep the original baseline fixed.

Each scenario stores CPU frame duration and deadline overrun in milliseconds at p50, p90, p95 and p99. Lower is better. Positive overrun means a missed deadline. Keep raw logs and traces in the ignored `raw/` directory.

## Regression checks

CI compares newly added or changed full reports with the [A32 control](history/2026-12-30-46f6a38.json). A CPU or deadline overrun p95 increase exceeding both 20% and 5 ms fails the check. These are initial noise tolerances. Repeat a flagged run under the same conditions and inspect traces before attributing the change to code. CI checks submitted measurements and does not operate a phone. The checker reports regressions in full experiments without failing CI. It skips partial experiments.

Run locally with `nix develop -c python3 -B tools/check_performance.py benchmarks/history/2026-12-30-46f6a38.json path/to/new.json`.
