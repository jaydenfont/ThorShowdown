# Error Handling and Logging

Design for [#11 Error Handling and Logging](https://github.com/jaydenfont/ThorShowdown/issues/11): showing what the
server says, surviving storage failures, and a log the player can share. Where it fits: [architecture.md](architecture.md).

## Purpose

- Every message from the Showdown server reaches the player, in readable text.
- A refused choice or undo leaves the battle in a state that matches the server's, with the reason shown.
- A damaged file or a failed save never crashes the app, and the player is told.
- A player can send a log that helps to find a bug and holds nothing private.

Not here: WebView failures ([#57](https://github.com/jaydenfont/ThorShowdown/issues/57)) and log checks in the
workflow tests ([#58](https://github.com/jaydenfont/ThorShowdown/issues/58)).

## Architecture

```mermaid
flowchart TB
    subgraph client [":showdown-client"]
        PP["ProtocolParser<br/>BattleError.kind · BigError · BattleRequest.update"]
        ST["ServerText<br/>raw server text to plain text"]
    end
    subgraph data ["app data"]
        R["ShowdownRepository<br/>routes events"]
        MM["Matchmaker<br/>handle(): ended a search?"]
        SMsg["ServerMessages"]
        SM["SessionManager<br/>undo · serverWarning"]
        NB["NoticeBoard<br/>StateFlow of notices"]
        L["LocalDataSource<br/>catches storage failures, confirms resets"]
        SR["StorageResets<br/>marked by the corruption handlers"]
        DT["DiagnosticsTracker"]
        DL["DiagnosticLog<br/>FileDiagnosticLog"]
    end
    subgraph ui ["app UI"]
        VM["GameViewModel"]
        B["BottomScreen<br/>NoticeBanner · Share log"]
        MA["MainActivity<br/>share sheet"]
    end
    App["ThorShowdownApp<br/>CrashRecorder · ProtocolTrace"]
    F[("files/diagnostics")]

    PP -- events --> R
    R --> MM & SMsg & SM & DT
    MM & SMsg --> ST
    SMsg --> NB
    SR -- "taken after each operation" --> L
    L -- "failures and resets" --> R --> NB
    DT --> DL --> F
    App -- crashes --> DL
    NB & SM --> VM --> B
    VM -- "file to share" --> MA
```

## Sequence

```mermaid
sequenceDiagram
    participant S as Showdown
    participant R as ShowdownRepository
    participant D as DiagnosticsTracker
    participant MM as Matchmaker
    participant M as ServerMessages
    participant N as NoticeBoard
    participant UI as BottomScreen
    S-->>R: |popup|Your battle is currently paused…
    R->>D: handle(Popup): "popup received, in battle" (no text)
    R->>MM: handle(Popup): false (no search ended)
    R->>M: handle(Popup, shownBySearch = false)
    M->>N: post(ServerText)
    N-->>UI: banner with Dismiss
    UI->>R: dismissNotice(id)
    R->>N: dismiss(id)
    Note over S,UI: A refused choice
    S-->>R: |error|[Unavailable choice] Can't move: …
    Note over R: SessionManager: reason shown, choosing reopened
    S-->>R: |request|{…, "update": true}
    Note over R: corrected moves, reason kept
```

## Server text (`:showdown-client`)

**System messages.** `ShowdownEvent.PrivateMessage.fromServer` is true when `from` **or** `to` is `~`: the
server answers global commands as `|pm|<our name>|~|/error …` (`server/chat.ts`, `pmTransform`). A message
from `~` itself counts too.

**`ServerText`** turns raw text into what a player can read, or null if there is
nothing to show:

```kotlin
public object ServerText {
    /** The text of a `|popup|`. */
    public fun fromPopup(message: String): String?
    /** The text of a private message from the server. */
    public fun fromSystemMessage(message: String): String?
    /** [text] as the server sent it, only cut to the same limit. For battle errors. */
    public fun limited(text: String): String
    /** [name] on one line and at most 64 characters long. For names inside a layout; only for showing. */
    public fun limitedName(name: String): String
}
```

| Step | Rule |
|---|---|
| Popup prefixes | Remove leading `\|modal\|`, `\|wide\|` and `\|html\|` in any order, before anything else. `\|html\|` marks the rest as HTML |
| Message prefixes | `/error `, `/text ` and `/log `: remove. `/raw ` and `/html `: remove, the rest is HTML. `/uhtml id,` and `/uhtmlchange id,`: remove, the rest is HTML. `//x` is the literal text `/x`. Any other leading `/word`: null |
| Line breaks | `\|\|` becomes a line break |
| HTML | `<br>`, `</p>`, `</div>`, `</li>` and `</tr>` become line breaks. The contents of `<script>` and `<style>` are removed. Other tags are removed. The entities `&lt; &gt; &amp; &quot; &apos; &nbsp;` and numeric ones are decoded once, after tags are removed. One linear pass; broken markup never throws |
| Clean up | Remove control characters except line breaks; at most one blank line in a row; trim. Blank gives null. Longer than 2,000 characters is cut to 2,000, the last one `…` |

Text that isn't HTML keeps `<` and `&` as they are.

**Battle errors.** `ShowdownEvent.BattleError.kind` is computed from the text:

| `BattleErrorKind` | Message starts with |
|---|---|
| `UndoRefused` | `[Invalid choice] Can't undo` or `[Invalid choice] Sorry, too late to cancel` (checked first) |
| `InvalidChoice` | `[Invalid choice]` |
| `UnavailableChoice` | `[Unavailable choice]` |
| `Other` | anything else |

- `ShowdownEvent.BigError(roomId, message)` is `|bigerror|`, a warning about the whole battle.
- `BattleRequest.update` marks a corrected copy of the current request.

**Redaction.** `Commands.redactedForLog` hides the assertion of `/trn`, even one that contains a line break.
`redactedInboundForLog` hides the value of `|challstr|`.

## Messages and refused choices (`app/data`)

```kotlin
/** Something the player should read. Shown until dismissed. */
data class Notice(val id: Long, val content: NoticeContent)

sealed interface NoticeContent {
    data class FromServer(val text: String) : NoticeContent
    data class Storage(val store: StoreKind, val operation: StorageOperation) : NoticeContent
    data object LogNotExported : NoticeContent
}

/** Notices waiting to be read, oldest first. */
class NoticeBoard {
    val notices: StateFlow<List<Notice>>
    fun post(content: NoticeContent)   // ignored if the same content is already waiting
    fun dismiss(id: Long)              // ignored if it's gone
    fun clear()
}
```

The board holds at most 10; a new one beyond that pushes out the oldest.

`ServerMessages(notices)` has one function, `handle(event, shownBySearch: Boolean)`. For a `Popup` or a
`fromServer` private message it logs the readable text at `WARNING` and posts it unless `shownBySearch`.
It ignores everything else.

`Matchmaker.handle` returns whether the event ended a search as `Refused` or `Interrupted`. A message whose
text is null changes nothing.

`ShowdownRepository` routes each event in this order: tracker (see [Logging](#logging)), format catalogue, matchmaker,
server messages, session manager, room rejoiner. It exposes `notices` and `dismissNotice(id)`.
`logout()` and `giveUpReconnecting()` clear the board first, so later failures in them still show.

**`SessionManager` and `BattleSession`.** `BattleSession` has
`undo: UndoState` (`None`, `Sent`, `Refused`) and `serverWarning: String?`. `canUndo` is false after a refused undo.

| Event or action | Effect |
|---|---|
| `undo()` | In one state update **before** sending: `undo = Sent`, `waitingForOpponent = false`. If sending fails and `undo` is still `Sent`: back to `None` and waiting, with the send error |
| `InvalidChoice`, `UnavailableChoice` | `lastError` set, `waitingForOpponent = false` |
| `UndoRefused` while `undo == Sent` | `lastError` set, `waitingForOpponent = true`, `undo = Refused` |
| `UndoRefused` otherwise | `lastError` set only: a newer request already arrived |
| `Other` | `lastError` set only. A room error unrelated to choosing doesn't reopen the choice |
| `BigError` | `serverWarning` set, nothing else |
| `Request` | `undo = None`, `serverWarning = null`. `lastError` is cleared unless `request.update` is true |
| Sending a choice (`claimChoice`) | `lastError = null`, and `undo` is **not** changed |

After a refused undo the player waits for the next request, because the server rejects anything else.
If they pick a new move before the refusal arrives, `undo` is still `Sent`, so they correctly go back to
waiting. Every battle error is logged at `WARNING` with its text.

`BattleUiState.error` is `serverWarning` and `lastError`, joined by a line break when both are set, in red
under the battle header. The server's text is shown as sent, with its `[Unavailable choice]` prefix, except that
`SessionManager` cuts each to the 2,000 characters `ServerText` allows (`ServerText.limited`). Beyond 96 dp the text
scrolls by touch and with the D-pad. While choosing, aiming or waiting, the error is the first thing in the battle
menu's scroll area (#49, [battle_menu.md](battle_menu.md#layout)): it scrolls away with the moves when the screen runs out
of height, a new one scrolls back into view (with the D-pad, only as far as the selected control stays visible), and its limit is the area's height if that is less than 96 dp. On the party, forced-switch, log, team
preview and finished screens it stays fixed under the header.

## The banner (`app/ui`)

- `BottomUiState.notice: NoticeUi?` is the oldest notice and how many wait behind it (`NoticeUi(id, content, more)`), on every screen including login. `UserAction.DismissNotice(id)` closes it.
- `NoticeBanner` is drawn in `BottomScreen` between `ReconnectBanner` and the content, outside `BlocksInput`, so it can be dismissed while reconnecting.
- A heading ("Message from Showdown" or "Storage problem"), the text, "N more" when others wait, and Dismiss. The text area is at most 96 dp high and scrolls by touch and with the D-pad (`keyScrollable`). Text is plain; links aren't tappable.
- It doesn't take focus when it appears, B doesn't dismiss it, and an open dialog keeps focus.

## Storage failures

**Damaged files.** `DefaultAppContainer` creates its three DataStores with `resettingDataStore(file, onReset, scope)`,
whose corruption handler replaces a file that can't be parsed with an empty one. The files stay where the
`preferencesDataStore` delegate puts them (`context.preferencesDataStoreFile(name)`). A reset is logged at
`WARNING`, recorded in the diagnostic log and shown to the player. Damage that still parses can't be noticed.

**Telling the player about a reset.** DataStore calls the corruption handler *before* it writes the
replacement file, so at that moment the reset may still fail. The handler therefore only leaves a mark, and
`LocalDataSource` turns it into a reset once the operation has worked:

```kotlin
/** Files whose corruption handler ran, until LocalDataSource takes them. Thread-safe. */
class StorageResets {
    fun mark(store: StoreKind, cause: CorruptionException)   // from the handler's onReset
    fun take(store: StoreKind): CorruptionException?         // returns the mark and removes it
}
```

- `ThorShowdownApp` creates one `StorageResets` and passes it to `DefaultAppContainer`, whose handlers mark it, and to `LocalDataSource`.
- After every operation on a store, `LocalDataSource` takes that store's mark. If the operation succeeded, it emits `StorageFailure(store, Reset, cause)` on `failures`. If it failed, it drops the mark and emits only the read, save or delete failure. So a file never gives both messages for one operation.
- `failures` buffers without limit, so a reset found before the Repository starts collecting is delivered when it does.
- It is shown once: the mark and the channel entry are each consumed once, and the file is valid again, so the next launch finds nothing to reset.

**Failed reads and writes.** The store interfaces throw `IOException` when storage
fails, and nothing else. `KeystoreCredentialStore` wraps `GeneralSecurityException` and
`ProviderException` from Keystore access in an `IOException`. A password that can't be
decrypted still counts as no saved login ([login.md](login.md)).

`LocalDataSource` is the one place that catches them:

```kotlin
enum class StoreKind { Login, Formats, Teams }
enum class StorageOperation { Read, Save, Delete, Reset }
class StorageFailure(val store: StoreKind, val operation: StorageOperation, val cause: IOException)

/** Failures and resets since the app started, in order. The Repository is the only collector. */
val failures: Flow<StorageFailure>   // an unlimited channel, so none are lost
```

| Case | Behavior |
|---|---|
| File was reset | Same as nothing saved; saving works again, so the rule for unread teams below doesn't apply |
| Read fails | Same as nothing saved |
| Login can't be saved | The app stays logged in. `LocalDataSource` keeps that login in memory, and `savedLogin()` returns it, so reconnecting works until the app closes. `forgetLogin()` or a later successful save drops it |
| Login can't be deleted | Logging out finishes as normal |
| Formats or teams can't be saved | The change stays in memory |
| Teams couldn't be **read** | For the rest of that run `saveTeams` doesn't touch the disk and reports a failed save. Otherwise the first import would overwrite every saved team |

The Repository logs each failure or reset at `WARNING` with its stack trace, records it (`StorageReset` for a
reset, otherwise `StorageFailed`), and posts a notice.

| Failure | Text |
|---|---|
| Login, Reset | Your saved login was damaged and had to be reset. Log in again. |
| Formats, Reset | Your recent formats were damaged and had to be reset. |
| Teams, Reset | Your saved teams were damaged and had to be reset. You'll need to import them again. |
| Login, Save | Your login couldn't be saved on this device. You'll need to type it again next time. |
| Login, Read | Your saved login couldn't be read. Log in again. |
| Login, Delete | Your saved login couldn't be removed from this device. |
| Formats, Save | Your format choice couldn't be saved. It's kept until you close the app. |
| Formats, Read | no notice |
| Teams, Save | Your team changes couldn't be saved. They're kept until you close the app. |
| Teams, Read | Your saved teams couldn't be read. Restart the app to try again; team changes won't be saved until then. |

All text goes in `strings.xml`.

## Logging

**Logcat rules**

| Level | For |
|---|---|
| `WARNING` | Something failed or the server refused something. Unexpected and storage failures include the exception |
| `INFO` | Normal steps, and actions that were ignored |
| `FINE` | Protocol traffic. Debug builds only |

Never logged at any level: passwords, assertions, the sid. Never above `FINE`: teams, private messages
between players, requests. `DataStoreTeamStore` logs only the
class name of a parser exception, because its message can quote the saved teams.

**Protocol traffic.** Android drops `FINE` lines, so `ProtocolTrace` adds a handler to the logger
of `DefaultShowdownClient`, sets its level to `FINE`, and writes `FINE` records with
`Log.d("ShowdownProtocol", …)`, split at line breaks and into pieces of at most 1,000 characters.
It handles only `FINE`, so nothing prints twice. It keeps a strong reference to the logger. It is
installed only when the app is debuggable.

**Diagnostic log** (`app/data/diagnostics`). Only typed events can be written, so there is
no way to pass it free text:

```kotlin
interface DiagnosticLog {
    /** Appends [event]. Never throws; a write that fails is logged to logcat. */
    fun record(event: DiagnosticEvent)
    /** Writes a fresh copy for sharing, or null if that fails. */
    suspend fun export(): File?
}
object NoDiagnosticLog : DiagnosticLog   // records nothing; the Repository's default in tests
```

| `DiagnosticEvent` | Carries |
|---|---|
| `AppStarted` | nothing |
| `Connected`, `Disconnected` | `closedByClient` |
| `LoginStarted`, `LoginSucceeded`, `LoginFailed`, `LoggedOut` | the `LoginFailure` |
| `Reconnecting`, `ReconnectEnded` | attempt number |
| `SearchChanged` | Requested, Searching or Idle, and the kind of `SearchError` |
| `BattleOpened`, `BattleRejoined`, `BattleEnded`, `BattleExpired`, `BattleClosed` | battle number |
| `RequestReceived` | battle number; Wait, TeamPreview, Switch or Move; whether it was a correction |
| `BattleErrorReceived`, `BigErrorReceived` | battle number, `BattleErrorKind` |
| `ServerMessageReceived` | Popup or SystemMessage; what the player was doing (LoggedOut, LoggingIn, Searching, InBattle, Idle) |
| `StorageFailed`, `StorageReset` | `StoreKind`, `StorageOperation`, exception class name |
| `Crashed` | exception class names (up to 5 causes) and up to 30 stack frames each. **No exception messages** |

- **Rule for this type:** fields may only be enums, numbers, booleans, or class names and stack frames built from a `Throwable` inside the package. The battle number counts battles from 1 since the app started; it isn't taken from the room ID.
- `DiagnosticsTracker` produces most of them. `handle(event)` runs **before** the Matchmaker, so "searching" is still true when a popup ends the search. It follows `loginState`, `searchState` and `reconnect` for the rest; a state that lasts only an instant may be missed. Events and states are followed by separate coroutines, so two lines a few milliseconds apart can be in the wrong order (`LoginSucceeded` before `Connected`).
- `FileDiagnosticLog(directory, shareDirectory, header, clock)` appends one UTF-8 line per event: a UTC time with milliseconds, the event name, then `key=value` fields. Writes are synchronous and synchronized, so order is kept and lines survive a crash.
- **Size:** `diagnostics/current.log` and `diagnostics/previous.log`, up to 512 KiB each. When a line won't fit, `current` replaces `previous`.
- **Export:** `cacheDir/shared-log/thorshowdown-log.txt`, replaced each time: a header (app version, debug or release, device manufacturer and model, Android version, export time), then `previous`, then `current`.
- **Backups:** `diagnostics/` is excluded in `backup_rules.xml` and in both parts of `data_extraction_rules.xml`.
- `CrashRecorder` is an `UncaughtExceptionHandler` that records `Crashed`, then always calls the previous handler, even if recording fails.

`ThorShowdownApp.onCreate`, in order, creates the log, installs `CrashRecorder`, records
`AppStarted`, and installs `ProtocolTrace` in debuggable builds. The log is created here and not in
`AppContainer`, because workflow tests install their container after `onCreate`. `ShowdownRepository.exportLog(): File?`
posts `LogNotExported` ("The log couldn't be prepared. Try again.")
on failure.

## Sharing the log

- A "Share log" text button: in the main menu side by side with Log out, so the menu fits without scrolling, and below the other controls on every login screen state.
- It opens an `InlineDialog` titled "Share log?" with Cancel and Share: "The log lists technical events: times, app and device versions, connection, login, search and battle steps, and crashes. It doesn't include your username, password, teams, moves or messages. You choose where it's sent."
- `LoginScreen` scrolls and hosts dialogs like `MenuScreen`. The bottom window shrinks while the keyboard is open, so Log in and Share log can be scrolled above it; dialogs with too little room scroll as a whole, which the team import dialog needs ([dual_screen.md](dual_screen.md)). On both, `behindDialogs()` goes **inside** `verticalScroll`: around it, focus went to the first control instead of back to the opener when a dialog closed.
- Share sends `UserAction.ShareLog`. `GameViewModel` calls `repository.exportLog()` and offers the file on `logsToShare: Flow<File>` (a conflated channel). `MainActivity` collects it while started and opens Android's share sheet (`ACTION_SEND`, `text/plain`). On the emulator it opens on the top screen; the Thor hasn't been checked.
- The file is shared through AndroidX `FileProvider`, authority `${applicationId}.logs`, `exported="false"`, `grantUriPermissions="true"`. Its paths file lists only `shared-log/` in the cache. The intent carries the URI as `EXTRA_STREAM` and `ClipData` with read permission only.

## Security

- Nothing leaves the device unless the player shares it. No new permission and no network call.
- Server text is untrusted: it is shown as plain text, limited in length and count, and never used as markup, a link or a command.
- Other apps can read only the exported copy, and only after the player picks them.
- Protocol traffic in debug builds contains teams and private messages. Release builds never install the trace.

## Code

```kotlin
// ShowdownRepository: each event in turn. The tracker is first, so a popup that ends a search still counts as "searching".
diagnosticsTracker.handle(event)
formatCatalog.handle(event)
val shownBySearch = matchmaker.handle(event)
serverMessages.handle(event, shownBySearch)
sessionManager.handle(event)

// MainActivity: the share sheet, while the app is on screen.
repeatOnLifecycle(Lifecycle.State.STARTED) { viewModel.logsToShare.collect(::shareLog) }
```

An exported log:

```
Thor Showdown log
App: 1.0 (debug)
Device: Google sdk_gphone64_arm64
Android: 13
Exported: 2026-12-25T19:32:05.754Z

2026-12-25T19:29:12.866Z SearchChanged step=Requested
2026-12-25T19:29:12.867Z ServerMessageReceived source=Popup activity=Searching
2026-12-25T19:29:12.868Z SearchChanged step=Idle error=Refused
```

## Limits

| What | Limit |
|---|---|
| Server text | 2,000 characters |
| Names of the active Pokémon, moves, targets and Tera types while choosing, aiming or waiting, and in the prompts that name the Pokémon to replace (#49) | 64 characters on one line, the last one `…`. The longest bundled move name has 27. Names on the party's cards (also in a forced switch) and in team preview aren't limited |
| Moves in the battle menu | 24, the most the server's "Max Move Count" rule allows (4 without it); the rest aren't shown |
| Positions in the battle menu | 3, the most any battle has (triples). With more, nothing can be chosen, because a turn needs a choice for each: a move request shows no moves, only Party and Forfeit, and a forced switch shows the party without Switch in ([battle_menu.md](battle_menu.md#layout)) |
| Notices waiting | 10, the same content only once |
| Banner text, battle error | 96 dp high, then it scrolls (the error also at the height of the battle menu's scroll area, if less) |
| Diagnostic log | 2 files of 512 KiB |
| Crash entry | 5 causes, 30 stack frames each |
| Logcat piece | 1,000 characters |

## Tests

| Seam | Tests |
|---|---|
| Protocol library | `ServerTextTest`, `CommandsRedactionTest`, `ProtocolParserTest`, `ShowdownClientTest` |
| Messages | `NoticeBoardTest`, `ShowdownRepositoryNoticesTest`, `ShowdownRepositorySearchTest`, `GameViewModelNoticeTest` |
| Refused choices | `SessionManagerTest`, `BattleUiStateTest` |
| Oversized requests | `ServerTextTest`, `BattleUiStateDoublesTest`, `OversizedRequestTest` (instrumented: raw lines to the laid-out screen) |
| Storage | `ResettingDataStoreTest`, `LocalDataSourceTest`, `ShowdownRepositoryStorageTest` (real DataStores on damaged files), `StorageNoticeTextTest` (the text of each case), `KeystoreCredentialStoreTest` (instrumented) |
| Logging | `DiagnosticsPrivacyTest` (a whole session, then a search of the file for every private value), `DiagnosticsTrackerTest`, `FileDiagnosticLogTest`, `CrashRecorderTest`, `ProtocolTraceTest`, `DataStoreTeamStoreTest` |
| Sharing | `GameViewModelShareLogTest`; the sheet by hand |
| Buttons | `GamepadFocusTest` (instrumented): the banner, its scrolling, the Share log dialog, a long and a short battle error in the scroll area |
| Layout | `PresentationBottomScreenTest` (instrumented, on the second display): the menu fits, a very long battle error leaves room for the controls, and the login form and import dialog work with the keyboard open; `BattleScreenLayoutTest` (instrumented): moves and targets stay readable with every banner and error length, and a new error is shown; `ScrollAreaPositionTest`: what counts as new |
| Workflow | `SearchAndCancel` (`SearchRefused`, `NoticeShown`), `BattleTurn` (`MoveRefused`) |
