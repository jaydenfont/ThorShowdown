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
| Checks | The workflow fails unless the tag is `v` + `versionName` (read with `./gradlew :app:printVersionName`) and has one of the forms under Versions. Before building it runs `ktlintCheck` and `test`, like CI. |
| Pre-releases | A tag with a `-` (`v0.1.0-alpha.1`) is published with `--prerelease`. |
| Release files | `ThorShowdown-<tag>.apk`, `ThorShowdown-<tag>.apk.sha256` and `THIRD_PARTY.md`. GitHub adds the source zip and tar.gz to every release by itself. |
| Notes | `--generate-notes --notes-start-tag <previous release>`: GitHub lists the PRs merged since that release. The workflow finds it itself: left to guess, GitHub found no previous release for alpha.2 and alpha.3 and listed every PR since the project began. Why its guess fails is not known. |
| Previous release | For a pre-release, the published release of any kind just before it. For a full release, the last full release, so its notes cover all its pre-releases. Order is semver's (`alpha.9` < `alpha.10` < `beta.1` < `rc.1` < full). Newer releases, drafts, tags that aren't versions and tags whose release was never published don't count; the PRs of an unpublished one are listed in the next release. If there is none, the workflow passes no start tag and logs that. GitHub then guesses, and the notes are expected to cover the whole history, as they did when tried for a `v0.1.0` that doesn't exist yet; check them by hand (step 6 of [Cutting a release](#cutting-a-release)). If finding it fails, the job stops before anything is built or published. |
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
 └──────────────────────────┘               │   published releases ─▶ NOTES_START_TAG       │
                                            │   decode keystore ─▶ RELEASE_KEYSTORE_PATH    │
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
Workflow->GitHub: gh api releases (not drafts)
GitHub-->Workflow: published tags
Workflow->Gradle: :tools:findReleaseNotesStart
Gradle-->Workflow: NOTES_START_TAG (empty if there is no previous release)
Workflow->Workflow: decode RELEASE_KEYSTORE_BASE64 to a temp file
Workflow->Gradle: ktlintCheck, test
Workflow->Gradle: assembleRelease (RELEASE_* env)
Gradle-->Workflow: app-release.apk (signed)
Workflow->Workflow: apksigner verify; rename; sha256sum
Workflow->GitHub: gh release create vX --verify-tag --generate-notes [--notes-start-tag NOTES_START_TAG] [--prerelease] APK .sha256 THIRD_PARTY.md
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

The previous release comes from `PreviousRelease` in `:tools` (`ReleaseVersion` parses and orders the tags):

```kotlin
PreviousRelease.find("v0.1.0-alpha.3", listOf("v0.1.0-alpha.1", "v0.1.0-alpha.2")) // v0.1.0-alpha.2
PreviousRelease.find("v0.1.0", listOf("v0.1.0-alpha.1", "v0.1.0-alpha.2"))         // null: no full release yet
```

To try it without publishing anything:

```bash
gh api --paginate "repos/jaydenfont/ThorShowdown/releases?per_page=100" \
  --jq '.[] | select(.draft | not) | .tag_name' > /tmp/published-tags.txt
./gradlew -q :tools:findReleaseNotesStart -Ptag=v0.1.0-alpha.3 \
  -PpublishedTags=/tmp/published-tags.txt -PenvFile=/tmp/notes-start.env
```

## Cutting a release

1. Check the latest `main` CI run is green: `gh run list --branch main --limit 1`.
2. `git fetch origin && git switch -c release/vX origin/main`.
3. In `app/build.gradle.kts`, set `versionName = "X"` and add one to `versionCode`. Commit and push the branch.
4. `git tag -a vX -m "Release vX" && git push origin vX`, then check `git rev-parse vX^{commit}` equals
   `git rev-parse origin/release/vX`.
5. Watch the run (`gh run watch`) and check the files: `gh release view vX --json assets`.
6. For the first full release, read the notes (`gh release view vX --json body`): they should list every PR since
   the project began. No start tag is passed for it, so GitHub guesses where they start.
7. If the run fails after the tag is pushed, leave the tag in place and decide what to do next; don't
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
- **Release notes:** `PreviousReleaseTest` (which release the notes start from) and `FindReleaseNotesStartTest`
  (what the workflow step writes, and that a failure writes nothing) run with `./gradlew test`, so on every PR.
- **The workflow** itself is only tested by a real release (first `v0.1.0-alpha.1`).
