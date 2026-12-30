-- One Macrobenchmark iteration per file. Check capture quality before using timings.
SELECT name, value FROM stats WHERE severity IN ('data_loss', 'error') AND value > 0;
INCLUDE PERFETTO MODULE android.memory.lmk;
SELECT count(*) AS low_memory_kills FROM android_lmk_events;

INCLUDE PERFETTO MODULE android.frames.timeline;
INCLUDE PERFETTO MODULE slices.with_context;

-- Input IDs are local to one Search instance. Keep superseded edits visible as gaps.
WITH markers AS (
    SELECT ts, dur, utid, str_split(name, '.', 2) AS stage, str_split(name, '.', 3) AS edit
    FROM thread_slice
    WHERE process_name = 'io.github.vimlinuz.kyro' AND name GLOB 'Kyro.search.*'
), edits AS (
    SELECT edit, min(ts) FILTER (WHERE stage = 'input') AS input,
           sum(dur) FILTER (WHERE stage = 'rank' AND dur >= 0) AS ranking,
           min(ts) FILTER (WHERE stage = 'publish') AS published,
           count(*) FILTER (WHERE stage = 'compose') AS compositions,
           min(ts) FILTER (WHERE stage = 'draw') AS drawn
    FROM markers GROUP BY edit
), presented AS (
    SELECT m.edit, min(display.ts + display.dur) AS shown
    FROM markers m
    JOIN android_frames f ON f.ui_thread_utid = m.utid
    JOIN slice frame ON frame.id = f.do_frame_id AND m.ts BETWEEN frame.ts AND frame.ts + frame.dur
    JOIN actual_frame_timeline_slice app ON app.id = f.actual_frame_timeline_id
    JOIN actual_frame_timeline_slice display USING (display_frame_token)
    WHERE m.stage = 'draw' AND display.surface_frame_token IS NULL AND display.dur > 0
      AND app.present_type != 'Dropped Frame' AND display.present_type != 'Dropped Frame'
    GROUP BY m.edit
)
SELECT edit, round(ranking / 1e6, 3) AS rank_ms, compositions,
       round((published - input) / 1e6, 2) AS to_publish_ms,
       round((drawn - published) / 1e6, 2) AS publish_to_draw_ms,
       round((drawn - input) / 1e6, 2) AS to_draw_ms,
       round((shown - input) / 1e6, 2) AS to_present_ms,
       round((shown - min(input) OVER ()) / 1e6, 2) AS from_first_edit_ms
FROM edits LEFT JOIN presented USING (edit)
WHERE input IS NOT NULL ORDER BY input;

SELECT name, count(*) AS calls, round(sum(dur) / 1e6, 2) AS total_ms,
       round(max(dur) / 1e6, 2) AS worst_ms
FROM thread_slice
WHERE process_name = 'io.github.vimlinuz.kyro' AND dur >= 0
  AND (name GLOB 'Kyro.icon.*' OR name IN ('Kyro.search.compose.0', 'Compose:recompose',
       'AndroidOwner:measureAndLayout', 'TextStringSimpleNode::measure', 'AndroidOwner:draw'))
GROUP BY name ORDER BY name;
