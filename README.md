# kyro

## Development

With Nix flakes enabled, run `nix develop` to enter the development shell.
Format the repository with `nix fmt` and verify it with `nix flake check`.

To restore the project-local Codex skills after cloning, run this from the repository root.

```sh
nix develop -c skills install --frozen-lockfile
```

### Android tools

The shell includes JDK 21, Gradle for bootstrapping the wrapper, and ktlint for Kotlin
formatting. Use the project wrapper for builds once it exists.

On x86-64 Linux and macOS the flake enables the Android SDK license setting and
provides platform 37.1, Build Tools 36.0.0, and ADB. On ARM Linux, supply an
external SDK. The emulator is omitted.

```sh
nix develop -c gradle --version
nix develop -c adb devices
```
