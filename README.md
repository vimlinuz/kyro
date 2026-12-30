<p align="center">
  <img src="docs/kyro.svg" width="96" height="96" alt="Kyro logo">
</p>

<h1 align="center">Kyro</h1>

<p align="center">
  A minimal Android launcher with a customizable clock, local search and an alphabetical app drawer.
</p>

<p align="center">
  <a href="https://github.com/vimlinuz/kyro/actions/workflows/android.yml"><img src="https://github.com/vimlinuz/kyro/actions/workflows/android.yml/badge.svg?branch=main" alt="Android CI status"></a>
</p>

<p align="center">
  <a href="https://github.com/vimlinuz/kyro/releases">Releases</a> ·
  <a href="docs/guide.md">User guide</a> ·
  <a href="docs/development.md">Development</a> ·
  <a href="benchmarks/reports/performance.md">Benchmarks</a>
</p>

Kyro keeps your wallpaper, clock and music controls on Home. Slide a finger along the edge to jump to a letter, or swipe left and type a few characters. Press **Go** to open the first match.

<p align="center">
  <img src="docs/screenshots/home.webp" width="30%" alt="Home with a stacked clock and date over a dark wallpaper">
  <img src="docs/screenshots/modes.webp" width="30%" alt="Search mode picker with contacts, files, calculator, system settings and web search">
  <img src="docs/screenshots/music.webp" width="30%" alt="Music settings with a compact player preview and separate Home and Widgets tabs">
</p>

## Install

Kyro supports **Android 10 and newer on ARM64 devices**.

1. Download the file ending in `-arm64-v8a.apk` from the [latest release](https://github.com/vimlinuz/kyro/releases/latest).
2. Install the APK and open Kyro from your current launcher. You can try it before making it your default.
3. Long-press empty space on Home and open **Setup and permissions**. Choose Kyro as your home app when ready. Switch back in Android’s default app settings.

To verify the download, save the matching `.apk.sha256` file beside the APK. For 1.0.0, run `sha256sum -c Kyro-1.0.0-arm64-v8a.apk.sha256` in that folder.

You can also [build a debug APK](docs/development.md#build-and-run) from source.

**Moving from a debug or benchmark build?** Save a backup under **Settings → Backup and restore** before uninstalling it. Android requires a fresh install because the release uses a different signing key. [See what the backup includes](docs/guide.md#backup-and-restore).

See the [configuration guide](docs/guide.md) to [change Home gestures](docs/guide.md#gestures), [style the clock](docs/guide.md#clock-and-date) or [choose search providers](docs/guide.md#search-and-history).

## Home gestures

| Gesture                | Default action                     |
| ---------------------- | ---------------------------------- |
| Drag along a side edge | Browse apps by letter              |
| Swipe left             | Search apps and optional providers |
| Swipe right            | Open widgets. Swipe left to return |
| Swipe up               | Show Android Recents               |
| Swipe down             | Open notifications                 |
| Double-tap empty space | Lock the screen                    |
| Long-press empty space | Open Kyro settings                 |

Android handles gestures that start on the navigation bar. Customize swipes in **Settings → Gestures** and choose a side under **App drawer → Alphabet edge**.

## Everyday use

- **Search** shows recent and frequent apps before you type. Try [search prefixes](docs/guide.md#search-prefixes) to calculate or find files. Add aliases, hide apps or clear launch history in settings. Long-press an app for App info and Android shortcuts, or enable [app action search](docs/guide.md#app-actions).
- **Music** follows your active player. Tap the track to open its app or swipe the artwork to change tracks. Choose a [music layout](docs/guide.md#music-layout) for each page and turn on seeking or timestamps if you want them.
- [**Widgets**](docs/guide.md#widgets-page) live on a separate page. Choose **Edit → Add widget** to place a widget from an installed app. Drag to move or resize it.
- **Appearance** lets you adjust clock position, typography, wallpaper dimming, icons and spacing. Tap the clock for alarms, hold it for timers or tap the date for your calendar.

## Privacy and permissions

Read the [privacy policy](PRIVACY.md) and [changelog](CHANGELOG.md).

Kyro works offline. It keeps launch counts and times locally for suggestions and does not save search queries. The access options below are optional.

| Access                              | What it enables                                                                                                                           |
| ----------------------------------- | ----------------------------------------------------------------------------------------------------------------------------------------- |
| Notification access                 | Control music and optionally show [notification indicators and app menu previews](docs/guide.md#notifications)                            |
| Contacts                            | Match names from the device in search                                                                                                     |
| Microphone                          | Enable the [audio-reactive visualizer](docs/guide.md#music-visualizer) for device playback. Simulated styles require no audio permission. |
| Kyro gestures accessibility service | Open Recents, show notifications and lock the screen. The service requests no screen content or accessibility events                      |

Some clock apps, including Samsung Clock, require the install-time `SET_ALARM` permission to show alarms and timers. Clock gestures open those screens.

Review access in **Settings → Setup and permissions**. Android controls permission revocation.

## Feedback

[Report a problem](https://github.com/vimlinuz/kyro/issues) with your phone model, Android version, Kyro version and steps to reproduce it. Remove personal details from screenshots and logs.

Kyro is licensed under the [GNU Affero General Public License v3](LICENSE).
