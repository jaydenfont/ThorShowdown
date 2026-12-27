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
| `tools/` | Build tools run by hand (move data generation and the workflow test runner), except `findReleaseNotesStart`, which the release workflow runs. |

## Architecture

The app opens two connections to Showdown as the same user. The native WebSocket makes every move and
drives the bottom screen. A WebView of the Showdown site shows the battle on the top screen and is view
only: injected CSS hides its controls.

This is an overview for new contributors. [architecture.md](context/design/architecture.md) is the source
of truth and links to a design doc per component.

```mermaid
flowchart TB
    subgraph app ["Android app (:app)"]
        Top["TopScreen<br/>WebView, view only"]
        Bottom["BottomScreen<br/>Compose, all input"]
        VM["GameViewModel<br/>one instance, both displays"]
        subgraph repo ["ShowdownRepository (app-scoped)"]
            SM["SessionManager<br/>battles by room"]
            MM["Matchmaker<br/>ladder search"]
            FC["FormatCatalog<br/>formats and pick"]
            TL["TeamLibrary<br/>saved teams"]
        end
        Local["LocalDataSource<br/>Keystore, DataStore"]
        WS["WebSession<br/>sid cookie for the WebView"]
    end
    Client["ShowdownClient<br/>:showdown-client"]
    Teams["TeamImporter<br/>:teams"]
    Server[("Showdown<br/>WebSocket and HTTP")]
    Paste[("pokepast.es")]

    VM -- "topState" --> Top
    VM -- "bottomState" --> Bottom
    Bottom -- "onAction(UserAction)" --> VM
    VM -- "commands" --> repo
    repo -- "StateFlows" --> VM
    repo --> Local
    repo -- "signIn(sid)" --> WS
    WS -. "cookie" .-> Top
    repo <-- "commands out,<br/>ShowdownEvent in" --> Client
    TL --> Teams
    Client <--> Server
    Teams --> Paste
    Top -. "own connection, view only" .-> Server
```

### Login

One login serves both connections. The WebView gets its `sid` cookie before `LoggedIn` is published, so the
top screen is signed in by the time it appears. Without a `sid` the top screen is only a spectator.

```mermaid
sequenceDiagram
    participant UI as UI + GameViewModel
    participant R as Repository
    participant C as ShowdownClient
    participant S as Showdown
    participant W as WebSession

    UI->>R: login(name, password)
    R->>C: connect()
    C->>S: open WebSocket
    S-->>C: |challstr|, |formats|
    R->>C: login(name, password)
    C->>S: POST /api/login (name, password, challstr)
    S-->>C: assertion + sid cookie
    C->>S: |/trn name,0,assertion
    S-->>C: |updateuser| confirms the name
    C-->>R: LoginResult.Success(username, sid)
    R->>R: save the login (password encrypted)
    R->>W: signIn(sid)
    R-->>UI: loginState = LoggedIn
```

### Finding a battle

The server's `|init|battle` creates the session, not the `Matchmaker`. The new `currentRoomId` then switches
both screens. In this diagram and the next, calls and events pass through `ShowdownRepository`, which is left out.

```mermaid
sequenceDiagram
    participant UI as UI + GameViewModel
    participant MM as Matchmaker
    participant SM as SessionManager
    participant C as ShowdownClient
    participant S as Showdown

    UI->>MM: start(format, packedTeam)
    Note over MM: Requested, 10 s timeout
    MM->>C: useTeam(packedTeam), search(format.id)
    C->>S: |/utm, then |/search
    S-->>C: |updatesearch| lists the format
    C-->>MM: UpdateSearch
    Note over MM: Searching
    S-->>C: |init|battle
    C-->>SM: RoomInit(roomId)
    SM-->>UI: new session, currentRoomId
    UI->>S: WebView loads /roomId (own connection)
    S-->>C: |updatesearch| is empty
    C-->>MM: UpdateSearch
    Note over MM: Idle
```

### Playing a turn

The server's `|request|` defines what the player can do. Each choice carries that request's `rqid`, so a late
choice can't apply to a later turn. The session is marked as waiting before anything is sent, so a double tap
sends only once.

```mermaid
sequenceDiagram
    participant B as BottomScreen
    participant VM as GameViewModel
    participant SM as SessionManager
    participant C as ShowdownClient
    participant S as Showdown

    loop until |win| or |tie|
        S-->>C: |request| (JSON with rqid)
        C-->>SM: Request(roomId, request)
        SM-->>VM: SessionsState
        VM-->>B: BattleUiState
        Note over B: TurnDraft: one pick per active slot
        B->>VM: ChooseTurn(actions)
        VM->>SM: chooseTurn(roomId, actions)
        Note over SM: claimChoice: waitingForOpponent = true
        SM->>C: choose(roomId, Actions, rqid)
        C->>S: roomId|/choose move 1 +2, switch 3|rqid
        Note over S: opponent chooses, the turn runs
        S-->>C: |move|, |-damage|, |turn| ...
        C-->>SM: typed events update BattleLog and BattleField
        SM-->>VM: SessionsState
        VM-->>B: BattleUiState
    end
```

### Key abstractions

| Type | Role |
|---|---|
| `ShowdownEvent` | Sealed type for every server message. The repository passes each one to `FormatCatalog`, `Matchmaker` and `SessionManager`, in that order. |
| `BattleSession` | Immutable state of one battle room: latest request, turn, result, log and field. |
| `BattleUiState.from(session)` | Pure mapping from a session to the battle menu. |
| `TurnDraft` | The picks for a turn before it is sent. Held by the composable, not the view model. |
| `Choice` / `SlotChoice` | One action per active slot, so singles and doubles share a code path. |
| `AppContainer` | The network and storage boundary. Workflow tests replace only this. |

### Known gaps

- **Dropped connections aren't recovered** ([#12](https://github.com/jaydenfont/ThorShowdown/issues/12)).
  The app still shows the user as logged in and commands fail; logging out and back in reconnects, but
  clears the local battles.
- **No gamepad input yet** ([#9](https://github.com/jaydenfont/ThorShowdown/issues/9)). The bottom screen is touch only.
- **The top screen depends on Showdown's page structure.** If a site change breaks `battle.css`, the site's own
  move buttons could reappear and send conflicting choices.

### Where to start reading

1. `ThorShowdownApp.kt` and `AppContainer.kt`: how the app is wired together.
2. `ShowdownRepository.kt`, then `SessionManager.kt`: event routing and battle state.
3. `DefaultShowdownClient.kt` and `ProtocolParser.kt`: the connection and the protocol.
4. `GameViewModel.kt`, `BattleUiState.kt`, then `BattleScreen.kt`: from state to screen.

## Third-party material

Libraries, data and code from other projects, with their licenses, are listed in
[THIRD_PARTY.md](THIRD_PARTY.md).
