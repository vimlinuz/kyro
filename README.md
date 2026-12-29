# Kyro

A minimal Android launcher for Android 8.0 (API 26) and newer. Kyro uses the
system wallpaper and searches installed apps locally.

## Try Kyro

Build a debug APK with `nix develop -c ./gradlew assembleDebug`. With a test
device connected, run `nix develop -c ./gradlew installDebug`. Open Kyro from
your current launcher to try it before choosing it as your default home app.

- Swipe up for the app drawer. Drag along the letters to jump between groups.
- Swipe left to search. Press Go to launch the first match.
  With an empty query, Kyro lists up to three recent apps, then up to three
  other frequent apps launched at least twice. Counts and last launch times
  come from successful Kyro launches and shortcuts.
- Long-press an app in search or the drawer to open Android App info, hide it,
  or edit comma-separated search aliases. Clear the field to remove aliases.
  Published shortcuts require Kyro to be the default launcher.
- Restore hidden apps by long-pressing home and tapping Show beside an app.
  Hiding only affects Kyro. Android settings and other launchers still list the app.
- Swipe down on home for notifications or double-tap empty space to lock
  (Android 9+). Either gesture offers setup for the optional Kyro gestures
  service in Android Accessibility settings. It requests no screen content or
  accessibility events. Disable it there to revoke access.
- Swipe right to open Widgets. Swipe left from Widgets to return home.
- Long-press home to choose a default launcher or change clock and widget settings.
- Tap the music note to review notification access. Android requires this access
  for media session discovery. Playback stays in your music app.

Use Back to return home. To switch launchers, open Android’s default home app settings.

## Development

With Nix flakes enabled, run `nix develop` to enter the development shell.
Format the repository with `nix fmt` and verify it with `nix flake check`.

To restore the project-local Codex skills after cloning, run this from the repository root.

```sh
nix develop -c skills install --frozen-lockfile
```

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
