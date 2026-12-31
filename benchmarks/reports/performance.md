# Kyro performance report

## 2026-12-31 · Galaxy A32 · Android 13 · File search

**Kyro read the folder once per search session with caching enabled.** Editing the query and retyping `/` in the same session triggered no further directory reads. Closing search and entering `/` again started a fresh read.

| Release source | Test sequence | Directory reads | Mean read duration |
| --- | --- | ---: | ---: |
| bfbf190 · original | Edit a query in one open session | 5 | 2.264 s |
| 3b9b1b5 · session cache | Type, clear, retype and reopen search | 2 across 2 sessions | 2.749 s |

Both releases searched the same folder with 1,048 entries. The original waited 180 ms after edits before querying. Four of its five reads began while the previous read was still running. The cached release began loading on `/`. Its two reads took 2,849.5 ms and 2,647.8 ms.

[Storage calls](../history/2026-12-31-file-search.csv) measure time spent waiting on Android's external storage provider. The traces used different edit sequences and did not measure edit-to-display latency. The evidence supports fewer repeated reads. It does not establish a faster initial read or a percentage speedup for typing.

Perfetto dropped one negative timestamp in the original trace and 34 in the cached trace. Both had invalid scheduler states. The comparison uses completed Binder transactions. [Replay the file search test](../README.md#repeat-the-file-search-comparison).

## 2026-12-31 · Galaxy A32 · Android 13 · Contact search

The estimated mean wait for `@` results fell from **177.3 ms to 109.7 ms** in the final warm run, about 38% shorter. The first lookup after installing the final release took an estimated 251.6 ms. All seven sampled result frames in the final warm run still missed their app deadlines.

| Release source | Run | Delay | Mean estimated gap | Longest gap | Median result frame |
| --- | --- | ---: | ---: | ---: | ---: |
| 71a7a93 · original | Baseline | 120 ms | 177.3 ms | 198.1 ms | 37.9 ms |
| cbbcf97 · single pass | First | 50 ms | 123.3 ms | 167.8 ms | 42.3 ms |
| cbbcf97 · single pass | Warm | 50 ms | 114.9 ms | 153.5 ms | 39.6 ms |
| b45bf41 · reused rows | First | 50 ms | 124.7 ms | 251.6 ms | 29.6 ms |
| b45bf41 · reused rows | Warm | 50 ms | 109.7 ms | 146.1 ms | 30.8 ms |

[Per-edit measurements](../history/2026-12-31-contact-search.csv) cover seven comparable lookups per run. The intermediate warm run also triggered a lookup during rapid deletion. The CSV retains it as `during_clear` and the table excludes it. First means the first measured sequence after installation. Warm means the next sequence in the same process. The original build was already running.

These are diagnostic Perfetto estimates from the release app. Each gap spans the estimated edit and result frames. Frame duration includes presentation time. The final warm trace dropped two negative timestamps. The sample is small and the delay changed alongside rendering, so it cannot isolate the contribution of each change.

## 2026-12-30 · Galaxy A32 · Android 13

Five iterations per gesture on the optimized benchmark build. Revisions identify the matching source snapshots. The original APKs were built before those commits were recorded.

| Gesture            | [Baseline CPU p95](../baseline.json) | [ec35162 CPU p95](../history/2026-12-30-ec35162.json) | Median layout passes |
| ------------------ | -----------------------------------: | ----------------------------------------------------: | -------------------: |
| Alphabet scrubbing |                              31.3 ms |                                               24.7 ms |                8 → 1 |
| Open search        |                              30.9 ms |                                               33.9 ms |             103 → 88 |
| Type calc          |                             107.2 ms |                                              107.7 ms |              12 → 10 |
| Dismiss keyboard   |                              36.2 ms |                                               39.0 ms |               21 → 2 |

Alphabet scrubbing improved. Search and keyboard frame times still need work. Median total layout time during keyboard dismissal fell from 131.16 ms to 12.90 ms, while render handoff waits rose from 69.84 ms to 213.58 ms. Perfetto reported some dropped timestamps and invalid scheduler states. Treat these trace timings as diagnostic estimates.

The [rejected input field experiment](../history/2026-12-30-ec35162-basic-text-field.json) took 146.4 ms at p95 for typing. It was reverted.

A separate desktop JVM test with 500 synthetic apps and 11 queries measured 3,823 bytes allocated per query before frequency indexing and 2,215 after. These figures come from eight warm batches of 2,000 searches each. They do not measure Android frame time.

## Search rendering and keyboard handoff · Galaxy A32 · Android 13

Five iterations per scenario with existing ART compilation. The [fresh typing control](../history/2026-12-30-be178d2-ref2.json) ran at 131.9 ms CPU p95 on the unchanged launcher, compared with 107.7 ms in the earlier full suite. The [initial background ranking experiment](../history/2026-12-30-be178d2-async1.json) reduced median layout passes from 13 to 9 but still took 127.2 ms at p95. Both partial runs use the starting revision.

The final build also aligns result publication with the frame clock, primes suggestion icons and relies on focus for keyboard entry and exit. The changes were measured together. The typing test sends `calc` as a burst and waits for the input field, so it measures frame timing during the interaction, not keystroke-to-result latency.

During keyboard dismissal, median cumulative UI thread handoff time fell from 213.58 to 189.50 ms and RenderThread buffer acquisition from 175.96 to 159.58 ms. GPU completion fence waits increased from 153.61 to 205.95 ms. These phases overlap, and the number of frames varies across captures. This run does not establish lower GPU load. Perfetto reported invalid scheduler states and dropped timestamps. Treat the trace timings as estimates.

Compared with the previous full suite, typing CPU p95 improved by 24%, while median CPU frame duration rose from 18.9 to 23.8 ms. The p95 deadline overrun fell from 112.0 to 93.1 ms. Typing still misses deadlines. Median total layout time per burst was 139.32 ms versus 212.68 ms in the fresh control.

The APK was built from the working tree matching `b3f3e15` before the commits were recorded.

| Gesture            | [Previous CPU p95](../history/2026-12-30-ec35162.json) | [Current CPU p95](../history/2026-12-30-b3f3e15.json) | Current deadline overrun p95 |
| ------------------ | -----------------------------------------------------: | ----------------------------------------------------: | ---------------------------: |
| Type calc          |                                               107.7 ms |                                               81.5 ms |                      93.1 ms |
| Open search        |                                                33.9 ms |                                               32.6 ms |                      37.2 ms |
| Dismiss keyboard   |                                                39.0 ms |                                               31.2 ms |                      32.4 ms |
| Alphabet scrubbing |                                                24.7 ms |                                               30.1 ms |                      28.8 ms |

The [standalone alphabet repeat](../history/2026-12-30-b3f3e15-rail-repeat.json) measured 24.4 ms CPU p95 across five iterations. The higher 30.1 ms full-suite result did not reproduce in isolation.

## Plain search labels · Galaxy A32 · Android 13

Five `typeQuery` iterations per optimized build, highlighted first, with the same keyboard and `calc` input. The control used the saved APK matching the previous full suite.

| Metric                                       | [Highlighted](../history/2026-12-30-b3f3e15-styled-labels.json) | [Plain](../history/2026-12-30-d10d9d7-plain-labels.json) |
| -------------------------------------------- | --------------------------------------------------------------: | -------------------------------------------------------: |
| CPU frame duration p50                       |                                                         24.7 ms |                                                  24.6 ms |
| CPU frame duration p95                       |                                                        101.5 ms |                                                 106.5 ms |
| Frame overrun p95                            |                                                        125.2 ms |                                                 116.8 ms |
| Median cumulative text measurement per burst |                                                        23.73 ms |                                                 11.44 ms |
| Median cumulative layout per burst           |                                                       115.37 ms |                                                110.28 ms |

Plain labels cut measured text work by about 52%. The traces recorded 11 annotated text measurements per highlighted burst and 7–10 simple text measurements per plain burst. These totals span several frames and cannot be subtracted from frame percentiles. Both sets of traces contained invalid scheduler states and dropped timestamps.

Overall typing performance was inconclusive. Median CPU frame time barely changed and p95 moved in opposite directions for CPU duration and deadline overrun. The earlier 81.5 ms CPU p95 on the same highlighted APK illustrates run-to-run variation. Keep plain labels for simplicity.

## Visible pages and search input · Galaxy A32 · Android 13

The [main control](../history/2026-12-30-46f6a38.json) and [32 ms drawer experiment](../history/2026-12-30-f7fa866-scrub32.json) each ran five iterations per scenario on the same phone. Both used optimized builds and existing ART compilation. An interrupted instrumentation run produced no measurements and was excluded.

| Interaction      | Control CPU p95 | Experiment CPU p95 | Control overrun p95 | Experiment overrun p95 |
| ---------------- | --------------: | -----------------: | ------------------: | ---------------------: |
| Open search      |         25.5 ms |            24.8 ms |             26.2 ms |                26.1 ms |
| Type calc        |         77.6 ms |            68.0 ms |             92.8 ms |                78.3 ms |
| Dismiss keyboard |         44.1 ms |            41.7 ms |             51.1 ms |                42.2 ms |
| Scrub alphabet   |         22.4 ms |            30.6 ms |             17.7 ms |                24.5 ms |

Typing and dismissal still exceed frame deadlines. The typing scenario measures frame duration during an input burst. It does not measure the delay between a keystroke and the first correct result. The differences combine input, lifecycle, icon and compilation changes. They do not isolate any single cause.

During dismissal, median cumulative wait times across five Perfetto traces per build decreased for GPU completion fences (126.24 to 87.31 ms), buffer acquisition (225.33 to 206.02 ms) and UI handoff (242.28 to 210.35 ms). These overlapping phases vary with frame counts. Perfetto reported dropped timestamps and invalid scheduler states. Treat the numbers as diagnostic estimates.

Settings produced the same cropped screenshot digest on reopening. A short smoke test opened Calculator, exercised search and widgets twice and observed zero Home frames over 15 idle seconds. The device was charging. No power saving or cold-start improvement is established by these checks.

### Follow-up on alphabet scrubbing

Both p95 metrics triggered regression alerts for the 32 ms experiment. The [80 ms retest](../history/2026-12-30-d5833e1-rail80.json) still measured 29.83 ms CPU p95 and 22.94 ms overrun. The [final isolated run](../history/2026-12-30-8e2176b-rail-settle.json) measured 21.68 ms CPU p95 and 16.02 ms overrun. It uses eight positions per letter for the 72 ms dwell timer. The wave continues to follow the finger, and release selects the final target immediately. This run stayed within the control thresholds, although its 65.68 ms p99 overrun shows that long frames remain.

Only scrubbing was retested on the last two builds. An Android cold launch after the final in-place install reported 657 ms total time. This is a single observation with no matched cold-start control.

The final optimized build matched the earlier Settings digest, rendered one frame in a 60-second idle sample and completed two more navigation cycles without a process restart. The phone remained connected to USB throughout.

## Search mode picker · Galaxy A32 · Android 13 · 2026-12-30

The [optimized build](../history/2026-12-30-b9fc499.json) matched the installed APK by SHA-256. Five iterations per scenario with existing ART compilation passed the [control](../history/2026-12-30-46f6a38.json) regression check. The suite exercises regular search. It does not open the mode picker.

| Interaction      | Control CPU p95 | CPU p95 | Deadline overrun p95 | Overrun p99 |
| ---------------- | --------------: | ------: | -------------------: | ----------: |
| Type calc        |         77.6 ms | 64.4 ms |              71.4 ms |     95.2 ms |
| Open search      |         25.5 ms | 26.1 ms |              26.4 ms |    132.7 ms |
| Dismiss keyboard |         44.1 ms | 38.4 ms |              45.3 ms |     51.1 ms |
| Scrub alphabet   |         22.4 ms | 22.5 ms |              17.5 ms |     67.4 ms |

Typing improved at p95 but median CPU duration rose from 16.6 to 20.1 ms. Different revisions include several changes. These results cannot isolate the effect of the rounded field or picker.

### Optimization order

1. **Typing.** Trace input, ranking, result publication and the first correct result drawn separately. Test coalescing intermediate lists during bursts against single keystrokes. Median cumulative layout took 83.1 ms per burst, with two passes over 10 ms. Track both median and p95.
2. **Opening search.** Investigate the single expensive layout in each trace (median 74.6 ms). Compare initial suggestion layout with and without icons and measure keyboard readiness. Track p99 overrun and time to first usable input.
3. **Keyboard dismissal.** Compare simultaneous page and keyboard animations with a fixed page during dismissal. Median cumulative buffer acquisition took 253.1 ms and UI handoff 227.9 ms, versus 9.7 ms of layout. Check frame queueing before changing Compose layout.
4. **Drawer.** Trace the first opening separately from the final letter jump. Each scrub trace had one layout over 10 ms (median 66.9 ms). Test preparing destination rows and icons while preserving finger tracking. Check p99 and the final selected letter.
5. **Coverage.** Add isolated tests for mode switching, first drawer access, widget editing and cold startup. Repeat with the same keyboard, preferences and refresh rate before accepting changes.

Perfetto phase times overlap and include waits. They cannot establish GPU saturation. The 20 traces reported invalid scheduler states, dropped timestamps and empty power rail packets across the run, with no low-memory kills.

### Whole gestures and idle

Android gfxinfo marked 63 of 86 frames janky on the first drawer round trip in the script, 95 of 261 on three further trips, 260 of 382 across three search trips and 59 of 298 across three widget trips. This first trip started in an existing process. These figures cover multiple actions and use different metrics from Macrobenchmark. After the gestures, process PSS was 128.9 MiB.

Home drew one frame in 60 idle seconds. Two subsequent search and widget cycles completed without a launcher restart. The phone was charging over USB, so this sample cannot establish battery drain.

## Search input to display · Galaxy A32 · Android 13

Each experiment starts from the [instrumented control](../history/2026-12-30-8d0ba50-search-trace.json). The [uninstrumented run](../history/2026-12-30-8bfe691-search-base.json) measured 83.6 ms typing CPU p95 and 28.2 ms opening CPU p95. The earlier 64.4 ms and 26.1 ms measurements came from a different session. Compare the runs below within this session.

Each scenario ran five times on an optimized build with existing ART compilation. The separate Android gfxinfo measurement covers three round trips through search, typing and dismissal. Excluded interrupted runs and runs where the installed package changed. Raw traces are local. See [search tracing instructions](../README.md#trace-search-latency) and [the Perfetto query](../../tools/search-latency.sql).

| Build                                                                                | Typing CPU p95 | Opening CPU p95 | Single key CPU p95 |    Gesture jank |
| ------------------------------------------------------------------------------------ | -------------: | --------------: | -----------------: | --------------: |
| Control                                                                              |        78.3 ms |         27.2 ms |            98.4 ms | 243/387 (62.8%) |
| [Wait one frame](../history/2026-12-30-8d0ba50-search-frame.json)                    |        76.2 ms |         27.0 ms |            67.2 ms | 265/382 (69.4%) |
| [Scroll suggestions together](../history/2026-12-30-77c130a-search-suggestions.json) |        73.2 ms |         26.2 ms |            74.8 ms | 200/375 (53.3%) |
| [Shared row styling](../history/2026-12-30-8d0ba50-search-style.json)                |        80.4 ms |         28.4 ms |           157.0 ms | 203/372 (54.6%) |
| [Suggestions repeat](../history/2026-12-30-77c130a-search-repeat.json)               |        75.9 ms |         27.0 ms |            75.5 ms | 220/388 (56.7%) |

### What the user sees

Median time from a user edit entering the field to presentation of the first corresponding result viewport. The single key is `c`. Final edit timing starts at the last `c` of `calc`. Full burst timing includes the variable spacing between Android's injected key events. Each value is a median of five traces.

| Build                       | Single key | Final edit | Full burst |
| --------------------------- | ---------: | ---------: | ---------: |
| Control                     |   131.1 ms |    53.7 ms |   323.9 ms |
| Wait one frame              |   101.7 ms |    52.2 ms |   262.7 ms |
| Scroll suggestions together |   117.8 ms |    45.4 ms |   334.7 ms |
| Shared row styling          |   147.7 ms |    58.3 ms |   354.2 ms |
| Suggestions repeat          |   109.6 ms |    56.1 ms |   327.1 ms |

### Findings

- In the control, the single key spent a median 0.50 ms ranking on a worker thread, reached publication after 5.37 ms and took another 88.8 ms to draw. The final edit spent 0.82 ms ranking. A faster ranker would address very little of the measured delay.
- The result screen committed once per edit in the control. Expensive layout passes included lazy item composition. Rendering the two bounded suggestion groups in a scrollable column reduced the median number of opening `Compose:recompose` slices from 13 to 5 and the median worst opening layout pass from 67.57 to 26.59 ms. These slices include subcomposition. Longer lists still use keyed lazy rows.
- All 30 opening and 50 single-key icon lookups hit the cache in the control. Two misses occurred on the first burst. The suggestion change reduced icon lookups during a typical burst from 14 to 12. Keep the current cache size.
- Waiting until the next frame before publishing nonblank results still drew all four prefixes in every burst. Median layout passes increased from 6 to 9. Rejected because gesture jank and typing deadline overrun increased.
- Computing app row dimensions and text style once for the list and rendering labels with BasicText raised opening composition slices to 29 and increased single-key CPU p95. Rejected.

### Decision and limits

Keep the suggestion layout. The repeat measured five opening composition slices and a 20.63 ms median worst opening layout pass. Single-key presentation and gesture jank improved in both runs. The typing CPU p95 change was small relative to run-to-run variation. Final-edit presentation did not consistently improve. Typing deadline overrun p95 moved from 86.2 ms to 74.8 ms and then 97.6 ms on repeat. Full burst times include the variable input interval. All four prefixes still rendered. The initial targets of 32 ms typing CPU p95, 20 ms opening CPU p95 and 25% jank remain open.

Perfetto reported invalid scheduler states, negative timestamps dropped and empty power rail packets. Treat the latency figures as estimates. The clock excludes keyboard processing before the field sees the edit. The next experiment should use controlled key spacing to test burst coalescing independently of Android shell input timing.

## Keyboard and page motion experiment · Galaxy A32 · Android 13

[Five iterations per scenario](../history/2026-12-30-b9fc499-phase2.json) with a full-height result list and page motion following the IME during overlapping transitions. Opening Search measured 25.9 ms CPU and 26.6 ms overrun at p95. Keyboard dismissal measured 47.3 ms CPU and 47.2 ms overrun at p95, missing the 20 ms and 10 ms targets. Back dismisses the IME within Search, so this scenario does not exercise the page handoff.

Each dismissal trace contained two Compose layout passes. Median cumulative times per iteration were 5.87 ms for layout, 228.66 ms for UI thread handoff and 222.67 ms for buffer acquisition. These phases overlap. Dropped timestamps and invalid scheduler states limit precision. Another installation stopped the repeat after two iterations. Exclude that partial run and repeat against a matched control before shipping.
