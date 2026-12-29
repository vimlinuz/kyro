# Kyro

A minimal Android launcher for ARM64 devices running Android 10 (API 29) and newer. Kyro uses the
system wallpaper and searches installed apps locally.

## Try Kyro

Build a debug APK with `nix develop -c ./gradlew assembleDebug`. With a test
device connected, run `nix develop -c ./gradlew installDebug`. Open Kyro from
your current launcher to try it before choosing it as your default home app.

- Swipe up on Home for Android Recents. Drag along either side to open the app drawer and jump between letters.
- Swipe left to search. Press Go to launch the first match.
  With an empty query, Kyro lists up to three recent apps, then up to three
  other frequent apps launched at least twice. Counts and last launch times
  come from successful Kyro launches and shortcuts. Search matches partial names,
  letters in order and aliases while keeping the original labels.
- Long-press an app in search or the drawer for a floating menu with Android
  App info and available app shortcuts. Shortcuts require Kyro to be the default launcher.
- Under **Settings → Manage apps**, search by name and tap **Hide** or **Show**.
  Hidden apps appear first here. Hiding only affects Kyro. Tap an app name to
  edit comma-separated search aliases. Clear the field to remove aliases.
- Swipe down on home for notifications or double-tap empty space to lock the screen.
  These gestures and Recents offer setup for the optional Kyro gestures
  service in Android Accessibility settings. It requests no screen content or
  accessibility events. Disable it there to revoke access.
- Swipe right to open Widgets. Swipe left from Widgets to return home.
- Long-press home to choose a default launcher or change clock and widget settings.
- Tap the music note to review notification access. Android requires this access
  for media session discovery. Playback stays in your music app.

Use Back to return home. To switch launchers, open Android’s default home app settings.

## Personalization and access

Kyro uses the system wallpaper’s primary color and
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

See the [benchmark history](benchmarks/README.md) for device results and recording instructions.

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

## APK releases

GitHub Actions checks pull requests into `main` and pushes to `main`. CI runs
the version tests, Android unit tests, debug and release lint, and builds one
optimized ARM64 APK. The initial switch from `0.1` to `0.1.0` keeps version
code 1 and publishes nothing.

To publish, change `versionName` and increase `versionCode` together in
`app/build.gradle.kts`, for example `0.1.1` and `2`. Once the change reaches
`main` and checks pass, a separate job signs the checked build and publishes
`Kyro-0.1.1-arm64-v8a.apk` and its `.sha256` file under `v0.1.1` on
[GitHub Releases](https://github.com/vimlinuz/kyro/releases) with generated
notes. A suffix such as `-rc.1` marks a prerelease.

The signing job reads four GitHub Actions repository secrets.
`ANDROID_KEYSTORE_BASE64` holds the Base64-encoded keystore.
`ANDROID_KEYSTORE_PASSWORD`, `ANDROID_KEY_ALIAS` and `ANDROID_KEY_PASSWORD`
unlock the signing key. Keep an encrypted backup of the original keystore
and its credentials. The workflow checks the certificate fingerprint before
publishing. Debug and benchmark builds use a different certificate. Switching
from those to the first release requires uninstalling the test build, which
removes local settings.

Run the same checks locally with the Nix shell.

```sh
nix develop -c actionlint .github/workflows/android.yml
nix develop -c python3 -B .github/test_version.py
nix develop -c ./gradlew testDebugUnitTest lintDebug lintRelease assembleRelease
```

### Phone performance checks

Use one unlocked ARM64 phone with setup complete, right-edge alphabet navigation (or pass `--left`), swipe left for search and swipe right for widgets. Use a test device with the debug signing key. The benchmark sends gestures and types `calc` into Kyro. Keep the phone untouched during the run.

```sh
nix develop -c ./gradlew assembleBenchmark
nix develop -c adb install -r app/build/outputs/apk/benchmark/app-arm64-v8a-benchmark.apk
nix develop -c python3 tools/performance.py --cycles 5
```

Compare repeated runs on the same device at the same refresh rate. The JSON lines report Android's jank counters and p95 frame time for each round trip plus process PSS and cumulative per-UID battery estimates. Use a long run on wireless ADB, unplugged, for battery comparisons. Missing estimates are null. Charging, rounding and other device activity can mask short-run changes. These samples do not reset system statistics.

The initial Baseline Profile targets compiled Kyro startup, alphabet and search methods. To refresh from ART on a phone supporting `pm dump-profiles --dump-classes-and-methods`, build with `-PcollectProfile` added to the Gradle command, install that unminified benchmark APK, then add `--profile` to the Python command. Review the resulting `app/src/main/baseline-prof.txt` and run `nix develop -c profgen validate app/src/main/baseline-prof.txt`. Rebuild and reinstall the optimized benchmark before measuring. Release builds always use R8.

### Isolate frame costs

With the optimized benchmark APK installed as above, enable the right alphabet rail in Kyro and use a soft keyboard. Run the separate test APK on an unlocked phone. Macrobenchmark restarts Kyro between tests. The test runner and profiling manifest are excluded from release builds.

```sh
nix develop -c adb install -r -t macrobenchmark/build/outputs/apk/benchmark/macrobenchmark-benchmark.apk
nix develop -c adb shell am instrument -w -e class io.github.vimlinuz.benchmark.LauncherBenchmark io.github.vimlinuz.benchmark/androidx.test.runner.AndroidJUnitRunner
```

The suite measures opening search, typing `calc`, dismissing the keyboard and scrubbing an already open drawer. Each test runs five iterations with existing ART compilation. Append `#dismissKeyboard` to the class name to run just that test. Compare CPU frame time and frame overrun at p50 and p95. Positive overrun means a missed deadline. Keep the device, refresh rate, keyboard, launcher preferences and warmup consistent.

Pull an iteration using the path printed by instrumentation and inspect it locally with Perfetto's Trace Processor.

```sh
nix develop -c adb pull "$TRACE_PATH" /tmp/kyro.perfetto-trace
trace_processor /tmp/kyro.perfetto-trace -q tools/frame-costs.sql
```

Check trace import errors first. FrameTimeline tags overlap and may be missing on older Android versions. The GPU completion and HWC release rows show fence waits on devices that expose them. A long wait alone cannot establish GPU saturation. Layout, drawing and waiting times can be nested. Compare the same phase across iterations. Keep traces private because they can contain device and process details.
