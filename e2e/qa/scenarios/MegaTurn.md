# MegaTurn

Mega Evolution in a Gen 9 National Dex Doubles battle against qa-opponent (#29), from hand-written
fixtures that start at turn 1 (team preview is skipped). Charizard (Charizardite Y) is offered both
Mega Evolution and Terastallization and picks Mega with Heat Wave. Metagross (Metagrossite) could also
Mega Evolve, but only one Mega is allowed a turn, so it is offered Tera only, and it Terastallizes with
Protect (`/choose move 1 mega, move 4 terastallize`). On turn 2 the log has one merged Mega line, and no
gimmick is offered any more.
Test: `app/src/e2e/kotlin/.../qa/scenarios/MegaTurnScenario.kt`.

## MegaPicked
- Bottom: header with "Turn 1"; the prompt "What will Charizard do?" with no Back; a row of two chips, "Mega Evolve" (picked: filled) and "Terastallize (Fire)" (not picked); Charizard's four move tiles (Heat Wave, Solar Beam, Air Slash, Protect), enabled. How they fare against Kingambit (left) and Garchomp (right): Heat Wave "Left 2× · Right ½×", Solar Beam and Air Slash "Left ½× · Right 1×", nothing on Protect; Party and Forfeit below. Nothing clipped or overlapping.
- Top: the battle WebView for the room. The room is fake, so Showdown may show that it doesn't exist; it must not show Showdown's own move or switch buttons, header, chat or ads.

## PartnerTeraOnly
- Bottom: the prompt "What will Metagross do?" with a Back button at its right; one chip, "Terastallize (Steel)", not picked, and no "Mega Evolve" chip (Charizard is Mega Evolving this turn); Metagross's four move tiles (Iron Head, Zen Headbutt, Bullet Punch, Protect), with "Left ½× · Right 1×" on Iron Head and Bullet Punch, "Left 0× · Right 1×" on Zen Headbutt and nothing on Protect.
- Top: as in MegaPicked.

## MegaLogged
- Bottom: header with "Turn 2"; the log panel, newest at the bottom. "Start of battle" lists the four switch-ins. "Turn 1": "Charizard Mega Evolved into Charizard-Mega-Y with its Charizardite Y!" (one line, with no separate "changed form" line), "The weather is now harsh sunlight.", "Metagross Terastallized into the Steel type!", "Metagross used Protect.", "Charizard used Heat Wave." and the two opposing damage lines (Garchomp 71%, Kingambit 38%). A Back button at the bottom.
- Top: as in MegaPicked.
