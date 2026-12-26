# Session Manager

Design for [#6 Implement Showdown Session Manager](https://github.com/jaydenfont/ThorShowdown/issues/6).
Where it fits: [architecture.md](architecture.md). Events and commands: [showdown_client.md](showdown_client.md).

## Purpose

Tracks every battle room the user is in, one `BattleSession` per room ID, and sends the
commands that belong to a room (`/choose`, `/forfeit`, `/leave`). It knows which room
is current, so the top screen (#4) and bottom screen (#7) always show the same battle.

## Decisions

| Topic | Decision |
|---|---|
| Who sends what | **SessionManager:** room commands `choose`, `forfeit`, `leave`. It fills in the latest `rqid`. **Repository:** global commands (login, `useTeam`, `search`). |
| Event flow | The Repository collects `client.events` from `init` (started `UNDISPATCHED` on the app scope, so it's subscribed before any `connect()`) and calls `sessionManager.handle(event)`. `handle` is a plain synchronous state update. |
| Created | On `RoomInit(BATTLE)`. Chat rooms are ignored. The new session **becomes current**. A `RoomInit` for a room that already has a session is a rejoin after a reconnect (#12): the session is replaced by a fresh one (`rejoins` + 1) and the current room stays current. See [reconnect.md](reconnect.md). |
| Updated | `Title` → title. `Request` → request, `waitingForOpponent = request.wait`, `undo = None`, clears `serverWarning`, and clears `lastError` unless it's a correction (`request.update`). `Turn` → turn. `BattleError` and `BigError` → see Errors. `Win`/`Tie` → `result`. Battle lines (`Switched`, `MoveUsed`, `Damaged`, ...) and `Turn` → `log` (see Battle log). Events for unknown rooms are logged and ignored. |
| Errors (#11) | By `BattleError.kind`: `InvalidChoice` and `UnavailableChoice` set `lastError` and `waitingForOpponent = false`, so the player can choose again. `UndoRefused` sets `lastError`, and if the undo is still pending (`undo == Sent`) also `waitingForOpponent = true` and `undo = Refused`: the first choice stands until the next request. `Other` only sets `lastError`. `BigError` sets `serverWarning`. Both texts are cut to 2,000 characters. Every error is logged at `WARNING`. The full table is in [error_handling.md](error_handling.md). |
| Undo (#11) | `undo()` sets `undo = Sent` and `waitingForOpponent = false` in one update **before** sending, so an answer can't arrive first. A failed send puts both back, unless something changed `undo` meanwhile. Sending a new choice doesn't change `undo`. |
| Battle log (#7) | Each session holds a `BattleLog` (typed entries grouped by turn; turn 0 is the opening). `BattleLog.handle(event)` returns the next log and ignores events that aren't part of the story (including weather upkeep reminders). The log has no cap: a session is dropped on `RoomDeinit`. A rejoin replays the room from `\|init\|`, so the log is rebuilt from the replay with the rest of the session, not appended to (#12). Our own choices (including undo) never touch the log; only server lines do. |
| Finished battles | Keep their session (with `result`) so the result can be shown. They go away only when the player leaves. |
| Expired (#12) | `RoomJoinFailed` for a known room means the battle timed out and ended on the server while we were disconnected. The session is kept with `result = Expired` and `waitingForOpponent = false`, so the battle screen says so and offers Leave. |
| Removed | On `RoomDeinit`. An `Expired` battle has no room left to send `\|deinit\|`, so `leave` removes it straight away. |
| Leaving | `leave(roomId)`: an unfinished battle is **forfeited first**, then `/leave`. A finished one just leaves. An `Expired` one is removed without sending anything. |
| Switching | `selectRoom(roomId)` only changes which room is current. It **never** leaves or forfeits. Unknown room IDs are logged and ignored. |
| Fallback | When the current room is removed, the most recently created remaining session becomes current, or null if none. |
| Choice guard | `chooseMove` / `switchTo` send only when the session has a request awaiting a choice (not `wait`, not already chosen). Otherwise logged and ignored. Move legality is left to the server and #7's UI. `forfeit` / `leave` always send. |
| Send failures | Client `IOException` / `NotConnectedException` are caught, logged and shown as `lastError`; the session isn't marked as waiting. While reconnecting, the bottom screen takes no input, so this is rare (#12). |
| Rejoined choice (#12) | `SentChoice` (`\|sentchoice\|`, sent after a rejoin's request when we'd already chosen) sets `waitingForOpponent`, so Undo is offered. |
| Timer (#7) | `startTimer(roomId)` sends `/timer on`. Any `Inactive` sets `timerOn`; a `Time left: N sec this turn | M sec total` message (parsed by `TimeLeft.parse` in `:showdown-client`) replaces `timeLeft`, other timer messages (announcements, opponent warnings) leave it. `InactiveOff` clears both. The server decides; the button doesn't flip state. |
| Result | `Won` / `Lost` / `Tied`, or `Expired` when a rejoin found the room gone (#12). "Us" is `request.side.name`, compared as a Showdown ID. |
| WebView | Only room IDs and session state are exposed; the WebView object is never held here (#4 observes `currentRoomId`). |
| State | One `StateFlow<SessionsState>` holding both the sessions and `currentRoomId`, so they can never be seen out of step. Updates use atomic `update {}`. |
| Out of scope | ViewModel/UI (#7, #4, #10), the log panel and its wording (#7, `BattleLogUi`), reconnect itself (the Repository's `Reconnector` and `RoomRejoiner`, #12): `Disconnected` leaves sessions alone. |

## Architecture

```mermaid
flowchart TB
    VM["GameViewModel<br/>(#7 / #4 consume)"]

    subgraph data ["Data (:app)"]
        Repo["ShowdownRepository<br/>collects client.events<br/>global commands"]
        SM["SessionManager<br/>state: StateFlow&lt;SessionsState&gt;<br/>room commands"]
        BS["BattleSession<br/>(one per roomId)"]
    end

    Client["ShowdownClient"]
    Server[("Showdown")]

    VM -- "chooseMove / switchTo / forfeit / leave / selectRoom" --> Repo
    VM -. "observes sessions, currentRoomId" .-> SM
    Repo -- "handle(event)" --> SM
    Repo -- "room commands (delegates)" --> SM
    SM -- holds --> BS
    SM -- "choose / forfeit / leave" --> Client
    Repo -- "events, login, search" --> Client
    Client <--> Server
```

## Sequences

### A battle from start to leaving

```mermaid
sequenceDiagram
    participant R as Repository
    participant SM as SessionManager
    participant C as ShowdownClient
    participant S as Showdown

    S-->>C: >battle-1 |init|battle |title|Alice vs. Bob
    C-->>R: RoomInit(battle-1), Title
    R->>SM: handle(RoomInit), handle(Title)
    Note over SM: new session, current = battle-1
    S-->>C: |request| {..., rqid: 3}
    C-->>R: Request
    R->>SM: handle(Request)
    R->>SM: chooseMove(battle-1, 1, tera = false)
    SM->>C: choose(battle-1, Move(1), rqid = 3)
    Note over SM: waitingForOpponent = true
    S-->>C: |turn|2, |request| {rqid: 4}
    R->>SM: handle(Turn), handle(Request)
    S-->>C: |win|Alice
    R->>SM: handle(Win)
    Note over SM: result = Won (session kept)
    R->>SM: leave(battle-1)
    SM->>C: leave(battle-1)
    S-->>C: >battle-1 |deinit|
    R->>SM: handle(RoomDeinit)
    Note over SM: removed, current = fallback or null
```

### Leaving an unfinished battle, and switching rooms

```mermaid
sequenceDiagram
    participant R as Repository
    participant SM as SessionManager
    participant C as ShowdownClient

    Note over SM: sessions battle-1, battle-2 (current)
    R->>SM: selectRoom(battle-1)
    Note over SM: current = battle-1, nothing sent
    R->>SM: leave(battle-2)
    SM->>C: forfeit(battle-2)
    SM->>C: leave(battle-2)
    Note over SM: removed on |deinit|
```

## Code examples

```kotlin
data class BattleSession(
    val roomId: String,
    val title: String? = null,
    val request: BattleRequest? = null,
    val turn: Int = 0,
    val waitingForOpponent: Boolean = false,
    val lastError: String? = null,
    val result: BattleResult? = null,
    // ... log, field, preview, timer
    val undo: UndoState = UndoState.None,      // None, Sent, Refused (#11)
    val serverWarning: String? = null,         // |bigerror|, until the next request (#11)
) {
    val awaitingChoice: Boolean get() = request != null && !request.wait && !waitingForOpponent && result == null
}

enum class BattleResult { Won, Lost, Tied, Expired }

/** Sessions in creation order, plus the one being shown. */
data class SessionsState(
    val sessions: Map<String, BattleSession> = emptyMap(),
    val currentRoomId: String? = null,
)

class SessionManager(private val client: ShowdownClient) {
    val state: StateFlow<SessionsState>

    fun handle(event: ShowdownEvent)
    fun selectRoom(roomId: String)

    suspend fun chooseMove(roomId: String, slot: Int, terastallize: Boolean)
    suspend fun switchTo(roomId: String, slot: Int)
    suspend fun forfeit(roomId: String)
    suspend fun leave(roomId: String)   // forfeits first if unfinished
}
```

```kotlin
class ShowdownRepository(client: ShowdownClient, local: LocalDataSource, scope: CoroutineScope) {
    private val sessionManager = SessionManager(client)
    val sessions: StateFlow<SessionsState> = sessionManager.state

    init {
        scope.launch(start = CoroutineStart.UNDISPATCHED) {
            client.events.collect(sessionManager::handle)
        }
    }

    suspend fun chooseMove(roomId: String, slot: Int, terastallize: Boolean) =
        sessionManager.chooseMove(roomId, slot, terastallize)
    // ... switchTo, forfeit, leave, selectRoom delegate the same way
}
```

`toId` (Showdown's name → ID rule) is now public in `:showdown-client` so the result can
compare names the same way the server does.

```text
Choice guard: chooseMove/switchTo atomically "claim" the request (set waitingForOpponent)
before sending, so two quick taps can't both send; a failed send releases the claim.
```

## Testing

| Seam | Catches | Misses |
|---|---|---|
| S1 `SessionManager` (`handle` + commands, fake client records room commands) | lifecycle, request/wait/error, results, choice guard, forfeit-then-leave, select and fallback | real protocol sequences |
| S2 `ShowdownRepository` wiring (fake client emits events) | events reach sessions, subscribed before `connect()`, room commands delegate | as S1 |
| S3 transcript replay (`gen9-singles.txt`, MIT, copied to `:app` test resources) | real server ordering (request before the turn log), final turn and result | multi-room |
