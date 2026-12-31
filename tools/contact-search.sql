-- Set delay_ms to the debounce in the tested build (120 on 71a7a93).
INCLUDE PERFETTO MODULE android.binder;

WITH
  settings AS (SELECT 50 AS delay_ms),
  calls AS (
    SELECT client_ts AS t, client_dur AS d
    FROM android_binder_txns
    WHERE client_process = 'io.github.vimlinuz.kyro'
      AND server_process = 'android.process.acore'
  ),
  -- Group the query and cursor calls that start within 30 ms.
  lookups AS (
    SELECT c.t, (
      SELECT MAX(t + d) FROM calls WHERE t BETWEEN c.t AND c.t + 30000000
    ) AS done
    FROM calls c
    WHERE NOT EXISTS (
      SELECT 1 FROM calls WHERE t BETWEEN c.t - 30000000 AND c.t - 1
    )
  ),
  frames AS (
    SELECT f.ts, f.dur, f.jank_type
    FROM actual_frame_timeline_slice f JOIN process p USING (upid)
    WHERE p.name = 'io.github.vimlinuz.kyro' AND f.dur > 0
  ),
  paired AS (
    SELECT t, done,
      (SELECT MAX(ts + dur) FROM frames WHERE ts < t - delay_ms * 1000000) AS previous_end,
      (SELECT MIN(ts) FROM frames WHERE ts >= done) AS next_start
    FROM lookups CROSS JOIN settings
  )
SELECT
  ROUND((t - trace_start()) / 1e6) AS lookup_start_ms,
  ROUND((done - t) / 1e6, 1) AS provider_ms,
  ROUND((ts + dur - previous_end) / 1e6, 1) AS estimated_gap_ms,
  ROUND(dur / 1e6, 1) AS frame_ms,
  jank_type
FROM paired LEFT JOIN frames ON ts = next_start
ORDER BY t;
