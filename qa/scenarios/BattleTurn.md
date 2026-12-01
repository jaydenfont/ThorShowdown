# BattleTurn

One turn of a Gen 9 Random Battle against qa-opponent: choose Shadow Ball and undo it, switch to Lucario,
which faints, then the forced switch to Landorus-Therian and the start of turn 2.
Test: `app/src/androidTest/.../qa/scenarios/BattleTurnScenario.kt`.

## MovesShown
- Bottom: header "qa-player vs. qa-opponent" with "Turn 1", a Log button and a Timer button; a "Terastallize (Ghost)" chip; four enabled move tiles, each with its name, type and power (e.g. Shadow Ball, Ghost · 80) and PP (24/24, 16/16, 8/8, 32/32 in order) in a 2×2 grid; Party and Forfeit buttons below. Nothing clipped or overlapping.
- Top: the battle WebView for the room. The room is fake, so Showdown may show that it doesn't exist; it must not show Showdown's own move or switch buttons, header, chat or ads.

## ChoiceSent
- Bottom: a spinner with "Waiting for your opponent…" and a "Cancel choice" button above the move tiles.
- Top: as in MovesShown.

## PartyOpen
- Bottom: the party list with six Pokémon in request order (Gengar "In battle" first, then Lucario, Landorus-Therian, Ting-Lu, Rotom-Wash, Iron Valiant), each with level and HP. Lucario's card is expanded with item and ability shown as display names ("Life Orb", "Inner Focus", not `lifeorb`), stats, moves and a "Switch in" button. A Back button at the bottom.
- Top: as in MovesShown.

## ForcedSwitch
- Bottom: "Choose a Pokémon to send in" above the party list. Lucario is first and marked "Fainted" with 0 HP; no move tiles and no Forfeit button.
- Top: as in MovesShown.

## TurnTwo
- Bottom: "Turn 2" in the header, a "Terastallize (Ground)" chip and Landorus-Therian's four moves (Earthquake, U-turn, Stealth Rock, Stone Edge), all enabled.
- Top: as in MovesShown.

## LogOpen
- Bottom: the battle log under the header (which keeps the Log and Timer buttons), newest at the bottom and scrolled to the end. It starts with a "Start of battle" heading (the lead Pokémon switching in), then a "Turn 1" heading; a turn with no lines has no heading. Lines are readable sentences, such as "The opposing Dragapult used Draco Meteor." and "Lucario fainted!". Opposing Pokémon carry "The opposing" and ours don't. A Back button at the bottom; no move tiles. Every line type reads as a full sentence with no raw `%` placeholders or protocol IDs: Terastallize ("The opposing Dragapult Terastallized into the Ghost type!"), weather ("The weather is now rain."), a stat boost ("Lucario's Attack rose by 2."), a status ("The opposing Dragapult is afflicted by burn."), damage and heal with sources by name ("hurt by burn", "recovered HP from Leftovers"), a cure ("cured of burn"), and "couldn't move (paralysis)". HP: ours is exact ("100/252 HP"), the opponent's is a percent ("60%"). The panel may need scrolling to see the earliest lines; the end is visible. Pressing Back returns to the move tiles.
- Top: as in MovesShown.
