# ThorShowdown

A [Pokémon Showdown](https://pokemonshowdown.com) client for the AYN Thor, a dual-screen Android handheld.
The top screen shows the battle as the Showdown site draws it. The bottom screen is a native menu
where you log in, pick a format and team, search for a battle and choose moves, switches and targets.

ThorShowdown is an unofficial fan project, not affiliated with Pokémon Showdown, Nintendo, Game Freak
or The Pokémon Company.

## Status

Alpha. Singles and doubles ladder battles work, with team import (export text and PokePaste), team
preview, Terastallization and Mega Evolution. See the
[workplan](context/planning/workplan.md) for what's next.

## Install

1. Download `ThorShowdown-<version>.apk` from the
   [latest release](https://github.com/jaydenfont/ThorShowdown/releases). To check the download, compare
   `shasum -a 256 ThorShowdown-<version>.apk` with the `.sha256` file next to it.
2. Copy the APK to the Thor and open it, or install it from a computer over USB with
   `adb install ThorShowdown-<version>.apk`.
3. Allow installs from that source when Android asks. Every release is signed with the same key, so
   newer versions install over older ones and keep your login and teams.

Needs Android 13 (API 33) or newer.

## Build

Requires the JDK that ships with Android Studio and the Android SDK (`local.properties` with `sdk.dir`).

```bash
./gradlew assembleDebug            # debug APK: app/build/outputs/apk/debug/app-debug.apk
./gradlew installDebug             # install on the connected device or emulator
```

Release builds are signed only when the signing key is provided through environment variables; see
[release.md](context/design/release.md). Releases are built by GitHub Actions when a version tag is pushed.

## Test

```bash
./gradlew ktlintCheck              # lint the whole project
./gradlew test                     # unit tests, all modules
./gradlew :tools:qaRun             # workflow tests on the emulator (local only)
```

More commands (live server tests, instrumented tests, regenerating move data) are in
[CLAUDE.md](CLAUDE.md). The design starts at [architecture.md](context/design/architecture.md).

## Project layout

| Module | What it is |
|---|---|
| `app/` | The Android app: UI, view models, repository and session manager. |
| `showdown-client/` | Pure-Kotlin library for the Showdown protocol. |
| `teams/` | Pure-Kotlin library for importing and packing teams. |
| `tools/` | Build tools run by hand: move data generation and the workflow test runner. |

## Third-party material

Libraries, data and code from other projects, with their licenses, are listed in
[THIRD_PARTY.md](THIRD_PARTY.md).
