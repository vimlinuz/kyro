# Developing Kyro

With Nix flakes enabled, run `nix develop` to enter the development shell.
Format the repository with `nix fmt` and verify it with `nix flake check`.

To restore the project-local Codex skills after cloning, run this from the repository root.

```sh
nix develop -c skills install --frozen-lockfile
```

## Build and run

Run these commands from the repository root with an authorized ARM64 phone connected for installation.

```sh
nix develop -c ./gradlew assembleDebug
nix develop -c ./gradlew installDebug
```

The debug APK is in `app/build/outputs/apk/debug/`. Release builds use a different signing key.

## Performance checks

See the [benchmark history](../benchmarks/README.md) for device results and recording instructions.

Build the optimized, debug-signed APK with
`nix develop -c ./gradlew testDebugUnitTest lintDebug assembleBenchmark`.
The device-generated baseline and startup profiles live in `app/src/main`.
Keep the Startup Profile in `app/src/main/baselineProfiles/` so AGP includes it.
Inspect the merged rules under `app/build/intermediates/merged_startup_profile` and
the expanded Baseline Profile under `app/build/intermediates/r8_art_profile`.
Kyro requests a high frame rate during page motion and alphabet navigation
on supported devices and leaves the idle refresh rate to Android.

For a repeatable device check, warm the drawer once, then run
`nix develop -c adb shell dumpsys gfxinfo io.github.vimlinuz.kyro reset`.
Repeat the same swipe, alphabet scrub and Back sequence three times.
Inspect `gfxinfo`, `meminfo` and `batterystats --charged` with the same package
name. Compare multiple runs with the same screen refresh rate, power mode and
media state. USB charging limits the usefulness of battery estimates.

## Android tools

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
the version and benchmark tool tests, Android unit tests, debug and release lint, and builds one
optimized ARM64 APK. It checks the app ID, minimum SDK, ABI and alignment, and rejects debuggable builds or builds requesting internet access. Pushes with unchanged versions publish nothing.

