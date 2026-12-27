# ThorShowdown P0 Workplan

Tracks the P0 build order. GitHub issues are the source of truth for scope;
this doc is for ordering, dependencies and notes.

- Board: https://github.com/users/jaydenfont/projects/4/views/1
- Issues: https://github.com/jaydenfont/ThorShowdown/issues
- Design: [architecture.md](../design/architecture.md), [battle_sequence.txt](../design/battle_sequence.txt),
  [showdown_api_notes.md](../research/showdown_api_notes.md)

**P0 goal:** log in, start a gen9randombattle from the main menu, play it to the end
from the bottom screen (touch or gamepad) while the top screen shows the battle in
a WebView, and survive a dropped connection.

## Phase 1: Foundations

| Status | Issue | Depends on | Notes |
|---|---|---|---|
| [x] | [#1 Implement Showdown App Client](https://github.com/jaydenfont/ThorShowdown/issues/1) | none | Critical path. Pure-Kotlin module, unit tested without an emulator. Protocol details in `research/showdown_api_notes.md`. |
| [x] | [#4 WebView viewer for top screen](https://github.com/jaydenfont/ThorShowdown/issues/4) (**spike only**) | none | Run alongside #1. Answer: can the WebView log in as the user, and can injected CSS hide Showdown's controls while keeping stat tooltips? |
| [x] | [#11 Error Handling and Logging](https://github.com/jaydenfont/ThorShowdown/issues/11) | none | Logging rules, the diagnostic log and sharing it. Done with the rest of #11 in Phase 3. Design: [error_handling.md](../design/error_handling.md). |

## Phase 2: Core battle loop

| Status | Issue | Depends on | Notes |
|---|---|---|---|
| [x] | [#5 Implement Login](https://github.com/jaydenfont/ThorShowdown/issues/5) | #1 | Native login + saved credentials (Keystore-encrypted). Design: [login.md](../design/login.md). WebView login moved to #4 (hand over the `sid` cookie). |
| [x] | [#6 Implement Showdown Session Manager](https://github.com/jaydenfont/ThorShowdown/issues/6) | #1 | One session per room ID; room commands, leave (forfeits if unfinished), room switching. Design: [session_manager.md](../design/session_manager.md). |
| [x] | [#10 Implement start of battle flow](https://github.com/jaydenfont/ThorShowdown/issues/10) | #1, #5, #6 | Matchmaker: search / cancel / refusal / timeout; temporary bottom-screen lobby. Design: [battle_start.md](../design/battle_start.md). Manual end-to-end battle done with #4. |
| [x] | [#7 Bottom Screen Battle Functionality](https://github.com/jaydenfont/ThorShowdown/issues/7) | #6 | Moves (with type and power), Tera, party (with display names), switching, undo, forfeit, timer, battle log. Design: [battle_menu.md](../design/battle_menu.md). **Split out:** [#22 DS styling](https://github.com/jaydenfont/ThorShowdown/issues/22), [#23 Opponent's team](https://github.com/jaydenfont/ThorShowdown/issues/23) (needs the battle-line parsing from #7). |
| [x] | [#4 WebView viewer for top screen](https://github.com/jaydenfont/ThorShowdown/issues/4) (**full**) | #5, #6, spike | Follows the current room; sid cookie via WebSession; document-start CSS/JS. Design: [webview.md](../design/webview.md). |

## Phase 3: App shell and resilience

| Status | Issue | Depends on | Notes |
|---|---|---|---|
| [x] | [#8 Implement main menu](https://github.com/jaydenfont/ThorShowdown/issues/8) | #5, #10 | Bottom-screen menu: Start battle, Active rooms, Log out; Ladder, Teambuilder, Settings are disabled stubs. Design: [main_menu.md](../design/main_menu.md). |
| [x] | [#9 Gamepad controls](https://github.com/jaydenfont/ThorShowdown/issues/9) | #7, #8 | No mapping needed: Android's default keymap and Compose focus already drive the app. Fixed the gaps: Back on the bottom screen (B closes what's open, else does nothing), dialogs holding focus and handing it back, the reconnect overlay, a focus ring, D-pad scrolling. Keys going to the screen touched last moved to #53. Design: [gamepad.md](../design/gamepad.md). |
| [x] | [#12 Reconnecting to battles](https://github.com/jaydenfont/ThorShowdown/issues/12) | #1, #6, #4 | Done with [#21](https://github.com/jaydenfont/ThorShowdown/issues/21): pings notice a drop, the Repository reconnects and logs in again (1, 2, 4, 8, then every 10 s), rejoins every battle (and any the server lists, e.g. after a restart), rebuilds each from the replay; the WebView reloads the room. Design: [reconnect.md](../design/reconnect.md). |
| [x] | [#11 Error Handling and Logging](https://github.com/jaydenfont/ThorShowdown/issues/11) (**finish**) | #1, #6 | Server messages in a banner, reasons for refused choices, storage failures that don't crash, a log the player can share. Not tested on the Thor yet, in particular which screen the share sheet opens on. Design: [error_handling.md](../design/error_handling.md). |
| [ ] | [#57 Recover when the top screen's WebView fails or its renderer dies](https://github.com/jaydenfont/ThorShowdown/issues/57) | #4, #11 | Split out of #11. |
| [x] | [#14 Unify home button logic between top and bottom screen](https://github.com/jaydenfont/ThorShowdown/issues/14) | none | Home sends both screens to the background and the launcher or recents brings both back, with the bottom screen's state kept (`BottomScreenLifecycle`). **Open:** Home while the bottom screen has focus goes to the bottom display's home and isn't seen by the app; check on the Thor. Design: [dual_screen.md](../design/dual_screen.md). |

## Testing track (alongside the phases)

| Status | Issue | Depends on | Notes |
|---|---|---|---|
| [x] | [#16 Emulator workflow tests and QA reports](https://github.com/jaydenfont/ThorShowdown/issues/16) | #7 (first pass) | Hermetic scenarios on the emulator against a fake server, `:tools:qaRun` captures both screens, video and logs into an HTML report, and the `qa` skill reviews and publishes it. Design: [workflow_tests.md](../design/workflow_tests.md). **Done:** framework and four scenarios (Login, SearchAndCancel, BattleTurn, ForfeitAndLeave). **Found and fixed in #7:** party panel stayed open after a switch; bottom-screen dialogs opened on the top screen (now `InlineDialog`). **Later:** timer, long-press description and network-loss scenarios; live smoke tests with a guest bot ([#25](https://github.com/jaydenfont/ThorShowdown/issues/25)). |
| [ ] | [#58 Extend the QA workflow tests to check logs](https://github.com/jaydenfont/ThorShowdown/issues/58) | #11, #16 | Split out of #11. |

## Later bottom-screen work

| Status | Issue | Depends on | Notes |
|---|---|---|---|
| [ ] | [#22 Bottom screen DS styling](https://github.com/jaydenfont/ThorShowdown/issues/22) | #7 | Visuals still to be decided. No Nintendo or Game Freak art, fonts or sprites. |
| [ ] | [#23 Opponent's team](https://github.com/jaydenfont/ThorShowdown/issues/23) | #7 | Built from revealed battle lines. |
| [x] | [#49 Type effectiveness](https://github.com/jaydenfont/ThorShowdown/issues/49) | #7, #28, #29 | Each move's effectiveness on its tile, in the target picker and per chip, by type only. Design: [type_effectiveness.md](../design/type_effectiveness.md). |
| [ ] | [#56 Abilities and items in effectiveness](https://github.com/jaydenfont/ThorShowdown/issues/56) | #49 | The target's ability and item (Levitate, Air Balloon, Tera Shell). |
| [ ] | [#59 Moves with unusual type rules](https://github.com/jaydenfont/ThorShowdown/issues/59) | #49 | The moves that get no effectiveness label yet (Weather Ball, Judgment, Future Sight, Struggle and others). |
| [ ] | [#43 Dynamax and Z-Moves](https://github.com/jaydenfont/ThorShowdown/issues/43) | #29 | Past-gen and National Dex gimmicks on the shared `Gimmick` model; they swap the move grid for Max or Z moves. Design start: [gimmicks.md](../design/gimmicks.md). |

## VGC track (after P0)

Goal: queue and play a VGC (doubles, bring-4) ladder game with your own team. Umbrella:
[#15 VGC Support](https://github.com/jaydenfont/ThorShowdown/issues/15). In order:

| Status | Issue | Depends on | Notes |
|---|---|---|---|
| [x] | [#30 Format picker](https://github.com/jaydenfont/ThorShowdown/issues/30) | #10 | Pick the ladder format instead of the hard-coded Random Battle. Prerequisite for #17 and #27. Design: [format_picker.md](../design/format_picker.md). |
| [x] | [#17 Team Selection](https://github.com/jaydenfont/ThorShowdown/issues/17) | format picker | Imported export text and PokePaste teams, sent packed with `/utm` before `/search`. Cloud teams split out as [#32](https://github.com/jaydenfont/ThorShowdown/issues/32). Design: [team_selection.md](../design/team_selection.md). |
| [x] | [#27 Team preview](https://github.com/jaydenfont/ThorShowdown/issues/27) | #17 | Pick 4 of 6 and the lead order, `/team`. Design: [team_preview.md](../design/team_preview.md). |
| [x] | [#28 Doubles choices and target selection](https://github.com/jaydenfont/ThorShowdown/issues/28) | #27 | Two active slots, per-move targets, per-slot forced switch and `pass`; one choice per turn. Triples, multi and FFA stay unsupported. Design: [doubles.md](../design/doubles.md). |
| [x] | [#37 Doubles positions and identity changes](https://github.com/jaydenfont/ThorShowdown/issues/37) | #28 | Ally Switch, form changes, Illusion ending and Commander: the field follows them, the log shows them, a commanding target is labelled and our commanding slot passes. Design: [doubles.md](../design/doubles.md#positions-and-identity-changes-37). |
| [x] | [#29 Mega Evolution](https://github.com/jaydenfont/ThorShowdown/issues/29) | #28 | Mega Evolution (and Ultra Burst) on one gimmick model shared with Tera: chips you pick one at a time, each kind once per turn, one merged log line. Design: [gimmicks.md](../design/gimmicks.md). |
| [ ] | [#23 Opponent's team](https://github.com/jaydenfont/ThorShowdown/issues/23) | #7, #27 | In VGC the opponent's six are known from team preview. |

Then #21/#12 (done: [reconnect.md](../design/reconnect.md)), #9 gamepad (after #28, so it covers targets)
and #25 doubles QA scenarios.

## Phase 4: Release

| Status | Issue | Depends on | Notes |
|---|---|---|---|
| [x] | [#38 Release Management](https://github.com/jaydenfont/ThorShowdown/issues/38) | none | Covers #2 and #3: semver tags, the app id `io.github.jaydenfont.thorshowdown`, one signing key kept in GitHub secrets, and a tag-triggered workflow that publishes the signed APK. Design: [release.md](../design/release.md). |
| [x] | [#2 Application Signing](https://github.com/jaydenfont/ThorShowdown/issues/2) | none | Done in #38. |
| [x] | [#3 Create Action for building release package](https://github.com/jaydenfont/ThorShowdown/issues/3) | #2 | Done in #38. The tag push starts the workflow, which creates the release. |

## Dependency graph

```
#1 App Client ──┬──▶ #5 Login ──┬──▶ #10 Start battle ──▶ #8 Main menu ──▶ #9 Gamepad
                │               │                              ▲
                ├──▶ #6 Session ┼──▶ #7 Bottom screen ─────────┴──────────▶ #9 Gamepad
                │      Manager  └──▶ #4 WebView (full) ──▶ #12 Reconnect
                └──▶ #11 Errors/Logging
#4 WebView spike ──▶ #4 WebView (full, incl. WebView login via the sid cookie)
#2 Signing ──▶ #3 Release Action
```

## Open items to resolve in the issues
- **#4 wording:** the WebView does receive battle updates over its own connection;
  the rule is that the app never sends commands through it and it never makes choices.
- **#7 team preview / gimmicks:** not needed if P0 is gen9randombattle only (Tera is
  the only gimmick). Confirm P0 format.
- **End of battle:** #6 keeps finished sessions with their result until the player
  leaves; the result screen and "leave" button belong to #7, return to menu to #8.
- **#11 popups:** search refusals are shown by #10. **Decided in #11:** every other popup and server PM
  shows in the notice banner.
- **Later (post-#4):** let the bottom screen control Showdown's display options in the
  WebView (2D/3D sprites, etc.). Likely part of Settings (#8) or its own issue.
- **#8 menu placement:** the #8 issue puts the main menu on the **top** screen, but #5
  put login on the **bottom** screen and #10 added a temporary bottom-screen lobby.
  **Decided in #8:** the menu is on the bottom screen.
