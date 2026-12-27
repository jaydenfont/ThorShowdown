# ThorShowdown Architecture

A Pokémon Showdown client for the AYN Thor (dual-screen Android handheld).
Status: high-level design plus stub scaffolding in `app/`. Component designs:
- [showdown_client.md](showdown_client.md): the `:showdown-client` protocol library (#1).
- [login.md](login.md): login and saved credentials (#5).
- [session_manager.md](session_manager.md): battle sessions and room commands (#6).
- [battle_start.md](battle_start.md): ladder search and the start of a battle (#10).
- [webview.md](webview.md): the top-screen WebView (#4).
- [battle_menu.md](battle_menu.md): the bottom-screen battle menu (#7).
- [main_menu.md](main_menu.md): the bottom-screen main menu, active rooms and logout (#8).
- [workflow_tests.md](workflow_tests.md): emulator workflow tests, the QA runner and reports (#16).
- [format_picker.md](format_picker.md): the server's format catalogue and the ladder format picker (#30).
- [team_selection.md](team_selection.md): the `:teams` library, importing, saving and choosing teams (#17).
- [team_preview.md](team_preview.md): team preview, picking who to bring and the lead (#27).
- [doubles.md](doubles.md): doubles turns, per-slot choices and target selection (#28).
- [gimmicks.md](gimmicks.md): battle gimmicks (Mega Evolution, Ultra Burst, Terastallization) on one model (#29).
- [type_effectiveness.md](type_effectiveness.md): how effective each move is against the Pokémon on the field (#49).
- [reconnect.md](reconnect.md): getting a dropped connection back and rejoining battles (#12, #21).
- [gamepad.md](gamepad.md): the Thor's buttons on the bottom screen: Back, focus, dialogs (#9).
- [error_handling.md](error_handling.md): server messages, refused choices, storage failures, the diagnostic log and sharing it (#11).
- [release.md](release.md): versions, the signing key and the release workflow; the app id is `io.github.jaydenfont.thorshowdown` (#38).
- [dual_screen.md](dual_screen.md): both screens going to the background and coming back together (Home, Back, recents) (#14).

## Key decision: native client + view-only WebView (option A1)

- **Native client (Repository + SessionManager + ShowdownClient)** owns all
  player actions and battle management: login, searching, choosing moves and
  switches, forfeits, timers.
- **Top screen is a WebView of the Showdown site**, logged in as the same user,
  so it shows exactly what the browser would (own team stats, HP, hidden info,
  tap-to-inspect tooltips). The app does no battle graphics of its own.
- **The WebView never makes choices.** Showdown's move/switch controls are hidden
  with injected CSS. Only the bottom screen sends `/choose` commands.
- Two connections to Showdown as the same user: the native WebSocket (plays) and
  the WebView (watches). Showdown allows one user on multiple connections.

## Architecture diagram

```mermaid
flowchart TB
    subgraph ui ["UI (:app)"]
        MA["MainActivity<br/>(+ Presentation for display 1)"]
        Top["TopScreen (display 0)<br/>hosts WebView"]
        Bottom["BottomScreen (display 1, touch)"]
    end

    VM["GameViewModel<br/>(one, shared)"]

    subgraph data ["Data (:app)"]
        Repo["Repository<br/>(app-scoped)"]
        SM["SessionManager<br/>(BattleSession per room ID)"]
        MM["Matchmaker<br/>(ladder search)"]
        FC["FormatCatalog<br/>(formats + pick)"]
        TL["TeamLibrary<br/>(saved teams + choice)"]
        NB["NoticeBoard + ServerMessages<br/>(messages to read)"]
        DT["DiagnosticsTracker"]
        Local["LocalDataSource<br/>(DataStore / Room)"]
        WS["WebSession<br/>(sid cookie for the WebView)"]
    end

    App["ThorShowdownApp<br/>(composition root, CrashRecorder)"]
    Log[("DiagnosticLog<br/>files/diagnostics")]
    Client["ShowdownClient<br/>(:showdown-client module)"]
    Teams["TeamImporter + PackedTeam<br/>(:teams module)"]
    Server[("Showdown servers<br/>WebSocket + /api/login")]
    Paste[("pokepast.es<br/>/id/json")]

    MA --> Top
    MA --> Bottom
    Top -- "observes topState (roomId)" --> VM
    Bottom -- "observes bottomState, onAction" --> VM
    VM -- "calls" --> Repo
    Repo -- owns --> SM
    Repo -- owns --> MM
    Repo -- owns --> FC
    FC -- "recent picks" --> Local
    Repo -- owns --> TL
    TL -- "saved teams" --> Local
    TL -- "import, pack" --> Teams
    Teams -- "PasteFetcher (OkHttp)" --> Paste
    Repo --> Local
    Local -- "failures, resets" --> Repo
    Repo -- owns --> NB
    Repo -- owns --> DT
    DT -- "typed events" --> Log
    App -- "app start, crashes" --> Log
    VM -- "log file to share" --> MA
    Repo -- "signIn(sid)" --> WS
    WS -. "CookieManager" .-> Top
    Repo -- "collects events, sends commands" --> Client
    Client <-- "WebSocket frames, login POST" --> Server
    Top -. "WebView: own site connection, view only" .-> Server
```

The original whiteboard draft is kept for reference:
![Whiteboard architecture draft](images/app_architecture.png)

Dependencies point one way: UI → ViewModel → Repository → data sources / client.
Nothing references anything above it; data flows back as observable state
(`StateFlow` / `Flow`). The WebView is the one exception that talks to Showdown
directly, and it only displays.

## Battle sequence diagram

Source for sequencediagram.org: [battle_sequence.txt](battle_sequence.txt).

```mermaid
sequenceDiagram
    participant B as BottomScreen
    participant VM as GameViewModel
    participant R as Repository
    participant MM as Matchmaker
    participant SM as SessionManager
    participant C as ShowdownClient
    participant S as Showdown Server
    participant W as TopScreen (WebView)

    Note over C,S: App start: open WebSocket and log in
    C->>S: connect WebSocket
    S-->>C: |challstr|
    C->>S: POST /api/login (name, pass, challstr)
    S-->>C: assertion
    C->>S: |/trn username,0,assertion
    S-->>C: |updateuser|username|1|...
    C-->>R: LoginResult.Success(username, sid)
    R->>W: WebSession.signIn(sid) (cookie), then LoggedIn

    S-->>C: |formats| (on connect)
    C-->>R: Formats(list): FormatCatalog picks the saved format or Random Battle
    B->>VM: onAction(FindBattle)
    VM->>R: startSearch() (only when logged in)
    R->>R: packed team for the format (none for preset-team formats, #17)
    R->>MM: start(selected format, packedTeam): Requested, 10 s timeout
    MM->>C: useTeam(packedTeam or null), search(format.id)
    C->>S: |/utm <packed> or null, |/search format
    S-->>C: |updatesearch| searching = [format]
    R->>MM: handle(UpdateSearch): Searching
    Note over S: matchmaking (async)
    S-->>C: >roomId |init|battle
    C-->>R: RoomInit(roomId)
    R->>SM: handle(RoomInit): new session, now current
    S-->>C: |updatesearch| searching = []
    R->>MM: handle(UpdateSearch): Idle
    SM-->>VM: currentRoomId
    VM-->>W: show room (roomId)
    W->>S: own connection: open battle room (view only)
    Note over W: inject battle.js + battle.css

    loop each turn
        S-->>C: |request| {active, moves, switches, rqid}
        C-->>R: Request(roomId, ...)
        R->>SM: handle(Request)
        SM-->>VM: battleState
        VM-->>B: bottomState (a slot per active Pokémon, moves with targets and effectiveness)
        Note over B: TurnDraft: one pick per slot (doubles: target picker, Back)
        B->>VM: onAction(ChooseTurn([Move(1, +2), Switch(3)]))
        VM->>R: chooseTurn(roomId, actions)
        R->>SM: chooseTurn(roomId, actions)
        SM->>C: choose(roomId, Actions(actions), rqid)
        C->>S: roomId|/choose move 1 +2, switch 3|rqid
        Note over S: waits for opponent, runs the turn
        S-->>C: turn events (|move|, |-damage|, |turn|)
        C-->>R: typed events (MoveUsed, Damaged, Turn)
        R->>SM: handle(events): appended to the session's BattleLog; who is where and their types update its BattleField
        S-->>W: same turn events (animates)
        opt the server refuses the choice (#11)
            S-->>C: |error|[Unavailable choice] ...
            C-->>R: BattleError(roomId, message)
            R->>SM: handle(BattleError): reason kept, choosing reopened (a refused undo: waiting again)
            S-->>C: |request| {..., update: true}
            R->>SM: handle(Request): corrected moves, reason kept
            SM-->>B: reason under the header (via the ViewModel)
        end
        opt the server sends a message (#11)
            S-->>C: |popup| or |pm| from or to ~
            R->>MM: handle(event): false, no search ended
            R->>R: ServerMessages: readable text to the NoticeBoard
            R-->>B: banner until dismissed (via the ViewModel)
        end
    end

    S-->>C: |win| username
    C-->>R: Win(roomId, username)
    R->>SM: handle(Win): result set, session kept
    SM-->>VM: battleState (result)
    B->>VM: onAction(LeaveRoom)
    VM->>R: leave(roomId)
    R->>SM: leave(roomId)
    SM->>C: leave(roomId) (forfeits first if unfinished)
    S-->>C: |deinit|
    C-->>R: RoomDeinit(roomId)
    R->>SM: handle(RoomDeinit): session removed
    SM-->>VM: currentRoomId = next session or null
    VM-->>W: show that room, or the idle view
```

## Layers

### MainActivity (app entry point)
- Owns the top display (display 0) via `setContent { TopScreen(...) }`.
- Finds the bottom display (`DisplayManager`, first non-default display) and
  shows it as a `Presentation` running `BottomScreen(...)`. The bottom screen never opens dialog
  windows (they would land on the top display, and a presentation's context refuses them); its dialogs
  (forfeit, move details) are `InlineDialog`s drawn inside its own layout. The window shrinks while the
  keyboard is open, so screens and dialogs with text fields scroll (#11, [dual_screen.md](dual_screen.md)).
- Both screens are one app (#14): `BottomScreenLifecycle` observes the activity's lifecycle and shows the
  bottom screen on `onStart`, hides it on `onStop` (Home, Back, recents) and dismisses it on `onDestroy`.
  Hiding keeps the window, so the bottom screen comes back as it was. Back on the bottom screen goes to the
  activity's `onBackPressedDispatcher`, so it does what Back on the top screen does: closes what's open,
  else nothing (#9). Home while the bottom
  screen has focus goes to the bottom display's own home, which the app can't see. Details: [dual_screen.md](dual_screen.md).
- Creates the single `GameViewModel` shared by both screens.
- Gamepad input (#9) needs no mapping: Android's default keymap turns A into select and B into Back,
  and Compose moves focus with the D-pad. Back on the bottom screen goes to the `OnBackPressedDispatcher`
  (`BackKeys` in `PresentationBottomScreen`), where a no-op root callback makes Back do nothing when
  nothing is open. Screens with dialogs make them modal for focus (`DialogHost.behindDialogs`), and
  `BlocksInput` turns off focus and Back under the reconnect banner. Keys go to the screen touched last
  (#53). See [gamepad.md](gamepad.md).
- Opens Android's share sheet for each file in `GameViewModel.logsToShare` while started (#11): a `FileProvider`
  URI with read permission for that one file. See [error_handling.md](error_handling.md).
- Keeps no game logic of its own.

### TopScreen + WebView (display 0)
- Hosts one `BattleWebView` (`AndroidView { WebView }`) of the Showdown web client, created
  once logged in and kept; it loads `play.pokemonshowdown.com/<roomId>` for `topState.battleRoomId`
  (the current room) and `about:blank` when idle, with a native status line on top.
- Logged in as the same user via the `sid` cookie (see WebSession below), so it renders
  the battle with our side's hidden info.
- On every page load it injects `assets/webview/battle.js` + `battle.css`: hides the header,
  controls, chat, log, ads and popups, and scales the battle to fill the screen.
  It runs at document start (`androidx.webkit`), before Showdown's own scripts.
  Long-press a Pokémon for its stats tooltip.
- Navigation is locked to `https://play.pokemonshowdown.com` (`ShowdownUrls.isAllowed`).
- Details: [webview.md](webview.md); spike findings: [webview_spike.md](../research/webview_spike.md).

### BottomScreen (display 1, touch and buttons)
- Works with the buttons as well as touch (#9): every control shows a focus ring when focused, B does
  what the on-screen Back does, inline dialogs hold focus, and the reconnect overlay blocks the buttons
  too. See [gamepad.md](gamepad.md).
- Stateless composable: move buttons (name, type, power, PP), switch menu, forfeit, timer, and a Log panel (opened from the header).
- Built entirely from `|request|` data held in the SessionManager (plus the `BattleField` to name targets and judge moves).
- **Type effectiveness (#49):** move tiles and targets show how effective a move is (`2× super effective`; `Left 2× · Right ½×` in
  doubles), by type only, from the `BattleField`, the session's generation and the `TypeDex`. See [type_effectiveness.md](type_effectiveness.md).
- **Short of height (#49):** the battle menu scrolls between its header (with the countdown) and its footer, so moves and targets stay readable. See [battle_menu.md](battle_menu.md#layout).
- **Doubles (#28):** one slot per active Pokémon (`BattleUiState.slots`). The only screen-held battle state is
  the turn being put together (`TurnDraft`: a pick per slot, Back, each gimmick once per turn, Pass only on a short bench); a
  move that needs a target opens a target picker, and the last slot's pick sends the turn. See [doubles.md](doubles.md).
- **Gimmicks (#29):** Mega Evolution, Ultra Burst and Terastallization share one model (`Gimmick`,
  `GimmickOption`, `SlotChoice.Move.gimmick`) and one row of chips, one picked at a time. See [gimmicks.md](gimmicks.md).
- Reports user actions via `onAction(UserAction)`. Never talks to the WebView.
- **Notices (#11):** `NoticeBanner` shows a server message or storage problem on top of any screen, login included,
  until it's dismissed. It sits outside `BlocksInput`, so it can be dismissed while reconnecting. "Share log" is in
  the main menu and on the login screen. See [error_handling.md](error_handling.md).
- **Main menu (#8):** once logged in and not in a battle it shows the main menu: "Format: <name>" (opens the
  format picker, #30), "Team: <name>" for formats without preset teams (opens the team picker, #17), Start
  battle, Active rooms, Teams, Share log, Log out. A Menu button in the battle header gets back to it without leaving
  the battle. See [main_menu.md](main_menu.md), [format_picker.md](format_picker.md) and [team_selection.md](team_selection.md).
- **Teams (#17):** the saved teams; import one (export text or a pokepast.es link, for a chosen format), read
  it, delete it. No editing.

### GameViewModel (one, shared)
- Single source of UI truth for both displays, so they can't drift apart.
- Maps repository state to per-screen UI state: `topState` (room to show),
  `bottomState` (available choices, waiting status).
- Turns user actions (find battle, choose move, switch, forfeit) into repository calls.
- Survives configuration changes, but not process death. Anything that must
  survive belongs in the Repository / LocalDataSource.

### Composition root: ThorShowdownApp + AppContainer (#16)
- `AppContainer` holds what the network and the device provide: `Transport`, `LoginApi`,
  `CredentialStore`, `FormatPreferences`, `TeamStore`, `PasteFetcher`, `WebSession`. `DefaultAppContainer`
  is the real one (OkHttp, Keystore + DataStore, DataStore, DataStore, OkHttp, CookieManager).
- `ThorShowdownApp` builds the client and Repository from the container chosen by `AppGraph`:
  the default, unless a workflow test called `installContainer(...)` before first use.
  Installing after the repository exists throws.
- `ThorShowdownApp.onCreate` creates the `DiagnosticLog`, installs `CrashRecorder`, records the start and, in
  debuggable builds only, installs `ProtocolTrace` (#11). The log isn't in the container: crashes are recorded before one is chosen.
- Everything above the container is real in workflow tests. First step towards Hilt.

### Repository (app-scoped singleton)
- Lives for the whole app, not one screen, so the native connection isn't tied
  to the Activity lifecycle. Created in `ThorShowdownApp` from the `AppContainer` (later: Hilt).
- Collects `ShowdownClient.events` and routes them to the SessionManager by room ID.
- Coordinates login between `ShowdownClient` and `LocalDataSource` and exposes
  `loginState`. Connects (idempotently) at the start of each login. See [login.md](login.md).
- Exposes `StateFlow`s (`loginState`, `reconnect`, `formats`, `teams`, `searchState`, `sessions`); offers suspend functions
  for commands (`selectFormat`, `importTeam`, `chooseTeam`, `deleteTeam`, `startSearch`, `cancelSearch`,
  `chooseTurn`, `chooseTeamOrder`, `forfeit`, `leave`, `logout`).
- Sends login to the ShowdownClient itself; search commands (`useTeam`, `search`,
  `cancelSearch`) go through the Matchmaker (#10), room commands (`choose`, `forfeit`,
  `leave`) through the SessionManager (#6). `startSearch` is ignored unless logged in.
- Collects `client.events` from `init`, subscribed before any `connect()`, and hands each
  event to the DiagnosticsTracker, the FormatCatalog, the Matchmaker, ServerMessages and the SessionManager, in that order.
- **Notices and the log (#11):** owns the `NoticeBoard` (`notices`, `dismissNotice(id)`), filled by `ServerMessages`
  (server popups and system messages that didn't end a search) and by storage failures from `LocalDataSource`;
  and the `DiagnosticsTracker`, which writes typed events without private text to the `DiagnosticLog`.
  `exportLog()` prepares a copy to share. See [error_handling.md](error_handling.md).
- After a successful login it calls `WebSession.signIn(sid)` **before** publishing `LoggedIn`,
  so the top screen is signed in by the time it appears (#4).
- **Reconnect (#12, #21):** a drop (`Disconnected` with `closedByClient = false`) while logged in starts its
  `Reconnector`: attempts at 1, 2, 4, 8 s, then every 10 s, each one connecting, logging in again with the saved
  login, signing the WebView in again and rejoining every battle (`RoomRejoiner`). The login stays `LoggedIn`;
  `reconnect: StateFlow<ReconnectState>` says it's reconnecting. A refused password or taken name gives up and logs
  out. Every `|updatesearch|` also joins the `games` the app has no session for, which brings a battle back after
  the app restarts. See [reconnect.md](reconnect.md).

### WebSession (data-layer port)
- `signIn(sid)` hands the native login's `sid` cookie to the WebView. `CookieManagerWebSession`
  sets it on `.pokemonshowdown.com` (Secure) and flushes; `CookieManager` persists it.
- The `sid` never enters UI state. `signOut()` expires the cookie on logout (#8).

### FormatCatalog (owned by Repository, #30)
- Keeps the server's `|formats|` catalogue (searchable formats only, server order) and the user's
  pick: `StateFlow<FormatsState>` (`formats`, `selected`, `recent`). Null until the catalogue arrives;
  kept across disconnects.
- The pick is the most recent playable one still catalogued, else Random Battle. The last 3 picks
  are saved through `LocalDataSource`.
- `FormatInfo.support()` says whether the app can play a format: `Playable` (singles and doubles) or
  `Unsupported` (triples, multi, free-for-all; guessed from the name and section). Only playable formats
  can be picked; formats without preset teams are playable since #17, doubles since #28.
  Details: [format_picker.md](format_picker.md), [doubles.md](doubles.md).

### TeamLibrary (owned by Repository, #17)
- Keeps the saved teams (one ladder format each, newest first) and the team chosen per format:
  `StateFlow<SavedTeams>`. Without a choice a format uses its newest team; importing a team chooses it.
- Imports through `TeamImporter` (`:teams`), saves through `LocalDataSource` (one change at a time), and packs
  the chosen team for a search (`packedTeamFor(formatId)`). The Repository refuses imports for formats that
  aren't catalogued or give teams out. Details: [team_selection.md](team_selection.md).

### Matchmaker (owned by Repository)
- Runs ladder searches for the picked `FormatInfo` with the packed team the Repository gives it (null for a
  preset-team format): `|/utm <packed or null>` then `|/search`, and `|/cancelsearch`. Looks up formats named in `|updatesearch|` through the FormatCatalog.
- Exposes `StateFlow<SearchState>`: `Idle(error)`, `Requested` (sent), `Searching`
  (confirmed). The server's `|updatesearch|` is the source of truth; `Disconnected` → `Idle`.
- While `Requested`, a `|popup|` or a PM from or to `~` is a refusal; no reply in 10 s is
  `NoResponse`; a failed send is `SendFailed`. While `Searching`, a `|popup|` ends the
  search as `Interrupted` (the server can drop it without an `|updatesearch|`). `handle` says whether the event ended a search; if not, the
  message goes to the NoticeBoard (#11), so the Matchmaker isn't the only reader of popups. Details: [battle_start.md](battle_start.md).
- A match needs nothing from it: the server's `|init|battle` starts the session (#6).

### SessionManager (owned by Repository)
- Holds one `BattleSession` per active room ID (Showdown allows several at once).
- Each session tracks: latest `|request|` (active Pokémon, moves, switches, rqid),
  turn number, whether we're waiting on the opponent, the result, and a `BattleLog`
  (typed entries by turn, fed by the client's typed battle lines; see [battle_menu.md](battle_menu.md)),
  the `TeamPreview` (both sides' previewed Pokémon from `|poke|`, reset by `|clearpoke|`, and the
  `|teampreview|N` count; see [team_preview.md](team_preview.md)), and the `BattleField` (who is in
  each active position, from `|switch|`, `|drag|` and `|faint|`, to name targets in doubles; it also
  follows Ally Switch (`|swap|`), form changes, Illusion ending (`|replace|`) and Commander (#37); see
  [doubles.md](doubles.md)). The field also tracks each active Pokémon's types (Tera, type changes, Transform), and the session
  keeps the battle's generation (`|gen|`) and whether the Inverse rule is on (#49); see [type_effectiveness.md](type_effectiveness.md).
- Exposes one `StateFlow<SessionsState>`: the sessions plus `currentRoomId`.
- Creates sessions on `RoomInit(battle)` (the new one becomes current), updates them on
  `Request`, `Turn`, `|error|` and `Win` / `Tie` (the result is kept for display), and
  removes them on `|deinit|`. A failed rejoin (`|noinit|`) ends the battle as `Expired` ("timed out and ended
  while you were disconnected"); leaving it removes it without a command. A `RoomInit` for a room it already has is a rejoin:
  the server replays the room, so the session is rebuilt from scratch and the current room stays current (#12);
  `|sentchoice|` marks the turn as already chosen.
- Sends room commands, filling in the latest `rqid`. A turn is one `Choice.Actions` with an action per
  active slot (`move 1 +2, switch 3`), so singles and doubles share the path. `leave` forfeits an unfinished
  battle first; `selectRoom` switches rooms without leaving.
- **Refused choices (#11):** `[Invalid choice]` and `[Unavailable choice]` reopen the choice; a refused undo goes back
  to waiting; any other room error only shows its text. The reason stays through a corrected request (`update`).
- Holds room IDs and state only, never the WebView. Details: [session_manager.md](session_manager.md).

### Dex (data, #7)
- Bundled item and ability display names (`assets/data/items.json`, `abilities.json`: ID → name, `ItemDex` / `AbilityDex`, loaded by `AssetNameDex`), generated by the same tool. The party view shows names, with the raw ID as a fallback.
- `MoveDex`: bundled move data (`assets/data/moves.json`: name, type, category, power, accuracy, priority,
  description, and from #49 the flags `typeVaries`, `fixedDamage`, `oneHitKo` and `sound`), generated by the
  `:tools` module from the MIT Showdown server repo and loaded once in the background by `AssetMoveDex`. The ViewModel uses it for move descriptions and names.
- `TypeDex` (#49): bundled types (`assets/data/types.json`: species' types, and each generation's type chart and differences),
  written by the same tool and loaded once by `AssetTypeDex`. `EffectivenessCalculator` works out a move's effectiveness from it.

### ShowdownClient (`:showdown-client` module)
- Standalone pure-Kotlin JVM library; no Android or app dependencies.
  Full design: [showdown_client.md](showdown_client.md).
- Owns the persistent WebSocket **and** the login HTTP exchange
  (challstr → `/api/login` → `/trn`).
- Exposes a hot `SharedFlow<ShowdownEvent>` of typed events, including the battle lines the log needs
  (`MoveUsed`, `Damaged`, `Switched`, ...); other lines are kept as
  `Unparsed` and typed commands that always send `room|cmd`.
- Does not reconnect on its own, store credentials (#5) or hold battle state (#6). It pings every 10 s so a dead
  socket is noticed, and `Disconnected.closedByClient` tells a drop from its own `disconnect()`; the Repository
  reconnects (#12, [reconnect.md](reconnect.md)).

### Teams library (`:teams` module, #17)
- Standalone pure-Kotlin JVM library, reusable outside the app: no Android or app dependencies.
- `TeamInputSelector` says once what an input is (`TeamInputType.ExportText` or `PokePaste`); `TeamImporter`
  gets the raw text for that type (the input, or the paste fetched by a `PasteFetcher`) and hands it to the
  `TeamParser` registered for that type. Parsers only parse strings; fetching is separate (`OkHttpPasteFetcher`).
- `ExportTextParser` and `PackedTeam` are ports of Showdown's `Teams.import` and `Teams.pack` (server repo,
  MIT; notice in `THIRD_PARTY.md`). The server checks legality. Details: [team_selection.md](team_selection.md).

### LocalDataSource
- **Credentials (#5):** username plus the password encrypted with an Android Keystore
  AES-256-GCM key, in DataStore Preferences, behind a `CredentialStore` interface.
  Showdown needs a fresh password login (challstr → assertion) on every connect.
  The `sid` cookie is not stored yet. Details in [login.md](login.md).
- **Recent formats (#30):** the last 3 picked format IDs in DataStore (`formats` file), behind a
  `FormatPreferences` interface.
- **Teams (#17):** the saved teams and the team chosen per format, as one JSON value in DataStore (`teams`
  file), behind a `TeamStore` interface. Changed from Room: a handful of teams needs no database, and teams
  are only sent to the server when a search starts.
- **Failures (#11):** the stores throw only `IOException`; `LocalDataSource` catches it, carries on as if nothing were
  saved (or keeps the change in memory), and reports it on `failures`. A damaged file is replaced with an empty one
  and reported through `StorageResets`. See [error_handling.md](error_handling.md).
- **Settings, battle logs:** Room (typed SQLite) for structured data,
  DataStore for small key/value settings.

## Code examples

### Layer interfaces

```kotlin
/** UI → ViewModel: everything the user can do. */
sealed interface UserAction {
    data class LogIn(val username: String, val password: String) : UserAction
    data object ContinueAsSaved : UserAction
    data object UseDifferentAccount : UserAction
    data class SelectFormat(val formatId: String) : UserAction
    data object FindBattle : UserAction  // searches the picked format, with its team when it takes one
    data class ChooseTeam(val teamId: String) : UserAction
    data object OpenTeams : UserAction
    data object OpenTeamImport : UserAction
    data class SelectImportFormat(val formatId: String) : UserAction
    data class ImportTeam(val input: String) : UserAction  // export text or a pokepast.es link
    data object CloseTeamImport : UserAction
    data class DeleteTeam(val teamId: String) : UserAction
    data object CancelSearch : UserAction
    data class LeaveBattle(val roomId: String) : UserAction
    data class ChooseTurn(val actions: List<SlotChoice>) : UserAction  // one per active slot, left to right
    data class ChooseTeamOrder(val slots: List<Int>) : UserAction  // team preview; the first one leads
    data object Forfeit : UserAction
    data object OpenMenu : UserAction
    data object OpenActiveRooms : UserAction
    data class ShowRoom(val roomId: String) : UserAction
    data object Back : UserAction
    data object ShareLog : UserAction  // the file arrives on logsToShare
    data class DismissNotice(val id: Long) : UserAction
    data object LogOut : UserAction
}

/** SessionManager → ViewModel: state of one battle room. */
data class BattleSession(
    val roomId: String,
    val request: BattleRequest?,   // latest |request|, null before the first one
    val turn: Int,
    val waitingForOpponent: Boolean,
    val result: BattleResult?,     // set on |win| / |tie|
    val field: BattleField,        // who is in each active position (#28), who is commanding (#37), and their types (#49)
    val generation: Int?,          // from |gen|, null before it (#49)
    val inverse: Boolean,          // the Inverse rule is on (#49)
    val preview: TeamPreview,      // |poke| per side and the |teampreview| count
    val undo: UndoState,           // None, Sent or Refused (#11)
    val serverWarning: String?,    // the last |bigerror|, until the next request
)
```

### Repository wiring (app-scoped)

```kotlin
class ThorShowdownApp : Application() {
    private val storageResets = StorageResets()  // damaged files: marked by the stores, reported by LocalDataSource
    private val diagnosticLog by lazy { FileDiagnosticLog(filesDir.resolve("diagnostics"), cacheDir.resolve("shared-log"), logHeader()) }
    private val graph = AppGraph { DefaultAppContainer(this, config, storageResets) }

    val repository by lazy {
        val container = graph.container
        val client = DefaultShowdownClient(config, container.transport, container.loginApi, applicationScope)
        val local = LocalDataSource(container.credentialStore, container.formatPreferences, container.teamStore, storageResets)
        ShowdownRepository(
            client, local, container.webSession, TeamImporter.create(container.pasteFetcher), applicationScope,
            diagnostics = diagnosticLog,
        )
    }

    override fun onCreate() {
        super.onCreate()
        CrashRecorder.install(diagnosticLog)
        diagnosticLog.record(DiagnosticEvent.AppStarted)
        if (isDebuggable()) ProtocolTrace.install()
    }

    /** Workflow tests only; before first use. */
    fun installContainer(container: AppContainer) = graph.install(container)
}
```

### ViewModel turning actions into repository calls

```kotlin
fun onAction(action: UserAction) {
    viewModelScope.launch {
        when (action) {
            is UserAction.SelectFormat -> repository.selectFormat(action.formatId)
            UserAction.FindBattle -> repository.startSearch()
            UserAction.CancelSearch -> repository.cancelSearch()
            is UserAction.LeaveBattle -> repository.leave(action.roomId)
            is UserAction.ChooseTurn -> repository.chooseTurn(currentRoomId, action.actions)
            is UserAction.ChooseTeamOrder -> repository.chooseTeamOrder(currentRoomId, action.slots)
            UserAction.Forfeit -> repository.forfeit(currentRoomId)
            UserAction.ShareLog -> repository.exportLog()?.let(exportedLogs::trySend)
            is UserAction.DismissNotice -> repository.dismissNotice(action.id)
        }
    }
}
```

## Diagram changes from the whiteboard draft
1. **Showdown ↔ client is a stream, not request → result.** Outgoing arrows are
   "commands" and incoming are "pushed messages". Results don't line up
   one-to-one with requests.
2. **"Showdown Data Source" is now the `ShowdownClient` module**, which also owns
   the login HTTP exchange.
3. **Local store holds an encrypted password, not plain credentials.**
   DataStore + Keystore for that; Room on top of SQLite for everything else.
4. **Add SessionManager** under the Repository, and **the WebView** inside the
   top UI with its own (view-only) arrow to Showdown.

## Risks
- **Site changes:** the injected CSS that hides controls depends on Showdown's page
  structure and may break when they update the site.
- **Double input:** if the CSS fails, the WebView's own move buttons reappear and
  could send a conflicting choice (or undo the native one) before the turn runs.
  Verify how the server handles a second `/choose` for the same request.
- **Two logins:** both connections must be the same account, or the WebView only
  sees spectator info.

## Open questions
- Resolved in #9: gamepad mapping. None is needed; the default keymap and Compose focus drive the app, see [gamepad.md](gamepad.md).
- Resolved in #12/#21: reconnect strategy, see [reconnect.md](reconnect.md).
