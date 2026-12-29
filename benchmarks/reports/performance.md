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
