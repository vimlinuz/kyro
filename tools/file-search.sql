-- Keep short follow-up calls visible so they can be distinguished from folder reads.
INCLUDE PERFETTO MODULE android.binder;

SELECT
  ROUND((client_ts - trace_start()) / 1e6, 1) AS start_ms,
  ROUND(client_dur / 1e6, 1) AS duration_ms,
  ROUND((client_ts + client_dur - trace_start()) / 1e6, 1) AS end_ms
FROM android_binder_txns
WHERE client_process = 'io.github.vimlinuz.kyro'
  AND server_process = 'com.android.externalstorage'
ORDER BY client_ts;
