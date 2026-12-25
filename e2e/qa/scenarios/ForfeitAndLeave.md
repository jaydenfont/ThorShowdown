# ForfeitAndLeave

Forfeit a battle (with confirmation), see the loss, then leave the room and land back on the main menu, all
with the buttons (#9): key presses are injected into the bottom display after a real tap on its corner.
A presses the focused control, B closes the dialog, and the D-pad can't move focus out of the dialog.
Tab (not a Thor button) is used to reach a control without depending on the layout.
Test: `app/src/e2e/kotlin/.../qa/scenarios/ForfeitAndLeaveScenario.kt`.

## ForfeitFocused
- Bottom: the battle menu (header, four move tiles, Party and Forfeit). The Forfeit button has a clear ring in the theme's primary color around it; no other control has one.
- Top: the battle WebView for the room (fake room; no Showdown controls visible).

## ConfirmForfeit
- Bottom: a dialog "Forfeit this battle?" with "It counts as a loss." and two buttons, "Keep playing" and "Forfeit", over the dimmed battle menu. One of the dialog's two buttons has the focus ring (Up and Left were pressed, and focus stayed in the dialog); nothing behind the dialog has a ring.
- Top: as in ForfeitFocused.

## DialogClosedWithB
- Bottom: B closed the dialog: the battle menu as in ForfeitFocused, with no dialog and no scrim. The battle hasn't been forfeited (move tiles shown, no result). Focus goes back to the first control on the screen (the Terastallize chip has the ring), not to Forfeit.
- Top: as in ForfeitFocused.

## Lost
- Bottom: "You lost." and a "Leave battle" button. No move tiles, no Timer button. One control may have the focus ring (the Forfeit button it was on is gone).
- Top: as in ForfeitFocused.

## BackInMenu
- Bottom: the main menu again: "Logged in as qa-player", "Format: [Gen 9] Random Battle" and "Start battle".
- Top: the idle status line (no battle).
