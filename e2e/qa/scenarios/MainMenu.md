# MainMenu

Log in, press Home and come back (#14), start a battle, open the main menu from the battle, look at the active
rooms and return to the battle, then log out through the confirmation dialog.
Test: `app/src/e2e/kotlin/.../qa/scenarios/MainMenuScenario.kt`.

## MenuIdle
- Bottom: "Logged in as qa-player", a "Format: [Gen 9] Random Battle" button, a "Start battle" button (no "Team:" row, since Random Battle gives teams out), an "Active rooms" button, a "Teams" button, disabled "Ladder (coming soon)" and "Settings (coming soon)" entries, a "Share log" button and, directly below it, a "Log out" button (the menu scrolls, so Log out may be at or below the bottom edge but must be reachable). Nothing else clipped, nothing overlapping.
- Top: the status line for qa-player (nothing else).

## InBackground
Home was pressed on the top screen. The app is in the background on both screens.
- Top: the launcher (home screen). Nothing of ThorShowdown.
- Bottom: the bottom display's own home (the emulator's secondary-display launcher: wallpaper and an app-drawer
  button). The menu must not still be showing.

## BackFromHome
The app was brought back to the front.
- Bottom: the same menu as MenuIdle, unchanged.
- Top: the status line for qa-player, as in MenuIdle.

## MenuInBattle
- Bottom: the same menu as MenuIdle. The top screen still shows the battle's WebView (the room is fake, so it may be blank or say the room doesn't exist; no Showdown controls).

## ActiveRooms
- Bottom: the heading "Active rooms", one row "qa-player vs. qa-opponent" with "Turn 1" and a "Leave battle" button, and a Back button at the bottom.
- Top: as in MenuInBattle.

## LogoutConfirm
- Bottom: the menu dimmed behind a "Log out?" dialog explaining that the battle isn't over, with "Log out" and "Stay logged in" buttons.

## LoggedOut
- Bottom: the login form (username and password) with "Share log" below it. No error text, no saved account offered.
- Top: the "Log in on the bottom screen" status line.
