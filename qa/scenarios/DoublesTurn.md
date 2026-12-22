# DoublesTurn

A VGC doubles battle against qa-opponent (#28), from hand-written fixtures. Bring Gholdengo, Amoonguss,
Rillaboom and Incineroar (`/choose team 1,2,3,5`). On turn 1 Gholdengo aims Shadow Ball at Garchomp,
then Back returns to Gholdengo, which Terastallizes into Make It Rain instead. Amoonguss aims Spore at
Incineroar, and both are sent as one choice (`/choose move 1 terastallize, move 1 +2`). On a later turn
(the fixture skips ahead, so our Incineroar has already fainted) Gholdengo and Amoonguss both faint with
only Rillaboom left: the first slot switches it in and the second passes (`/choose switch 3, pass`).
Test: `app/src/androidTest/.../qa/scenarios/DoublesTurnScenario.kt`.

## FourPicked
- Bottom: the header "qa-player vs. qa-opponent", "Choose 4 Pokémon to bring, in order. The first one leads.", the line "Opponent: Garchomp · Incineroar · Tornadus · Iron Hands · Farigiraf · Ogerpon", and our six as cards in two columns, all Lv. 50 (Gholdengo, Amoonguss, Rillaboom, Urshifu-Rapid-Strike, Incineroar, Flutter Mane). Gholdengo, Amoonguss, Rillaboom and Incineroar are highlighted and numbered 1 to 4; Urshifu and Flutter Mane are not. Confirm is enabled. Nothing clipped or overlapping.
- Top: the battle WebView for the room. The room is fake, so Showdown may show that it doesn't exist; it must not show Showdown's own team preview, move or switch buttons, header, chat or ads.

## FirstSlot
- Bottom: header with "Turn 1"; the prompt "What will Gholdengo do?" with no Back button next to it; a "Terastallize (Steel)" chip; Gholdengo's four move tiles (Make It Rain, Shadow Ball, Nasty Plot, Protect) with type, power and PP, all enabled; Party and Forfeit buttons below. Nothing clipped or overlapping.
- Top: as in FourPicked.

## TargetPicker
- Bottom: the prompt "What will Gholdengo do?" (no Back), then "Use Shadow Ball on…" with two rows of buttons laid out as the field looks: on top "Incineroar (foe, left)" and "Garchomp (foe, right)"; below, an empty space on the left and "Amoonguss (ally, right)" on the right. All three enabled. A Back button at the bottom. No move tiles or Tera chip. Nothing clipped or overlapping.
- Top: as in FourPicked.

## SecondSlot
- Bottom: the prompt "What will Amoonguss do?" with a Back button at its right; a "Terastallize (Water)" chip (Gholdengo didn't Terastallize); Amoonguss's four move tiles (Spore, Rage Powder, Pollen Puff, Protect), enabled; Party and Forfeit below.
- Top: as in FourPicked.

## PartyForSecondSlot
- Bottom: "Choose a Pokémon to replace Amoonguss" above the party list in request order (Gholdengo and Amoonguss "In battle", then Rillaboom and Incineroar), and a Back button at the bottom.
- Top: as in FourPicked.

## TeraTaken
- Bottom: as in SecondSlot, but with no Terastallize chip: Gholdengo is Terastallizing this turn, and only one Pokémon can.
- Top: as in FourPicked.

## SecondTargetPicker
- Bottom: the prompt "What will Amoonguss do?" with **no** Back next to it (the picker's own Back is the only one), then "Use Spore on…": on top "Incineroar (foe, left)" and "Garchomp (foe, right)"; below, "Gholdengo (ally, left)" on the left and an empty space on the right. A Back button at the bottom.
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