To publish, change `versionName` and increase `versionCode` together in
`app/build.gradle.kts`, for example `0.1.0-alpha.1` and `2`. Once the change reaches
`main` and checks pass, a separate job signs the checked build and publishes
`Kyro-0.1.0-alpha.1-arm64-v8a.apk` and its `.sha256` file under `v0.1.0-alpha.1` on
[GitHub Releases](https://github.com/vimlinuz/kyro/releases) with installation instructions and generated notes. A suffix such as `-rc.1` marks a prerelease.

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
nix develop -c python3 -B -m unittest discover -s tools
nix develop -c ./gradlew testDebugUnitTest lintDebug lintRelease assembleRelease
```

## Phone performance checks

Use one unlocked ARM64 phone with setup complete, right-edge alphabet navigation (or pass `--left`), swipe left for search and swipe right for widgets. Use a test device with the debug signing key. The benchmark sends gestures and types `calc` into Kyro. Keep the phone untouched during the run.

```sh
nix develop -c ./gradlew assembleBenchmark
nix develop -c adb install -r app/build/outputs/apk/benchmark/app-arm64-v8a-benchmark.apk
nix develop -c python3 tools/performance.py --cycles 5
```

Compare repeated runs on the same device at the same refresh rate. The JSON lines report Android's jank counters and p95 frame time for each round trip plus process PSS and cumulative per-UID battery estimates. Use a long run on wireless ADB, unplugged, for battery comparisons. Missing estimates are null. Charging, rounding and other device activity can mask short-run changes. These samples do not reset system statistics.

## Startup and first interaction

Use an unlocked Android 13 test phone in the Nix shell. Leave its current launcher selected.
The isolated benchmark has a separate package and preferences so the notification listener
cannot restart Kyro between force-stop and launch. Leave optional permissions off, dismiss
Welcome with Back and keep the default gestures. Use an English device with Calculator
installed for the interaction test.

```sh
apk=app/build/outputs/apk/benchmark/app-arm64-v8a-benchmark.apk
./gradlew -PisolatedStartup :app:assembleBenchmark
adb install --user current -r "$apk"
adb shell am start -W -n io.github.vimlinuz.kyro.startup/io.github.vimlinuz.kyro.MainActivity
# Dismiss Welcome before installing the unminified build over this one.
./gradlew -PisolatedStartup -PcollectProfile :app:assembleBenchmark
adb install --user current -r "$apk"
python3 tools/performance.py --isolated --profile --cycles 2
profgen validate app/src/main/baselineProfiles/startup-prof.txt
profgen validate app/src/main/baseline-prof.txt
./gradlew -PisolatedStartup assembleBenchmark
adb install --user current -r "$apk"
adb install --user current -r macrobenchmark/build/outputs/apk/benchmark/macrobenchmark-benchmark.apk
python3 tools/startup.py --cycles 10
adb shell am instrument -w -e class io.github.vimlinuz.benchmark.FirstInteractionTest io.github.vimlinuz.benchmark/androidx.test.runner.AndroidJUnitRunner
```

Start with a fresh collection install. Android 13 on the A32 restricts clearing ART
profiles from the shell. The collector skips installation of the bundled profile and
rejects startup captures containing drawer or search navigation. It captures home before
navigation for DEX layout, then includes drawer, search and widgets in the Baseline Profile.
Review both diffs. Use the same compilation state and device conditions for comparisons.

The timing script installs the packaged profile, verifies speed-profile compilation,
then records Android's TotalTime and checks LaunchState. Cold stops the process,
warm clears the activity task, and hot brings it back from the background. These are process
launches with the system disk cache intact. Fully drawn marks availability of preferences and
the initial app list. The interaction test separately times launch through search focus and
a visible Calculator result, including shell, gesture, typing and UI Automator overhead.

## Isolate frame costs

With the regular benchmark APK installed without `-PisolatedStartup`, enable the right alphabet rail in Kyro and use a soft keyboard. Run the separate test APK on an unlocked phone. Macrobenchmark restarts Kyro between tests. The test runner and profiling manifest are excluded from release builds.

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

## Device regression checks

Use the same unlocked test phone, wallpaper, locale, display size, font and default gestures between runs. Close media playback. The following commands assume an English phone with Calculator. The first creates a local digest of the middle of Settings, excluding status and navigation bars. No screenshot is saved. The second checks that digest, measures idle frames and exercises search and widgets repeatedly. Add `--launch` to open Calculator once and update local launch history.

```sh
nix develop -c python3 -B tools/device_checks.py --snapshot benchmarks/raw/settings.sha256 --record
nix develop -c python3 -B tools/device_checks.py --snapshot benchmarks/raw/settings.sha256 --idle 60 --cycles 30
```

The idle guard reports Android’s cumulative battery estimate and flags unexpected redraws. For energy comparisons use matching screen brightness, refresh rate and unplugged intervals. A short USB-powered run cannot establish battery drain.

On a disposable profile, test a synthetic app with notification access off and on, secret and ordinary alerts, dismissal, revoked permissions and hidden shortcuts. Repeat after pausing and resuming the work profile. Check that settings and widget IDs survive a reboot and an in-place provider update. Use a test device for destructive recovery tests.

Validate release mappings, manifest classes and embedded profiles after building with `nix develop -c python3 -B tools/check_release.py app/build/outputs/apk/release/app-arm64-v8a-release-unsigned.apk`.

### Icon and memory checks

With the benchmark build installed, run the device checks separately from timed
gestures. Sampling Android diagnostics adds overhead.

```sh
nix develop -c python3 -B tools/device_checks.py --idle 60 --cycles 30 --memory
```

The first home sample follows the idle interval. Subsequent home samples follow
navigation and may still include temporary allocations. Compare search samples
against the provisional 100 MiB PSS target and settled home samples against
70 MiB. Divide KiB by 1024. Repeat after changing icon size, toggling adaptive
icons and playing music with changing covers. Check the process exit history
with `adb shell dumpsys activity exit-info io.github.vimlinuz.kyro`.

The icon byte count covers cached bitmap allocations only. Visible rows may
retain evicted icons. Cache puts and evictions are cumulative per activity.
Check for sustained growth in activities or settled PSS after the cache fills.
Investigate growth with Android Studio heap dumps before and after repeated
cycles, comparing retained activities, media metadata and bitmaps. Use allocation
recording during scrolling to distinguish short-lived objects from retained ones.
