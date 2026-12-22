# Releases

Design for [#38 Release Management](https://github.com/jaydenfont/ThorShowdown/issues/38), which covers
[#2 Application Signing](https://github.com/jaydenfont/ThorShowdown/issues/2) and
[#3 Create Action for building release package](https://github.com/jaydenfont/ThorShowdown/issues/3).
Where it fits: [architecture.md](architecture.md). CI: `.github/workflows/ci.yml`.

## Purpose

Builds that people install have to be signed with one long-lived key, so that each new version installs
over the last. A release is cut from a tag. GitHub Actions builds the signed APK from that tag and
publishes a GitHub release with the APK, its SHA-256, the third-party notices and GitHub's automatic
source archives (zip and tar.gz). Nobody builds or uploads release files by hand.

## Decisions

| Topic | Decision |
|---|---|
| Versions | [Semantic versioning](https://semver.org): `vMAJOR.MINOR.PATCH`, with `-alpha.N`, `-beta.N` or `-rc.N` for pre-releases. The first release is `v0.1.0-alpha.1`. |
| Version in code | `versionName` in `app/build.gradle.kts` is the version without the `v`. `versionCode` goes up by one with every release, because Android only installs a higher code over a lower one. Both are bumped on the release branch, never on `main`. |
| App id | `applicationId` is `io.github.jaydenfont.thorshowdown`: the Play Store and Android refuse `com.example`, and the id can't change once people have installed the app. The Kotlin package and `namespace` stay `com.example.thorshowdown`; renaming them would touch every file for no user-visible gain. |
| Signing key | One RSA 4096 key (alias `thorshowdown`) in a PKCS12 keystore. It lives outside the repo (`~/.android/thorshowdown-release.jks` on the maintainer's machine, plus an offline backup) and in GitHub Actions secrets. Its keystore and key passwords are the same, as PKCS12 requires. Losing it means future versions can't update installed copies. |
| Signing config | `app/build.gradle.kts` reads four environment variables (`ReleaseSigningEnv`). When all are set, release builds are signed with them; otherwise release builds stay unsigned, so a fresh clone still builds. The workflow then fails at `apksigner verify`, so an unsigned APK is never published. |
| Trigger | Pushing a `v*` tag runs `.github/workflows/release.yml`. The workflow creates the GitHub release itself (`gh release create --verify-tag`), so nobody creates it by hand. |
| Checks | The workflow fails unless the tag is `v` + `versionName` (read with `./gradlew :app:printVersionName`). Before building it runs `ktlintCheck` and `test`, like CI. |
| Pre-releases | A tag with a `-` (`v0.1.0-alpha.1`) is published with `--prerelease`. |
| Release files | `ThorShowdown-<tag>.apk`, `ThorShowdown-<tag>.apk.sha256` and `THIRD_PARTY.md`. GitHub adds the source zip and tar.gz to every release by itself. |
| Notes | `--generate-notes`: GitHub lists the PRs merged since the previous tag. |
| Minification | Release builds keep R8 (`optimization.enable`) as before. The libraries' own consumer rules are enough: a signed release build launches, renders and loads the WebView on the emulator with no R8 errors. |

## Architecture

```
 maintainer's machine                        GitHub
 ┌──────────────────────────┐               ┌───────────────────────────────────────────────┐
 │ ~/.android/              │  gh secret set│ Actions secrets                               │
 │   thorshowdown-release.jks├──────────────▶│   RELEASE_KEYSTORE_BASE64  RELEASE_KEY_ALIAS  │
 │ (+ offline backup)       │               │   RELEASE_KEYSTORE_PASSWORD RELEASE_KEY_PASSWORD│
 └──────────────────────────┘               └───────────────┬───────────────────────────────┘
 ┌──────────────────────────┐  git push tag ┌───────────────▼───────────────────────────────┐
 │ release/vX branch        ├──────────────▶│ release.yml (on push: tags v*)                │
 │   versionName, versionCode│               │   check tag == v + versionName                │
 └──────────────────────────┘               │   decode keystore ─▶ RELEASE_KEYSTORE_PATH    │
                                            │   ktlintCheck, test                           │
 app/build.gradle.kts                       │   assembleRelease ◀── ReleaseSigningEnv       │
 ┌──────────────────────────┐               │   apksigner verify                            │
 │ ReleaseSigningEnv (enum) │◀──────────────┤   gh release create --verify-tag              │
 │ signingConfigs.release   │  env vars     └───────────────┬───────────────────────────────┘
 │ printVersionName task    │                               ▼
 └──────────────────────────┘               GitHub release vX: APK, .sha256, THIRD_PARTY.md,
                                            Source code (zip), Source code (tar.gz)
```

## Sequence

sequencediagram.org format:

```
title Cutting a release

participant Maintainer
participant "release/vX" as Branch
participant GitHub
participant "release.yml" as Workflow
participant Gradle

Maintainer->GitHub: check the latest main CI run is green
Maintainer->Branch: git switch -c release/vX origin/main
Maintainer->Branch: bump versionName to X, versionCode + 1; commit; push
Maintainer->GitHub: git tag -a vX; git push origin vX
GitHub->Workflow: push: tags v*
Workflow->Gradle: :app:printVersionName
Gradle-->Workflow: X
Workflow->Workflow: fail unless tag == vX
Workflow->Workflow: decode RELEASE_KEYSTORE_BASE64 to a temp file
Workflow->Gradle: ktlintCheck, test
Workflow->Gradle: assembleRelease (RELEASE_* env)
Gradle-->Workflow: app-release.apk (signed)
Workflow->Workflow: apksigner verify; rename; sha256sum
Workflow->GitHub: gh release create vX --verify-tag [--prerelease] APK .sha256 THIRD_PARTY.md
GitHub-->Maintainer: release page with the files and source archives
```

## Code

The signing config reads the key from the environment and signs only when every value is present
(`app/build.gradle.kts`):

```kotlin
enum class ReleaseSigningEnv(val variable: String) {
    KeystorePath("RELEASE_KEYSTORE_PATH"),
    KeystorePassword("RELEASE_KEYSTORE_PASSWORD"),
    KeyAlias("RELEASE_KEY_ALIAS"),
    KeyPassword("RELEASE_KEY_PASSWORD"),
}

val releaseSigning: Map<ReleaseSigningEnv, String>? =
    ReleaseSigningEnv.entries
        .associateWith { providers.environmentVariable(it.variable).orNull }
        .takeIf { settings -> settings.values.none { it.isNullOrEmpty() } }
        ?.mapValues { (_, value) -> requireNotNull(value) }

android {
    signingConfigs {
        releaseSigning?.let { settings -> create("release") { storeFile = file(settings.getValue(ReleaseSigningEnv.KeystorePath)) /* … */ } }
    }
    buildTypes { release { signingConfig = signingConfigs.findByName("release") } }
}
```

The workflow's tag check (`.github/workflows/release.yml`):

```bash
version_name="$(./gradlew -q :app:printVersionName | tail -n 1)"
[[ "$GITHUB_REF_NAME" == "v$version_name" ]] || exit 1
```

## Cutting a release

1. Check the latest `main` CI run is green: `gh run list --branch main --limit 1`.
2. `git fetch origin && git switch -c release/vX origin/main`.
3. In `app/build.gradle.kts`, set `versionName = "X"` and add one to `versionCode`. Commit and push the branch.
4. `git tag -a vX -m "Release vX" && git push origin vX`, then check `git rev-parse vX^{commit}` equals
   `git rev-parse origin/release/vX`.
5. Watch the run (`gh run watch`) and check the files: `gh release view vX --json assets`.
6. If the run fails after the tag is pushed, leave the tag in place and decide what to do next; don't
   move it.

## Building a signed APK locally

```bash
export RELEASE_KEYSTORE_PATH=~/.android/thorshowdown-release.jks RELEASE_KEY_ALIAS=thorshowdown
export RELEASE_KEYSTORE_PASSWORD=… RELEASE_KEY_PASSWORD=…   # never commit or log these
./gradlew assembleRelease
```

A release-signed app and a debug-signed one can't replace each other on a device: uninstall one before
installing the other (`adb uninstall io.github.jaydenfont.thorshowdown`).

## Tests

- **Build:** the signing config is build logic with no unit tests. A signed `assembleRelease` with the
  real key, checked with `apksigner verify --print-certs`, shows the key's SHA-256.
- **Smoke test:** the signed release APK installs, launches, renders the top screen and loads the
  WebView on the emulator, with no crash or R8 error in logcat.
- **Workflow tests:** all `e2e/qa/scenarios` pass with the new app id; `qaRun` instruments
  `io.github.jaydenfont.thorshowdown.test`.
- **The workflow** is tested by the first release (`v0.1.0-alpha.1`).
