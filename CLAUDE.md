# ThorShowdown

Pokémon Showdown client for the AYN Thor (dual-screen Android handheld).
Kotlin + Jetpack Compose. Modules:
- `app/`: Android app (UI, ViewModel, Repository, SessionManager).
- `showdown-client/`: pure-Kotlin JVM library for the Showdown protocol
  (see `context/design/showdown_client.md`).
- `teams/`: pure-Kotlin JVM library for importing and packing teams (export text, PokePaste)
  (see `context/design/team_selection.md`).
- `tools/`: JVM build tools, run by hand (not part of the app). `generateMoveData` regenerates
  `moves.json`, `items.json`, `abilities.json` and `types.json` in `app/src/main/assets/data/` from the
  Showdown server repo (MIT).


## Context docs (read first)
- `context/README.md`: index of the context folder and its conventions.
- `context/design/architecture.md`: the design. Source of truth for layers and responsibilities.
- `context/planning/workplan.md`: P0 build order, dependencies, links to GitHub issues.
- `context/research/showdown_api_notes.md`: Showdown protocol (WebSocket framing, login, battle messages).
- `context/design/battle_sequence.txt`: battle flow sequence diagram (sequencediagram.org format).

## Workflow for every task
1. **Read `context/design/architecture.md`** before any design or implementation work.
2. **/grilling**: stress-test the task and its design against the architecture before writing code.
3. **/tdd**: write failing tests first, then make them pass (red → green → refactor).
4. **/implement**: implement the agreed design.
5. **After every change, ask the user whether more QA (workflow) tests are needed** to cover the new or
   changed behavior, before committing or opening a PR. Look first at what `e2e/qa/scenarios/*.md` and the fake
   server transcripts already assert, name the gaps (and what unit tests already cover), and recommend
   extending an existing scenario over adding a new one. Don't add QA tests until the user agrees.

## Architecture guardrails
- **Call out design violations and changes.** If a task, request or code change
  would break or change anything in `context/design/architecture.md`, say so explicitly
  before doing it: what changes, why, and the alternatives. Don't silently deviate.
- **Keep `context/design/architecture.md` up to date.** Any agreed design change is
  reflected there in the same change that implements it. Also update
  `context/design/battle_sequence.txt` if the flow changes, and tick off
  `context/planning/workplan.md` when an issue is done.
- All design docs should contain a sequence diagram and architecture diagram in addition to code snippet examples

## Build and test
- Build: `.\gradlew.bat assembleDebug`
- Install on running emulator/device: `.\gradlew.bat installDebug`
- Unit tests (all modules): `.\gradlew.bat test`
- Client library tests only: `.\gradlew.bat :showdown-client:test`
- Teams library tests only: `.\gradlew.bat :teams:test`
- Live test against the real Showdown server (manual, needs network, never in CI):
  `.\gradlew.bat :showdown-client:liveTest`
- Instrumented tests (Keystore, DataStore; manual, needs the emulator, never in CI). Set
  `ANDROID_SERIAL=emulator-5554` first so they don't run on a plugged-in Thor:
  `.\gradlew.bat :app:connectedDebugAndroidTest`
- Regenerate bundled move, item, ability and type data (manual, needs network): `.\gradlew.bat :tools:generateMoveData`
- Workflow tests (manual, emulator only, never in CI): `.\gradlew.bat :tools:qaRun`
  (one scenario: `-Pscenarios=Login`; the Thor itself: `-Pserial=<serial> -PallowDevice=true`, screens awake and no PIN). Runs `e2e/qa/scenarios/*` against a fake server, captures
  both screens, video and logcat, and writes `qa-runs/<timestamp>/report.html`. Re-render after a
  review: `.\gradlew.bat :tools:qaReport -PrunDir=qa-runs/<timestamp>`.
  The `qa` skill (`.claude/skills/qa`) runs, reviews and publishes a run. Design: `context/design/workflow_tests.md`.
- Lint (whole project, must pass before merging): `.\gradlew.bat ktlintCheck`
  (auto-fix: `.\gradlew.bat ktlintFormat`)
- If Gradle can't find Java, set `JAVA_HOME=C:\Program Files\Android\Android Studio\jbr`.
- CI (`.github/workflows/ci.yml`) runs `ktlintCheck`, `test` and `assembleDebug` on
  every PR and on pushes to `main`.
- Bottom-screen testing on the emulator needs a secondary display
  (Extended Controls → Displays → Add secondary display → Apply changes).

## Releases
- Design and steps: `context/design/release.md`. Semver tags (`v0.1.0-alpha.1`); pushing a `v*` tag runs
  `.github/workflows/release.yml`, which builds the signed APK and creates the GitHub release itself.
- Cut `release/vX` off a green `origin/main`; bump `versionName` (no `v`) and `versionCode` (+1) there, never
  on `main`. The workflow fails if the tag isn't `v` + `versionName`.
- The app id is `io.github.jaydenfont.thorshowdown`; the Kotlin package and `namespace` stay
  `com.example.thorshowdown`. Instrumentation runs as `io.github.jaydenfont.thorshowdown.test`.
- The signing key is never in the repo. Release builds are signed only when `RELEASE_KEYSTORE_PATH`,
  `RELEASE_KEYSTORE_PASSWORD`, `RELEASE_KEY_ALIAS` and `RELEASE_KEY_PASSWORD` are set (GitHub secrets in CI).
  Never print or commit them.
