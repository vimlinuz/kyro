-- Run on one Macrobenchmark iteration. Inspect capture issues before interpreting timings.
SELECT name, value
FROM stats
WHERE severity IN ('data_loss', 'error') AND value > 0;

-- FrameTimeline tags can overlap. Count each completed surface frame once per tag.
SELECT count(*) AS completed_frames,
       sum(jank_type LIKE '%App Deadline Missed%') AS app_late,
       sum(jank_type LIKE '%Buffer Stuffing%') AS queued,
       sum(jank_type LIKE '%SurfaceFlinger%Deadline Missed%') AS compositor_late
FROM actual_frame_timeline_slice AS frame
JOIN process USING (upid)
WHERE process.name = 'io.github.vimlinuz.kyro' AND frame.dur > 0;

-- Durations are inclusive. Do not sum nested phases or parallel threads.
SELECT thread.name AS thread, slice.name AS phase, count(*) AS calls,
       round(sum(slice.dur) / 1e6, 2) AS total_ms,
       round(max(slice.dur) / 1e6, 2) AS worst_ms
FROM slice
JOIN thread_track ON thread_track.id = slice.track_id
JOIN thread USING (utid)
JOIN process USING (upid)
WHERE process.name = 'io.github.vimlinuz.kyro' AND slice.dur > 0
  AND slice.name IN ('Compose:recompose', 'AndroidOwner:measureAndLayout',
                     'TextStringSimpleNode::measure', 'Record View#draw()',
                     'postAndWait', 'dequeueBuffer', 'waiting for GPU completion')
GROUP BY thread.name, slice.name
ORDER BY total_ms DESC;
