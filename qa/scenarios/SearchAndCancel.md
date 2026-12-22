# SearchAndCancel

Pick a format from the main menu's format picker, search for it, then cancel before a match is found.
The fake server sends the `qa/formats.txt` catalogue (Featured Tiers, S/V Singles and S/V Doubles from
the live server) on connect.
Test: `app/src/androidTest/.../qa/scenarios/SearchAndCancelScenario.kt`.

## Picker
- Bottom: the "Choose a format" dialog over the main menu, just opened (scrolled to the top), with the Close
  button visible at the bottom right. No "Recent" section yet. The first section is "Featured Tiers",
  starting with "[Gen 9] Random Battle" in bold (picked). "[Gen 9] OU" below it is a normal, pickable
  entry (singles formats that need your own team are playable since #17). (The scenario then checks,
  off-screen, that "[Gen 9 Champions] VGC 2026 Reg M-D" is disabled.)
- Top: the idle status line (no battle yet).

## Searching
- Bottom: "Logged in as qa-player", "Format: [Gen 9] Random Battle (Blitz)", a progress spinner, "Searching…" text and a Cancel button, and more menu entries below (the menu scrolls, so Log out may be below the fold but must be reachable). No Start battle button or format button, no error text.
- Top: the idle status line (no battle yet).

## Cancelled
- Bottom: back to "Logged in as qa-player" with "Format: [Gen 9] Random Battle (Blitz)" and the "Start battle" button. No spinner, no error text.
- Top: unchanged idle status line.

## RecentPick
- Bottom: the "Choose a format" dialog again, now starting with a "Recent" section holding only
  "[Gen 9] Random Battle (Blitz)" in bold (picked), above "Featured Tiers", whose "[Gen 9] Random Battle"
  is no longer bold. The Close button is visible.
- Top: unchanged idle status line.
