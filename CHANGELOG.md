# Kyro changelog

## Unreleased

### Search

- Choose individual search prefixes for contacts, files, calculations, Android settings and web search. Use `@` and `:` independently of regular contact and settings results. Regular System settings results and web search start off.

### Interaction and accessibility

- Music and clock settings open one group at a time. Search opens the matching group or shows the control that enables a hidden option.

- Choose from seven optional music visualizers with per-page placement, size, intensity and color. The preview uses simulated motion. Audio-reactive mode requires separate consent.

- Configure **Clock and date** and **Music** with separate Home and Widgets previews. Each component can follow Home while keeping visibility independent. Turning off sharing restores the previous Widgets choices.
- Choose an inline or stacked Home clock and show or hide the time, date and next alarm separately. Find wallpaper and charging controls under **Home screen**.

- Customize music gestures independently on Home and Widgets. The artwork, track text and music buttons now use the clock’s subtle press feedback.
- Adjust the alphabet rail height on either edge to reach more letters with a shorter swipe.
- Choose a looping charging effect at the bottom of Home. Bolt, Charge ring, Ripple, Flow, Breathe and Rise run only during active charging. The default remains Off.
- Charge ring now pulses directly on the circle at the current battery level.
- Reverse a closing page through Home without resetting its position. With Android animations disabled, swipes switch pages on release and the alphabet stays in place.
- Select a letter on touch-down in the drawer. The alphabet wave and list now move together.
- Keep the search field width stable, dismiss the keyboard when leaving search and wait for higher-priority contact results on Go.
- The widget menu now shows only settings, alignment and removal. Screen reader users can move and resize widgets using grip actions. Larger text gets more room in app lists, settings and music controls.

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
