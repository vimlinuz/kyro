# Kyro performance report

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
