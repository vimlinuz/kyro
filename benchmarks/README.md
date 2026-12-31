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

## Trace search latency

Run the optimized benchmark build on an unlocked phone with the Apps provider enabled and a soft keyboard. Use the default search mode. For a focused comparison, pass the following class filter to the instrumentation command above.

```sh
class=io.github.vimlinuz.benchmark.LauncherBenchmark
nix develop -c adb shell am instrument -w -e class "$class#openSearch,$class#singleKey,$class#typeQuery" io.github.vimlinuz.benchmark/androidx.test.runner.AndroidJUnitRunner > benchmarks/raw/search.log
```

Use `--experiment` when recording this partial suite. Full runs include `singleKey`. The regression checker compares that scenario when both reports have it, so older controls still work.

Pull each iteration from its `additionalTestOutputFile` path in the log and run the following query with Perfetto Trace Processor.

```sh
nix develop -c adb pull "$TRACE_PATH" benchmarks/raw/search.perfetto-trace
trace_processor query benchmarks/raw/search.perfetto-trace -f tools/search-latency.sql
```

Compare `singleKey` (c) with `typeQuery` (calc). The clock starts when the field receives a user edit, excluding the keyboard's own processing. Each row follows one edit through background ranking across enabled local indexes, publication, drawing the result viewport and the corresponding SurfaceFlinger display frame. Times are elapsed milliseconds. Ranking excludes dispatch and may include cancelled work. Composition counts cover successful Search compositions for that edit. Icon counts are cache lookups during composition, including retries after loading.

An edit can be superseded before ranking, publication or drawing. A missing presentation time can also mean a dropped frame or missing FrameTimeline data. Inspect the last edit and count intermediate draws separately. On that row, `from_first_edit_ms` includes the time between injected keys, while `to_present_ms` starts at the final edit. The first draw does not guarantee that asynchronous contacts, shortcuts or icons have finished loading. The markers cover regular search only and contain no query text. Check capture errors before comparing runs. Keep traces local.

## Repeat the contact search comparison

Use the signed release build on the same unlocked A32 with the same contacts and keyboard. Grant contact access first. Open search and enter only `@`. Record once after installation and again after closing and reopening search in the same process. Give each trace a unique filename.

```sh
mkdir -p benchmarks/raw
run=$(git rev-parse --short HEAD)-$(date +%s)
remote=/data/misc/perfetto-traces/$run.pftrace
adb shell perfetto --txt -c - -o "$remote" < tools/contact-search.pbtxt &
capture=$!
sleep 2
adb shell 'input text sa; sleep 1; input text n; sleep 1; input text t; sleep 1;
  input keyevent 67; sleep 1; input keyevent 67; sleep 1; input text zzz; sleep 1;
  input keyevent 67 67 67 67 67; sleep 1; input text ram'
wait "$capture" && adb pull "$remote" "benchmarks/raw/$run.pftrace"
trace_processor query "benchmarks/raw/$run.pftrace" -f tools/contact-search.sql
```

Set `delay_ms` in a local copy of the SQL if the lookup delay changes. The query groups Android Contacts calls within 30 ms of the first call. It estimates the gap from the end of the last Kyro frame starting before the inferred debounce window to the end of the first Kyro frame starting after the calls finish. The original 120 ms run used the earliest frame end after retrieval. Unrelated frames can skew these estimates.

Compare the same seven edits in the [contact CSV](history/2026-12-31-contact-search.csv). Check missing frames, unexpected lookups and trace errors before computing the mean gap and median frame duration. Save a new dated CSV, record the release revision and update the [report](reports/performance.md). Keep traces and contact details out of Git.

## Repeat the file search comparison

Use the signed release on the unlocked A32 with the same 1,048-entry folder selected. Start with a newly opened, empty search field and the keyboard visible. Run the same sequence on each revision you want to compare. The script edits a query, clears it, retypes the slash, returns home and opens a second search.

```sh
mkdir -p benchmarks/raw
run=files-$(git rev-parse --short HEAD)-$(date +%s)
remote=/data/misc/perfetto-traces/$run.pftrace
adb shell perfetto -o "$remote" -t 18s -b 64mb -a io.github.vimlinuz.kyro sched binder_driver view gfx input am &
capture=$!
sleep 2
adb shell 'input keyevent 76; sleep .5; input text lo; sleep 2.5
  input text v; sleep .6; input text e; sleep .6
  input keyevent 67 67 67 67 67; sleep .6
  input keyevent 76; sleep .5; input text love; sleep 1
  input keyevent HOME; sleep 1; input swipe 920 1300 120 1300 240; sleep 1
  input keyevent 76; sleep 3; input text love'
wait "$capture" && adb pull "$remote" "benchmarks/raw/$run.pftrace"
trace_processor query "benchmarks/raw/$run.pftrace" -f tools/file-search.sql
```

The historical baseline used a different sequence. To reproduce it, start at `/lo` with results loaded, use a 12-second capture and replace the input block with this command.

```sh
adb shell 'input text v; sleep 1.5; input text e; sleep 1.5
  input keyevent 67; sleep 1.5; input keyevent 67; sleep 1.5
  input text v; input text e'
```

Check trace errors and confirm that both searches opened when replaying the two-session test. The [file search CSV](history/2026-12-31-file-search.csv) uses milliseconds from trace start for start and end times. In these traces each directory listing took over two seconds and its two follow-up calls each took under 8 ms. Inspect call grouping again on other devices or folders. Record the read count per session and mean listing duration separately in the [report](reports/performance.md). Keep traces, filenames and folder paths out of Git.
