# SearchAndCancel

Pick a format from the main menu's format picker, search for it, then cancel before a match is found.
Then import a team (#17): a refused link first, then a pokepast.es link the fake container serves offline
("QA Rain": Pelipper and Barraskewda), search [Gen 9] OU with it (the scenario checks the exact packed
`/utm` sent before `/search gen9ou`) and cancel. The next search is refused by the server's popup, and another
popup arrives while idle and is dismissed (#11). Then delete the team.
The fake server sends the `qa/formats.txt` catalogue (Featured Tiers, S/V Singles and S/V Doubles from
the live server) on connect.
Test: `app/src/e2e/kotlin/.../qa/scenarios/SearchAndCancelScenario.kt`.

## Picker
- Bottom: the "Choose a format" dialog over the main menu, just opened (scrolled to the top), with the Close
  button visible at the bottom right. No "Recent" section yet. The first section is "Featured Tiers",
  starting with "[Gen 9] Random Battle" in bold (picked). "[Gen 9] OU" below it is a normal, pickable
  entry (singles formats that need your own team are playable since #17). (The scenario then checks,
  off-screen, that "[Gen 9 Champions] VGC 2026 Reg M-D" is playable (doubles since #28) and
  "[Gen 9] Free-For-All Random Battle" is disabled.)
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

## ImportError
- Bottom: the Teams screen behind an "Import a team" dialog: a "For: [Gen 9] OU" button (OU is the first
  format that takes your own team, since Blitz gives teams out), a text box holding
  "https://example.com/team", and red text "Only pokepast.es links can be imported." below it. Cancel and
  Import buttons visible at the bottom right, nothing clipped.
- Top: unchanged idle status line.

## TeamsList
- Bottom: the Teams screen, dialog closed: title "Teams", one row "QA Rain" with "[Gen 9] OU" under it,
  then "Import a team" and "Back" at the bottom. No "No teams yet" text.
- Top: unchanged idle status line.

## TeamView
- Bottom: a "QA Rain" dialog over the Teams screen: "[Gen 9] OU", then the team's export text in a
  monospace font (Pelipper @ Damp Rock, Ability: Drizzle, - Hurricane, then Barraskewda @ Choice Band,
  - Liquidation). A red "Delete" and a "Close" button. No way to edit the text.
- Top: unchanged idle status line.

## TeamPicker
- Bottom: a "Choose a team" dialog over the main menu, listing "QA Rain" in bold (chosen), with "Teams"
  and "Close" buttons. Behind it the menu shows "Format: [Gen 9] OU" and "Team: QA Rain".
- Top: unchanged idle status line.

## SearchingWithTeam
- Bottom: "Format: [Gen 9] OU", the progress spinner, "Searching…" and Cancel. No team row, Start battle or
  error text while searching.
- Top: unchanged idle status line.

## SearchRefused
- Bottom: the idle menu with red text "Showdown refused the search: Your team was rejected for the following
  reasons:" and, on its own line below, "- Pelipper needs a different ability." No banner, no `||`, no spinner.
- Top: unchanged idle status line.

## NoticeShown
- Bottom: a banner across the top headed "Message from Showdown", with "The server is restarting soon." and a
  Dismiss button, above the menu. No tags such as `<strong>` or `|html|`, nothing clipped. (The scenario then
  dismisses it and checks the banner is gone.)
- Top: unchanged idle status line.

## DeleteConfirm
- Bottom: a "Delete QA Rain?" dialog saying the team is removed from this device, with "Keep" and "Delete"
  buttons, over the Teams screen. (The scenario then confirms and checks the list is empty again.)
- Top: unchanged idle status line.
