# MainMenu

Log in, start a battle, open the main menu from the battle, look at the active rooms and return to the battle,
then log out through the confirmation dialog.
Test: `app/src/androidTest/.../qa/scenarios/MainMenuScenario.kt`.

## MenuIdle
- Bottom: "Logged in as qa-player", a "Format: [Gen 9] Random Battle" button, a "Start battle" button (no "Team:" row, since Random Battle gives teams out), an "Active rooms" button, a "Teams" button, disabled "Ladder (coming soon)" and "Settings (coming soon)" entries, and a "Log out" button. Nothing clipped or overlapping.
- Top: the status line for qa-player (nothing else).

## MenuInBattle
- Bottom: the same menu as MenuIdle. The top screen still shows the battle's WebView (the room is fake, so it may be blank or say the room doesn't exist; no Showdown controls).

## ActiveRooms
- Bottom: the heading "Active rooms", one row "qa-player vs. qa-opponent" with "Turn 1" and a "Leave battle" button, and a Back button at the bottom.
- Top: as in MenuInBattle.

## LogoutConfirm
- Bottom: the menu dimmed behind a "Log out?" dialog explaining that the battle isn't over, with "Log out" and "Stay logged in" buttons.

## LoggedOut
- Bottom: the login form (username and password). No error text, no saved account offered.
- Top: the "Log in on the bottom screen" status line.
