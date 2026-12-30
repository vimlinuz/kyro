# Galaxy A32 startup, 2026-12-30

Samsung SM-A325F, Android 13. Five samples per metric in milliseconds. The control
was built from b9fc499 with the same isolated application ID as the Phase 5 build.
Both used R8 and ART speed-profile compilation. Setup was complete with optional
access disabled. See the [procedure](../../docs/development.md#startup-and-first-interaction).

| Metric | Control samples | Median | Phase 5 samples | Median |
|---|---|---:|---|---:|
| Cold | 243, 286, 266, 257, 224 | 257 | 420, 356, 430, 228, 286 | 356 |
| Warm | 101, 95, 149, 136, 93 | 101 | 164, 123, 112, 104, 112 | 112 |
| Hot | 79, 82, 105, 75, 147 | 82 | 107, 75, 80, 89, 82 | 82 |
| Cold to search focus | 2425, 1198, 1336, 1224, 1274 | 1274 | 1453, 1229, 1237, 1310, 1231 | 1237 |
| Cold to Calculator result | 3095, 2270, 2430, 2316, 2378 | 2378 | 2493, 2273, 2292, 2378, 2303 | 2303 |

Android reported all requested launch states in the completed comparison. An earlier
sequence stopped on an unclassified hot launch. Its partial results were excluded.
The first five Phase 5 cold launches reached fully drawn in 848, 775, 860, 554 and
591 ms (median 775 ms). This signal covers preferences and app discovery. The
control did not report it. The search test includes UI Automator polling, the swipe,
keyboard focus and text injection. It verifies a visible result without opening it.

The first run met all three median targets. Two cold launches and one hot launch
missed their targets. The small changes in search times and variation across launches
do not establish a speedup. Other benchmark activity on the device may have affected
results. The original single 657 ms observation had different conditions. The default
launcher with notification access restarts its process for MediaAccess and can produce
a warm launch even after force-stop. Reboot and memory-pressure starts remain untested.

## Repeat on the same Phase 5 APK

| Metric | Repeat samples (ms) | Repeat median | Median across ten |
|---|---|---:|---:|
| Cold | 277, 231, 229, 239, 220 | 231 | 258 |
| Warm | 111, 104, 105, 97, 99 | 104 | 108 |
| Hot | 81, 242, 77, 85, 82 | 82 | 82 |
| Cold fully drawn | 670, 523, 523, 568, 512 | 523 | 579.5 |

Across both rounds, 8/10 cold, 10/10 warm and 8/10 hot launches met the targets.
First display was substantially earlier than the first app list. Investigate app label
loading and search input latency before treating the first frame as interactive.
