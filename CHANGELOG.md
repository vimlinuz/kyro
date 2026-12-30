# Kyro changelog

## Unreleased

### Performance

- Dispose hidden pages when transitions settle and limit media and widget listeners to visible surfaces.
- Use a state-based search field, publish results without an extra frame delay and avoid resizing the result list during keyboard dismissal.
- Track alphabet changes independently of jitter within a letter. Prepare monochrome icons before uploading them to the GPU.
- Refresh the Baseline Profile from real Home, drawer, search and widget journeys.

### Reliability and privacy

- Offer recovery after repeated crashes or hangs on Android 11 and newer. Keep widget layouts when a provider disappears or a pending pin expires.
- Check shortcut ownership and profile availability. Protect app menus from screenshots and omit secret alerts, inline replies and authentication-required actions.
- Exclude hidden apps, aliases and optional access choices from settings exports. Restoring an older file preserves those local settings.
- Disable automatic Android app backup. See the [privacy policy](PRIVACY.md).

### Verification

- Check submitted benchmark reports and release shrinking outputs in CI. Add local settings screenshot, idle rendering and repeated navigation checks.
