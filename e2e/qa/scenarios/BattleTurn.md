# BattleTurn

Lead-only team preview, then one turn of a Gen 9 Random Battle against qa-opponent: pick Gengar to lead, confirm,
undo and confirm again (`/choose team 1`); then choose Shadow Ball and undo it, choose Focus Blast,
which the server refuses (#11), switch to Lucario,
which faints, then the forced switch to Landorus-Therian and the start of turn 2, where the battle log is opened and closed with B
(the gamepad's Back, injected into the bottom display, #9). On turn 2, Earthquake is
chosen and the connection drops; the app reconnects, rejoins the room (`/join`) and gets the replay, the turn-2
request and `|sentchoice|move 1` (#12). Then the connection drops again and the server answers the `/join` with
`|noinit|nonexistent|`: the battle shows as timed out, and Leave goes back to the menu without sending `/leave`.
Test: `app/src/e2e/kotlin/.../qa/scenarios/BattleTurnScenario.kt`.

## PreviewShown
- Bottom: the header "qa-player vs. qa-opponent" (no turn number yet), "Choose your lead", the line "Opponent: Dragapult · Garchomp · Rillaboom · Glimmora · Great Tusk · Kingambit", and our six as cards in two columns in request order (Gengar, Lucario, Landorus-Therian, Ting-Lu, Rotom-Wash, Iron Valiant). Each card shows name and level, item and ability as display names ("Choice Specs", "Cursed Body", not `choicespecs`) and the Tera type where the request gives one. No card is highlighted or numbered. A Confirm button at the bottom, disabled. No move tiles, Party or Forfeit buttons. Nothing clipped or overlapping.
- Top: the battle WebView for the room. The room is fake, so Showdown may show that it doesn't exist; it must not show Showdown's own team preview, move or switch buttons, header, chat or ads.

## LeadPicked
- Bottom: as in PreviewShown, but Gengar's card is highlighted with the pick number "1", and Confirm is enabled.
- Top: as in PreviewShown.

## PreviewSent
- Bottom: a spinner with "Waiting for your opponent…" (not "Waiting for the battle to start…") and a "Cancel choice" button in place of the instruction; the opponent line and our six cards stay shown, Gengar still numbered "1"; no Confirm button.
- Top: as in PreviewShown.

## MovesShown
- Bottom: header "qa-player vs. qa-opponent" with "Turn 1", Menu, Log and Timer buttons; a "Terastallize (Ghost)" chip; four enabled move tiles, each with its name, type and power (e.g. Shadow Ball, Ghost · 80) and PP (24/24, 16/16, 8/8, 32/32 in order) in a 2×2 grid; between the two, how the move fares against Dragapult on one line: Shadow Ball "2× super effective", Sludge Wave "½× not very effective", Focus Blast "0× no effect", and nothing on Nasty Plot; Party and Forfeit buttons below. Nothing clipped or overlapping.
- Top: the battle WebView for the room. The room is fake, so Showdown may show that it doesn't exist; it must not show Showdown's own move or switch buttons, header, chat or ads.

## ChoiceSent
- Bottom: a spinner with "Waiting for your opponent…" and a "Cancel choice" button above the move tiles.
- Top: as in MovesShown.

## MoveRefused
- Bottom: "Turn 1" in the header with the reason in red under it ("[Unavailable choice] Can't move: Gengar's Focus Blast is disabled"). Focus Blast is greyed out and the other three moves are enabled. The tiles keep their effectiveness against Dragapult, the greyed-out one included: Shadow Ball "2× super effective", Sludge Wave "½× not very effective", Focus Blast "0× no effect", and nothing on Nasty Plot. No spinner and no "Waiting for your opponent…".
- Top: as in MovesShown.

## PartyOpen
- Bottom: the party list with six Pokémon in request order (Gengar "In battle" first, then Lucario, Landorus-Therian, Ting-Lu, Rotom-Wash, Iron Valiant), each with level and HP. Lucario's card is expanded with item and ability shown as display names ("Life Orb", "Inner Focus", not `lifeorb`), stats, moves and a "Switch in" button. The list scrolls, so the last one may be below the edge. The refusal's reason stays in red under the header until the next choice. A Back button at the bottom.
- Top: as in MovesShown.

## ForcedSwitch
- Bottom: "Choose a Pokémon to send in" above the party list. Lucario is first and marked "Fainted" with 0 HP; no move tiles and no Forfeit button.
- Top: as in MovesShown.

## TurnTwo
- Bottom: "Turn 2" in the header, a "Terastallize (Ground)" chip and Landorus-Therian's four moves (Earthquake, U-turn, Stealth Rock, Stone Edge), all enabled. Against the Terastallized (Ghost) Dragapult: Earthquake and Stone Edge "1× neutral", U-turn "½× not very effective", nothing on Stealth Rock.
- Top: as in MovesShown.

## LogOpen
- Bottom: the battle log under the header (which keeps the Log and Timer buttons), newest at the bottom and scrolled to the end. It starts with a "Start of battle" heading (the lead Pokémon switching in), then a "Turn 1" heading; a turn with no lines has no heading. Lines are readable sentences, such as "The opposing Dragapult used Draco Meteor." and "Lucario fainted!". Opposing Pokémon carry "The opposing" and ours don't. A Back button at the bottom; no move tiles. Every line type reads as a full sentence with no raw `%` placeholders or protocol IDs: Terastallize ("The opposing Dragapult Terastallized into the Ghost type!"), weather ("The weather is now rain."), a stat boost ("Lucario's Attack rose by 2."), a status ("The opposing Dragapult is afflicted by burn."), damage and heal with sources by name ("hurt by burn", "recovered HP from Leftovers"), a cure ("cured of burn"), and "couldn't move (paralysis)". HP: ours is exact ("100/252 HP"), the opponent's is a percent ("60%"). The panel may need scrolling to see the earliest lines; the end is visible. B (the gamepad's Back) closes it and returns to the move tiles, without leaving the battle.
- Top: as in MovesShown.

## Reconnecting
- Bottom: a banner across the top reads "Connection lost. Reconnecting… (attempt N)" (any attempt number) with a spinner and a Log out button. Below it the turn-2 battle (header "Turn 2", "Waiting for your opponent…") is dimmed by a scrim. Nothing clipped or overlapping.
- Top: a "Connection lost. Reconnecting…" bar across the top of the battle WebView.

## Rejoined
- Bottom: no banner and no scrim. Header "qa-player vs. qa-opponent" with "Turn 2", a spinner with "Waiting for your opponent…" and a "Cancel choice" button, since the server says Earthquake was already chosen. Landorus-Therian's moves below.
- Top: no reconnecting bar; the battle WebView for the room again (reloaded; the room is fake, so Showdown may show that it doesn't exist). No Showdown controls, header, chat or ads.

## Expired
- Bottom: the connection dropped again and the room is gone. No banner and no scrim. The battle is shown as finished: "This battle timed out and ended while you were disconnected." in place of a win or loss, with a Leave button; no move tiles, no Cancel choice. Nothing clipped or overlapping.
- Top: no reconnecting bar; the battle WebView for the room (the room is fake, so Showdown may show that it doesn't exist). No Showdown controls, header, chat or ads.

## LeftExpired
- Bottom: the main menu again: "Logged in as qa-player", the format and "Start battle"; no battle open. The app sent no `/leave`.
- Top: the idle status line (no battle).
