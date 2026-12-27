# DoublesTurn

A VGC doubles battle against qa-opponent (#28), from hand-written fixtures. Bring Gholdengo, Amoonguss,
Rillaboom and Incineroar (`/choose team 1,2,3,5`). On turn 1 Gholdengo aims Shadow Ball at Garchomp,
then Back returns to Gholdengo, which Terastallizes into Make It Rain instead. Amoonguss aims Spore at
Farigiraf, and both are sent as one choice (`/choose move 1 terastallize, move 1 +2`). On a later turn
(the fixture skips ahead, so our Incineroar has already fainted) Gholdengo and Amoonguss both faint with
only Rillaboom left: the first slot switches it in and the second passes (`/choose switch 3, pass`).
Then (#37) the opponent's Farigiraf uses Ally Switch, so the target picker shows Garchomp on the left;
Rillaboom aims Wood Hammer at it (`/choose move 3 +2, pass`). Next turn the opponent's Tatsugiri
commands their Dondozo: Tatsugiri is still a target, labelled "commanding", and the log says so.
Rillaboom aims at Tatsugiri anyway (`/choose move 3 +1, pass`).
Test: `app/src/e2e/kotlin/.../qa/scenarios/DoublesTurnScenario.kt`.

## FourPicked
- Bottom: the header "qa-player vs. qa-opponent", "Choose 4 Pokémon to bring, in order. The first one leads.", the line "Opponent: Garchomp · Incineroar · Tatsugiri · Dondozo · Farigiraf · Ogerpon", and our six as cards in two columns, all Lv. 50 (Gholdengo, Amoonguss, Rillaboom, Urshifu-Rapid-Strike, Incineroar, Flutter Mane). Gholdengo, Amoonguss, Rillaboom and Incineroar are highlighted and numbered 1 to 4; Urshifu and Flutter Mane are not. Confirm is enabled. Nothing clipped or overlapping.
- Top: the battle WebView for the room. The room is fake, so Showdown may show that it doesn't exist; it must not show Showdown's own team preview, move or switch buttons, header, chat or ads.

## FirstSlot
- Bottom: header with "Turn 1"; the prompt "What will Gholdengo do?" with no Back button next to it; a "Terastallize (Steel)" chip; Gholdengo's four move tiles (Make It Rain, Shadow Ball, Nasty Plot, Protect) with type, power and PP, all enabled. Between power and PP, how each fares against Farigiraf (left) and Garchomp (right): Make It Rain "Left 1× · Right 1×", Shadow Ball "Left 0× · Right 1×", nothing on Nasty Plot and Protect. Party and Forfeit buttons below. Nothing clipped or overlapping.
- Top: as in FourPicked.

## TargetPicker
- Bottom: the prompt "What will Gholdengo do?" (no Back), then "Use Shadow Ball on…" with two rows of buttons laid out as the field looks: on top "Farigiraf (foe, left)" and "Garchomp (foe, right)"; below, an empty space on the left and "Amoonguss (ally, right)" on the right. Each has its effectiveness on a second line: Farigiraf "0× no effect", Garchomp and Amoonguss "1× neutral". All three enabled. A Back button at the bottom. No move tiles or Tera chip. Nothing clipped or overlapping.
- Top: as in FourPicked.

## SecondSlot
- Bottom: the prompt "What will Amoonguss do?" with a Back button at its right; a "Terastallize (Water)" chip (Gholdengo didn't Terastallize); Amoonguss's four move tiles (Spore, Rage Powder, Pollen Puff, Protect), enabled, with "Left 2× · Right 1×" on Pollen Puff and no effectiveness on the other three; Party and Forfeit below.
- Top: as in FourPicked.

## PartyForSecondSlot
- Bottom: "Choose a Pokémon to replace Amoonguss" above the party list in request order (Gholdengo and Amoonguss "In battle", then Rillaboom and Incineroar), and a Back button at the bottom.
- Top: as in FourPicked.

## TeraTaken
- Bottom: as in SecondSlot, but with no Terastallize chip: Gholdengo is Terastallizing this turn, and only one Pokémon can.
- Top: as in FourPicked.

## SecondTargetPicker
- Bottom: the prompt "What will Amoonguss do?" with **no** Back next to it (the picker's own Back is the only one), then "Use Spore on…": on top "Farigiraf (foe, left)" and "Garchomp (foe, right)"; below, "Gholdengo (ally, left)" on the left and an empty space on the right. No effectiveness on any of them (Spore is a status move). A Back button at the bottom.
- Top: as in FourPicked.

## ChoiceSent
- Bottom: a spinner with "Waiting for your opponent…" and a "Cancel choice" button; below it the first slot's moves (Gholdengo's), greyed out; no slot prompt, no Tera chip.
- Top: as in FourPicked.

## ReplaceFirst
- Bottom: the header still says "Turn 1" (the fixture skips the turns in between). "Choose a Pokémon to replace Gholdengo" with no Back button; the party in request order: Gholdengo and Amoonguss "Fainted", Rillaboom with full HP, Incineroar "Fainted"; a "Send no one" button at the bottom (only one Pokémon is left for two slots).
- Top: as in FourPicked.

## PassOnly
- Bottom: "Choose a Pokémon to replace Amoonguss" with a Back button at its right; the same party list, Rillaboom's card expanded with item, ability, stats and moves but no "Switch in" button (the first slot already sends it in); the "Send no one" button at the bottom.
- Top: as in FourPicked.

## SwappedTargets
- Bottom: header with "Turn 3"; the prompt "What will Rillaboom do?" (no Back: Amoonguss's fainted slot passes on its own), then "Use Wood Hammer on…": on top "Garchomp (foe, left)" and "Farigiraf (foe, right)", swapped from turn 1 by Ally Switch; below, "Amoonguss (ally, right)" greyed out (fainted) and an empty space on the left. Garchomp and Farigiraf say "1× neutral" on a second line; Amoonguss has no effectiveness. A Back button at the bottom. Nothing clipped or overlapping.
- Top: as in FourPicked.

## CommandingTarget
- Bottom: header with "Turn 4"; the prompt "What will Rillaboom do?", then "Use Wood Hammer on…": on top "Dondozo (foe, left)" and "Tatsugiri (foe, right, commanding)", both enabled; below, "Amoonguss (ally, right)" greyed out. Dondozo says "2× super effective" on a second line; Tatsugiri (moves aimed at it fail) and Amoonguss have no effectiveness. A Back button at the bottom. The longer Tatsugiri label fits its button (no clipping).
- Top: as in FourPicked.

## CommanderLogged
- Bottom: the log panel, newest at the bottom. "Turn 2": "The opposing Farigiraf used Ally Switch.", "The opposing Farigiraf switched places with its ally.", then Rillaboom's Wood Hammer hitting Farigiraf (55%) and its recoil (140/175 HP). "Turn 3": "The opposing Tatsugiri switched in.", "The opposing Dondozo switched in.", "The opposing Tatsugiri is now commanding its ally Dondozo.", "Rillaboom used Wood Hammer.", Dondozo at 85% and the recoil (125/175 HP). Earlier lines are scrolled off the top. A Back button at the bottom.
- Top: as in FourPicked.
