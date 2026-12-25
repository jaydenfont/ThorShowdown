# Main menu (#8)

The bottom screen's home once logged in: start a battle, see active rooms, log out, and disabled
entries for what isn't built yet. Replaces the temporary lobby from [battle_start.md](battle_start.md).
Part of [architecture.md](architecture.md).

## Decisions

| Topic | Decision |
|---|---|
| Where | **Bottom screen**, not the top as the #8 issue says: the top is the view-only WebView and keeps following the current battle; one interactive surface means one set of navigation state. |
| Entries | Start battle, Active rooms, Teams (#17), Share log (#11), Log out are real. Share log and Log out share one row, so the menu fits the bottom screen without scrolling. Ladder, Settings are disabled "(coming soon)". |
| Start battle | Searches the format picked above it (Random Battle until the user picks another; see [format_picker.md](format_picker.md), #30) through the existing `Matchmaker`. The entry becomes "Searching… Cancel" and shows the same refusal/timeout errors the lobby showed. For a format without preset teams a "Team: <name>" row sits under the format, and Start battle needs a team ([team_selection.md](team_selection.md), #17). |
| Active rooms | One row per session: title, turn or result. Tap shows that battle on both screens (`selectRoom`). Leave per row, with "Forfeit and leave?" first when unfinished. Format isn't shown (the session doesn't keep it). |
| Getting there | A **Menu** button in the battle header (beside Log and Timer). It opens the menu without changing the current room, so the top keeps showing that battle. |
| Where the app lands | The menu after startup/login; the battle if one is already running. A battle that starts (`|init|`) is shown at once. Leaving the last battle returns to the menu. Leaving from the Active rooms list stays on the list. |
| Navigation | `GameViewModel` holds `Destination?` (`Menu`, `ActiveRooms`, `Teams`, or null = current battle, else the menu). No Navigation Compose dependency. Menu items are focusable for the gamepad work (#9). |
| Share log (#11) | Asks first (an inline dialog that says what the log holds), then `UserAction.ShareLog`; the share sheet opens from `MainActivity`. See [error_handling.md](error_handling.md). |
| Logout | `Repository.logout()`: clear the notices (#11), stop the search, drop every session, close the connection, forget the saved login, remove the WebView `sid` cookie (`WebSession.signOut()`), report `LoggedOut(null)`. Unfinished battles are not forfeited; the server ends them on its own timer. An inline dialog asks first when a battle is unfinished. |

## Architecture

```mermaid
flowchart TB
    subgraph bottom ["BottomScreen (display 1)"]
        Menu["MenuScreen"]
        Rooms["ActiveRoomsScreen"]
        Battle["BattleScreen (Menu button)"]
        Login["LoginScreen"]
    end
    VM["GameViewModel<br/>destination: Destination?"]
    Repo["Repository<br/>logout()"]
    SM["SessionManager<br/>clear()"]
    MM["Matchmaker<br/>reset()"]
    WS["WebSession<br/>signOut()"]
    Store["LocalDataSource<br/>forgetLogin()"]
    Client["ShowdownClient<br/>disconnect()"]

    Menu & Rooms & Battle & Login -- "onAction" --> VM
    VM -- "bottomState: menu | activeRooms | battle" --> bottom
    VM --> Repo
    Repo --> SM & MM & WS & Store & Client
```

## Sequence: leave a battle for the menu, then log out

```mermaid
sequenceDiagram
    participant B as BottomScreen
    participant VM as GameViewModel
    participant R as Repository
    participant W as WebSession
    participant C as ShowdownClient

    B->>VM: onAction(OpenMenu)
    VM-->>B: bottomState.menu (top still shows the battle)
    B->>VM: onAction(OpenActiveRooms)
    VM-->>B: bottomState.activeRooms
    B->>VM: onAction(ShowRoom(roomId))
    VM->>R: selectRoom(roomId)
    VM-->>B: bottomState.battle (top follows the room)
    B->>VM: onAction(OpenMenu), then LogOut (after the dialog)
    VM->>R: logout()
    R->>C: disconnect()
    R->>W: signOut() (expire the sid cookie)
    R-->>VM: loginState = LoggedOut(null), sessions empty
    VM-->>B: bottomState.login = form
```

## Code

```kotlin
/** Once logged in, exactly one of these is set: what the player is looking at. */
data class BottomUiState(
    val login: LoginUiState = LoginUiState.Loading,
    val menu: MenuUiState? = null,
    val activeRooms: ActiveRoomsUiState? = null,
    val battle: BattleUiState? = null,
)

when {
    where == Destination.ActiveRooms -> BottomUiState(login, activeRooms = ActiveRoomsUiState.from(sessions))
    where == null && current != null -> BottomUiState(login, battle = BattleUiState.from(current, ...))
    else -> BottomUiState(login, menu = MenuUiState(search, hasUnfinishedBattle))
}

suspend fun logout() {
    noticeBoard.clear(); matchmaker.reset(); sessionManager.clear()
    client.disconnect(); local.forgetLogin(); webSession.signOut()
    _loginState.value = LoginState.LoggedOut(null)
}
```

## Test seams

| Seam | Catches | Doesn't catch |
|---|---|---|
| `ShowdownRepository.logout()` (fakes for client, store, web session) | Missed cleanup: login kept, cookie kept, sessions or search left over | The real `CookieManager` (workflow test) |
| `GameViewModel.bottomState` routing | Wrong screen after Menu, Back, Active rooms, ShowRoom, new battle, leave, logout | Layout and wording |
| `ActiveRoomsUiState.from` | Wrong row facts, forfeit-confirmation flag | Wording |
| `GameViewModel` Start battle (the old lobby tests, moved to `menu`) | Regression from replacing the lobby | |
