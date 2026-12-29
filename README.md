# Kyro

A minimal Android launcher for Android 8.0 (API 26) and newer. Kyro uses the
system wallpaper and searches installed apps locally.

## Try Kyro

Build a debug APK with `nix develop -c ./gradlew assembleDebug`. With a test
device connected, run `nix develop -c ./gradlew installDebug`. Open Kyro from
your current launcher to try it before choosing it as your default home app.

- Swipe up on Home for Android Recents. Drag along either side to open the app drawer and jump between letters.
- Swipe left to search. Press Go to launch the first match.
  With an empty query, Kyro lists up to three recent apps, then up to three
  other frequent apps launched at least twice. Counts and last launch times
  come from successful Kyro launches and shortcuts. Search highlights matching
  text in visible names, including letters matched in order.
- Long-press an app in search or the drawer for a floating menu with Android
  App info and available app shortcuts. Shortcuts require Kyro to be the default launcher.
- Under **Settings → Manage apps**, search by name and tap **Hide** or **Show**.
  Hidden apps appear first here. Hiding only affects Kyro. Tap an app name to
  edit comma-separated search aliases. Clear the field to remove aliases.
- Swipe down on home for notifications or double-tap empty space to lock
  (Android 9+). These gestures and Recents offer setup for the optional Kyro gestures
  service in Android Accessibility settings. It requests no screen content or
  accessibility events. Disable it there to revoke access.
- Swipe right to open Widgets. Swipe left from Widgets to return home.
- Long-press home to choose a default launcher or change clock and widget settings.
- Tap the music note to review notification access. Android requires this access
  for media session discovery. Playback stays in your music app.

Use Back to return home. To switch launchers, open Android’s default home app settings.

## Personalization and access

On Android 8.1 and newer, Kyro uses the system wallpaper’s primary color and
wallpaper dimming to choose light or dark text. If Android supplies no color,
Kyro keeps light text. **Home and clock → Immersive home** hides both system
bars on Home. Swipe from the screen edge to reveal them temporarily.
**App drawer → Row height → Auto** adapts spacing to the screen and icon size.

Long-press empty space on Home to open settings. Search for an option by name,
then tap the result to open its section. Tap an option to choose a value in a
bottom sheet. Sliders preview changes as you drag and save on release. Use the
reset arrow beside a changed preference to restore its default.

**Home and clock** previews
the clock over the current wallpaper. Choose a vertical position and alignment,
select a date preset or enter a pattern such as `EEE, MMM d`. Tap the clock
on Home to open alarms. **App drawer** previews two visible apps. Each screen
can import its own local TTF or OTF file (up to 16 MB). A new import replaces
that section's previous font.

**Search and history** lets you enable and reorder apps, Android settings and
contacts. Go opens the first visible result. Queries of four or more characters
also match a word or alias with one missing, extra, replaced or swapped letter.
Clear usage history removes Kyro's launch counts and dates, including hidden
apps. Search text is never written to disk.

Open **Setup and permissions** from Kyro settings to revisit first-run setup.
All access is optional. Change the six home gestures in settings. If you
reassign long press, a single tap on empty space opens settings. The alphabet
rail supports either edge, both, or neither. Change **Settings → Gestures → Swipe up** to Apps if you prefer the drawer. Android handles swipes starting on the navigation bar itself.

- Change clock size, typeface and alignment, wallpaper dimming, status bar,
  list size and spacing, and gesture feedback. System colors require Android 12. Android 13 can use themed icon masks. Other icons use grayscale.
- Search includes common Android settings screens after two characters.
  Enable contact search to include local contact names. Results are never
  stored. Disable it in setup or revoke Contacts access in Android settings.
- On the widget page, tap **Edit → Add widget** or use **Settings → Widgets → Add widget**.
  Search by app or widget name, then tap a preview row. Android may ask for
  approval or open the app's configuration screen. Kyro reveals the saved widget.
- In **Edit**, drag a widget's heading to move it. Drag the corner grip to resize
  along supported axes. Use the three-dot menu for step-by-step sizing, moving,
  placement of narrow widgets, provider settings, stacking and removal.
  Tap **Done** or press Back to finish editing.
  Stack above groups a widget with its neighbor. Use Previous and Next to switch
  widgets and Unstack to separate the visible one. Settings → Widgets controls
  spacing, corner radius and opacity for widgets with separate backgrounds.
  Edit mode shows live dimensions and offers provider settings where supported.
  Kyro retries missing providers and keeps widget slots when Android restores IDs.
  You can pause widgets without losing the layout. On Android 11 and
  newer, Kyro offers to pause widgets after a crash or unresponsive session.
- Tap the artwork, title or artist to open the music app for the current session.
  Swipe the artwork left for next or right for previous. Drag the seek bar when
  supported. With multiple sessions, long-press the track to switch players
  or return to Automatic. Music settings can tint
  controls from artwork and hide a paused player after a delay. Both are off
  by default.

## Development

With Nix flakes enabled, run `nix develop` to enter the development shell.
Format the repository with `nix fmt` and verify it with `nix flake check`.

To restore the project-local Codex skills after cloning, run this from the repository root.

```sh
nix develop -c skills install --frozen-lockfile
```

### Performance checks

Build the optimized, debug-signed APK with
`nix develop -c ./gradlew testDebugUnitTest lintDebug assembleBenchmark`.
The hand-authored baseline and startup profiles live in `app/src/main`.
Inspect the expanded rules under `app/build/intermediates/r8_art_profile`.
Kyro requests a high frame rate during page motion and alphabet navigation
on supported devices and leaves the idle refresh rate to Android.

For a repeatable device check, warm the drawer once, then run
`nix develop -c adb shell dumpsys gfxinfo io.github.vimlinuz.kyro reset`.
Repeat the same swipe, alphabet scrub and Back sequence three times.
Inspect `gfxinfo`, `meminfo` and `batterystats --charged` with the same package
name. Compare multiple runs with the same screen refresh rate, power mode and
media state. USB charging limits the usefulness of battery estimates.

### Android tools

The shell includes JDK 21, Gradle for bootstrapping the wrapper, and ktlint for Kotlin
formatting. Use the project wrapper for builds.

On x86-64 Linux and macOS the flake enables the Android SDK license setting and
provides platform 37.1, Build Tools 36.0.0, and ADB. On ARM Linux, supply an
external SDK. The emulator is omitted.

```sh
nix develop -c ./gradlew testDebugUnitTest lintDebug
nix develop -c adb devices
```
