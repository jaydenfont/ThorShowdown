# Reconnecting

Design for [#12 Reconnecting to battles](https://github.com/jaydenfont/ThorShowdown/issues/12) and
[#21 Handle disconnects gracefully](https://github.com/jaydenfont/ThorShowdown/issues/21).
Where it fits: [architecture.md](architecture.md). Sessions: [session_manager.md](session_manager.md).
Client: [showdown_client.md](showdown_client.md). Top screen: [webview.md](webview.md).

## Purpose

On a handheld, Wi-Fi drops and the device sleeps. Before this, a dropped socket went unnoticed: login still
said "logged in", the battle stayed on screen and every tap failed with "Not connected", while the battle
timer ran. Now the app notices the drop, gets the connection back, logs in again, rejoins every battle and
picks each one up at its current turn, without replaying it on screen. The same rejoin step also brings back
a battle after the app was killed or restarted.

## What the server does

From the MIT server source (`server/users.ts`, `server/room-battle.ts`, `server/ladders.ts`):

- A new connection that logs in as the same user is merged into that user, who keeps their battles
  (`user.games`), even when every connection had dropped.
- Login sends `|updatesearch|`; its `games` lists the unfinished battles the user is a player in. A battle
  leaves the list when it ends.
- The server does **not** put the new connection back into its rooms. The client has to `/join` each one.
- Joining a battle sends `|init|battle` and the whole log, then (as the player) the current `|request|`,
  followed by `|sentchoice|<choice>` if the player already answered it.
- Joining a room that's gone (or refused) answers `|noinit|nonexistent|…` or `|noinit|joinfailed|…`.
- With the timer on, a player with no connection in the room gets "X disconnected and has a minute to
  reconnect!" (`DISCONNECTION_TIME = 60`). So the app has about 60 seconds.

## Decisions

| Topic | Decision |
|---|---|
| Detecting a drop | OkHttp pings every `ShowdownConfig.pingInterval` (10 s); a socket that dies silently fails once a pong is missed, within about 20 s. `ShowdownEvent.Disconnected.closedByClient` tells a drop (`false`) from the app's own `disconnect()` (`true`, e.g. log out). |
| Where the loop lives | In the app's data layer, not in `:showdown-client`: a reconnect needs the saved password and the battle rooms, and the client holds neither. The client stays a plain socket plus protocol and still "does not reconnect on its own". |
| `Reconnector` | Owned by the Repository. `start(attempt)` runs attempts until one reconnects or gives up, or `stop()` (log out). Its `state` is `Idle` or `Reconnecting(attempt)`. A second `start` while reconnecting is ignored. Only the loop that's running can change the state, so a stopped loop can't leave a stale "reconnecting" behind. |
| Retry schedule | `RetrySchedule`: 1, 2, 4, 8 s, then every 10 s, with no limit until it works or the player logs out. Attempt 5 starts 25 s after the drop, inside the 60 s window. |
| One attempt | `connect()` (a no-op when connected), log in with the saved login, `WebSession.signIn(sid)` again, then rejoin every battle we have a session for. |
| Failed attempt | `Network`, `Timeout` or `NotConnected`: close the connection (it may be half open) and retry. `WrongPassword` or `NameTaken`: give up, drop the battles and the search, and log out with the error, like a failed login (a refused password also forgets the saved login). No saved login: give up and log out. |
| Login state | Stays `LoggedIn` while reconnecting: the player is still logged in as the account. The Repository exposes `reconnect: StateFlow<ReconnectState>` alongside it. |
| Only when logged in | A drop while logged out or logging in isn't reconnected; a login in progress reports it as a failed login. |
| `RoomRejoiner` | `rejoin(rooms)` after a reconnect joins every known battle. Every `UpdateSearch` joins the `games` the app has no session for (a battle started before the app restarted, or on another device). Each room is joined once until `RoomInit` or `RoomJoinFailed` arrives; `Disconnected` forgets pending joins so they're sent again on the new connection. |
| Rebuilding a session | `RoomInit` for a room we already have replaces its session with a fresh one: the server replays the room from the start, so the log, field, preview, request and result are rebuilt rather than added to twice. `rejoins` counts the rebuilds. Whichever room was current stays current. |
| Choice sent before the drop | `SentChoice` sets `waitingForOpponent`, so the turn shows as chosen and Undo still works. |
| Room gone | `RoomJoinFailed` ends the battle as `BattleResult.Expired`: the session stays, and the battle screen says "This battle timed out and ended while you were disconnected." with Leave. Leave removes it without sending anything, since the room is gone. |
| Search | The server drops a search with the connection. A drop mid-search ends as `Idle(SearchError.ConnectionLost)` ("Search stopped: the connection was lost. Search again once it's back."). A logout ends as plain `Idle`. |
| Bottom screen | A banner over whatever is open: "Connection lost. Reconnecting… (attempt N)" with a Log out button (no confirmation). A scrim under it dims the screen and swallows every touch, so nothing is sent while there's no connection. |
| Top screen | A "Connection lost. Reconnecting…" bar over the battle. `TopUiState.battleLoad` (the session's `rejoins`) goes up once the room is rejoined, and `BattleWebView` loads the room page again, giving the web client a fresh connection. Showdown's client opens a live battle at its current turn. |
| Process death | Logging in again (saved login) gets `|updatesearch|` with `games`, and the `RoomRejoiner` joins each one. Nothing is stored for it. |

## Architecture

```mermaid
flowchart TB
    subgraph ui ["UI (:app)"]
        Top["TopScreen<br/>reconnecting bar, BattleWebView(roomId, load)"]
        Bottom["BottomScreen<br/>ReconnectBanner + DisconnectedScrim"]
    end
    VM["GameViewModel<br/>TopUiState.reconnecting / battleLoad<br/>BottomUiState.reconnecting"]

    subgraph data ["Data (:app)"]
        Repo["ShowdownRepository<br/>onConnectionDropped, reconnectOnce"]
        Rec["Reconnector<br/>(RetrySchedule, ReconnectState)"]
        RR["RoomRejoiner<br/>(pending joins)"]
        SM["SessionManager<br/>rebuild on RoomInit, SentChoice, RoomJoinFailed"]
        MM["Matchmaker<br/>Idle(ConnectionLost)"]
        Local["LocalDataSource<br/>(saved login)"]
        WS["WebSession"]
    end

    Client["ShowdownClient<br/>Disconnected(closedByClient)<br/>OkHttp ping every 10 s"]

    Top --> VM
    Bottom --> VM
    VM -- "reconnect, sessions" --> Repo
    Repo -- "start / stop" --> Rec
    Repo -- "rejoin, handle(event)" --> RR
    Repo -- "handle(event)" --> SM
    Repo -- "handle(event)" --> MM
    Repo -- "savedLogin()" --> Local
    Repo -- "signIn(sid)" --> WS
    Repo -- "connect, login" --> Client
    RR -- "join(roomId)" --> Client
    Client -- "events" --> Repo
```

## Sequence

sequencediagram.org source: [battle_sequence.txt](battle_sequence.txt) (the reconnect part at the end).

```mermaid
sequenceDiagram
    participant B as BottomScreen
    participant W as TopScreen (WebView)
    participant VM as GameViewModel
    participant R as Repository
    participant Rec as Reconnector
    participant RR as RoomRejoiner
    participant SM as SessionManager
    participant C as ShowdownClient
    participant S as Showdown Server

    Note over C,S: Wi-Fi drops: a pong is missed
    C-->>R: Disconnected(reason, closedByClient = false)
    R->>RR: handle(Disconnected): forget pending joins
    R->>Rec: start(reconnectOnce)
    Rec-->>VM: Reconnecting(attempt 1)
    VM-->>B: banner + scrim
    VM-->>W: reconnecting bar
    loop until reconnected (1, 2, 4, 8, then every 10 s)
        Rec->>R: reconnectOnce()
        R->>C: connect(), login(saved)
        C->>S: open, |/trn name,0,assertion
        S-->>C: |updateuser|name|1|…
    end
    R->>W: WebSession.signIn(sid)
    R->>RR: rejoin(known battles)
    RR->>C: join(battle-1)
    C->>S: |/join battle-1
    S-->>C: |updatesearch| games = {battle-1}
    R->>RR: handle(UpdateSearch): battle-1 already known
    alt battle-1 still exists
        S-->>C: >battle-1 |init|battle + whole log
        C-->>R: RoomInit(battle-1), replayed battle lines
        R->>SM: handle(RoomInit): fresh session, rejoins + 1, still current
        R->>SM: handle(replayed lines): log and field rebuilt
        S-->>C: |request| (+ |sentchoice| if already chosen)
        R->>SM: handle(Request), handle(SentChoice)
    else battle-1 timed out and ended while we were away
        S-->>C: >battle-1 |noinit|nonexistent|…
        C-->>R: RoomJoinFailed(battle-1)
        R->>SM: handle(RoomJoinFailed): result = Expired, session kept
        VM-->>B: "This battle timed out and ended while you were disconnected." + Leave
        B->>VM: LeaveBattle(battle-1)
        VM->>SM: leave(battle-1) via Repository: removed, nothing sent
    end
    Rec-->>VM: Idle
    VM-->>B: banner gone, current turn's choices
    VM-->>W: battleLoad + 1: reload play.pokemonshowdown.com/battle-1
```

## Code

The Repository starts the loop on a drop and gives it one attempt:

```kotlin
private fun onConnectionDropped() {
    if (_loginState.value !is LoginState.LoggedIn) return
    reconnector.start { reconnectOnce() }
}

private suspend fun reconnectOnce(): ReconnectOutcome {
    val saved = local.savedLogin() ?: return giveUpReconnecting(error = null)
    return when (val result = connectAndLogin(saved.username, saved.password)) {
        is LoginResult.Success -> { onReconnected(result.sid); ReconnectOutcome.Reconnected }
        is LoginResult.Failure -> onReconnectFailed(LoginError(saved.username, result.reason, result.message))
    }
}
```

The schedule doubles up to a cap:

```kotlin
data class RetrySchedule(val first: Duration = 1.seconds, val longest: Duration = 10.seconds) {
    fun delayBefore(attempt: Int): Duration = (first * (1 shl (attempt - 1).coerceIn(0, 16))).coerceAtMost(longest)
}
```

A rejoined room is rebuilt, not added to (`SessionManager`):

```kotlin
val known = state.sessions[roomId]
if (known == null) {
    SessionsState(state.sessions + (roomId to BattleSession(roomId)), currentRoomId = roomId)
} else {
    state.copy(sessions = state.sessions + (roomId to BattleSession(roomId, rejoins = known.rejoins + 1)))
}
```

## Tests

- `ReconnectorTest`: the schedule; one attempt after 1 s on success; retries at 1, 3, 7, 15, 25, 35 s with
  the attempt number; giving up; a second `start` ignored; `stop` while waiting; a new loop after success.
- `ShowdownRepositoryReconnectTest`: reconnecting state while still logged in; reconnect with the saved login;
  WebView signed in again; every battle rejoined; retries on network failure and on a login timeout (on a fresh
  connection); a refused password or taken name gives up and logs out; log out stops it; no reconnect after
  the app's own disconnect or while logged out; `games` joined once, again after a failed join or a drop.
- `SessionManagerTest`: rebuild from the replay, no doubled log, current room kept, `SentChoice`,
  `RoomJoinFailed` ends a known battle as `Expired` (and adds nothing for an unknown room), leaving an
  expired battle sends nothing.
- `ShowdownRepositorySearchTest`: a drop while searching or requested gives `ConnectionLost`; a logout doesn't.
- `GameViewModelReconnectTest`: banner with the attempt, battle still shown, top screen reconnecting bar,
  `battleLoad` up on a rejoin.
- `:showdown-client`: `Disconnected.closedByClient` for `disconnect()` and for a drop (also after an earlier
  disconnect), a new connection after a drop, `|sentchoice|`, `|noinit|`, the ping interval.
- Not covered by automated tests: the real OkHttp ping timing, and the Showdown web client's own behaviour when
  the WebView reloads a live battle.
