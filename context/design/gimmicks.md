# Battle gimmicks

Design for [#29 Mega Evolution](https://github.com/jaydenfont/ThorShowdown/issues/29), part of
[#15 VGC Support](https://github.com/jaydenfont/ThorShowdown/issues/15). Follow-up:
[#43 Dynamax and Z-Moves](https://github.com/jaydenfont/ThorShowdown/issues/43).
Where it fits: [architecture.md](architecture.md). Battle menu: [battle_menu.md](battle_menu.md).
Doubles turns: [doubles.md](doubles.md).

## Purpose

Terastallization was a single `terastallize` flag on a move. Mega Evolution, Ultra Burst, Dynamax and
Z-Moves work the same way on the wire (one word after the move), so they share one model, a
**gimmick**: the request says which ones each active Pokémon may use, the player picks at most one per
move, and the turn draft keeps each kind to once per turn. #29 adds Mega Evolution and Ultra Burst on
top of Terastallization. Dynamax and Z-Moves also replace the move buttons, so they come later (#43).

## Protocol (from the MIT server source, `sim/side.ts`, `sim/pokemon.ts`, `sim/battle-actions.ts`)

```
|request|{"active":[{"moves":[…],"canMegaEvo":true,"canTerastallize":"Fire"}],…}
>> battle-…|/choose move 1 +2 mega, move 2 terastallize|7      one word per move, after the target

|detailschange|p1a: Charizard|Charizard-Mega-Y, L50, M         the new form comes first
|-mega|p1a: Charizard|Charizard|Charizardite Y                  then pokemon, base species, stone
|-burst|p1b: Necrozma|Necrozma|Ultranecrozium Z                 Ultra Burst, the same shape
```

- **Request flags:** `canMegaEvo` and `canUltraBurst` are `true` when allowed; `canTerastallize` is the
  Tera type.
- **Mega X and Y:** `canMegaEvoX` and `canMegaEvoY` exist only in some mods. A Pokémon holds one stone,
  so the standard server only ever sends `canMegaEvo`, and the app reads only that.
- **Limits:** the server allows each kind once per side per turn (`choice.mega`, `choice.ultra`,
  `choice.terastallize`), so one slot may Mega Evolve while the other Terastallizes. Mega is once per
  battle: after it, the request stops offering it.

## Decisions

| Topic | Decision |
|---|---|
| Model | `:showdown-client` has `enum class Gimmick(keyword)`: `MegaEvolve` (`mega`), `UltraBurst` (`ultra`) and `Terastallize` (`terastallize`). `GimmickOption(gimmick, teraType?)` is one the Pokémon may use. `ActivePokemon.gimmicks` turns the request flags into options, in the order they're shown: Mega, Ultra Burst, Tera. |
| Choice | `SlotChoice.Move(slot, target?, gimmick?)` replaces `terastallize: Boolean`. Its word follows the target (`move 1 +2 mega`). |
| Turn rule | Follow the server (the user chose this). `TurnDraft.gimmicks` is the current slot's options without the kinds an earlier slot picked this turn. |
| Screen | Chips, one at a time (the user chose this): "Mega Evolve", "Ultra Burst", "Terastallize (Fire)". Tapping a picked chip clears it, and the pick resets for every slot and turn. Tags: `TestTags.gimmick(Gimmick)`. |
| Log | One merged line (the user chose this): `MegaEvolved(pokemon, species?, stone)` takes the `|detailschange|` just before it for the same Pokémon, so the log reads "The opposing Charizard Mega Evolved into Charizard-Mega-Y with its Charizardite Y!". Ultra Burst does the same. Without that line just before, the species is left out. |
| Field | `|detailschange|` already renames the Pokémon on the `BattleField` (#37), so targets show the Mega's name. |
| Effectiveness | Labels follow the picked chip (#49): `SlotUi.movesByGimmick` holds the moves again for each gimmick that changes a label (Tera Blast under Terastallize; under Mega Evolve and Ultra Burst, whose new ability isn't known yet, Normal moves lose theirs, and so do Fighting moves on Ghost types), and the screen reads `slot.movesWith(gimmick)`. See [type_effectiveness.md](type_effectiveness.md). |
| Out of scope | Dynamax and Z-Moves (#43: they swap the move grid for Max or Z moves with their own targets); Primal Reversion (automatic, logged as a form change). |

## Architecture

```mermaid
flowchart TB
    subgraph client [":showdown-client"]
        REQ["ActivePokemon<br/>canMegaEvo · canUltraBurst · canTerastallize<br/>gimmicks: List&lt;GimmickOption&gt;"]
        G["enum Gimmick<br/>MegaEvolve · UltraBurst · Terastallize"]
        CH["SlotChoice.Move(slot, target?, gimmick?)<br/>move 1 +2 mega"]
        EV["MegaEvolved · UltraBurst events<br/>(-mega, -burst)"]
    end
    subgraph data ["app data"]
        LOG["BattleLog<br/>folds detailschange into MegaEvolved / UltraBurst"]
    end
    subgraph ui ["app UI"]
        SL["SlotUi.gimmicks"]
        TD["TurnDraft.gimmicks<br/>minus kinds used this turn"]
        CHIPS["BattleScreen<br/>GimmickChips (one at a time)"]
        LP["BattleLogPanel wording"]
    end
    REQ --> SL --> TD --> CHIPS
    G --> REQ
    CHIPS -- "ChooseTurn([Move(1, +2, MegaEvolve), …])" --> CH
    EV --> LOG --> LP
```

## Sequence

A doubles turn: slot 1 Mega Evolves, slot 2 Terastallizes.

```mermaid
sequenceDiagram
    participant S as Showdown
    participant SM as SessionManager
    participant B as BattleScreen
    participant VM as GameViewModel
    S-->>SM: |request| {active: [{canMegaEvo, canTerastallize: Fire}, {canMegaEvo, canTerastallize: Water}]}
    SM-->>B: slots[0].gimmicks = [Mega, Tera Fire]
    B->>B: chip "Mega Evolve", then Heat Wave → pick Move(1, gimmick = MegaEvolve)
    Note over B: TurnDraft.gimmicks for slot 2: [Tera Water] (Mega used this turn)
    B->>B: chip "Terastallize (Water)", Protect → pick Move(4, gimmick = Terastallize)
    B->>VM: ChooseTurn([Move(1, MegaEvolve), Move(4, Terastallize)])
    VM->>SM: chooseTurn → /choose move 1 mega, move 4 terastallize|7
    S-->>SM: |detailschange|p1a: Charizard|Charizard-Mega-Y, L50, M
    S-->>SM: |-mega|p1a: Charizard|Charizard|Charizardite Y
    Note over SM: log: "Charizard Mega Evolved into Charizard-Mega-Y with its Charizardite Y!"
```

## Code

```kotlin
// :showdown-client
public enum class Gimmick(internal val keyword: String) {
    MegaEvolve("mega"), UltraBurst("ultra"), Terastallize("terastallize"),
}
public data class GimmickOption(val gimmick: Gimmick, val teraType: String? = null)

ActivePokemon(canMegaEvo = true, canTerastallize = "Fire").gimmicks
// [GimmickOption(MegaEvolve), GimmickOption(Terastallize, "Fire")]
Choice.Actions(listOf(SlotChoice.Move(1, TargetLoc.foe(2), Gimmick.MegaEvolve), SlotChoice.Pass))
    .toProtocol()  // "move 1 +2 mega, pass"

// app UI
val gimmicks: List<GimmickOption>  // TurnDraft
    get() {
        val used = picks.mapNotNull { (it as? SlotChoice.Move)?.gimmick }.toSet()
        return current?.gimmicks.orEmpty().filterNot { it.gimmick in used }
    }

// app data: the form change just before is folded in
is ShowdownEvent.MegaEvolved ->
    withFormeChange(event.pokemon) { species -> BattleLogEntry.MegaEvolved(event.pokemon, species, event.stone) }
```

## Testing

- `:showdown-client`: `ChoiceTest` (Mega after the target, Ultra Burst, Tera), `RequestParsingTest`
  (Mega and Tera offered in order, Ultra Burst, none), `BattleLineParserTest` (`-mega`, `-burst`, a
  `-mega` without its stone stays `Unparsed`).
- App JVM: `TurnDraftTest` (Tera once per turn, Mega in one slot still leaves Tera for the other, Back
  offers Mega again), `BattleUiStateTest` (Mega and Tera offered, none once the choice is sent),
  `BattleLogTest` (the form change is folded into the Mega and Ultra Burst entries, and kept when it's
  another Pokémon's), `BattleLogUiTest`.
- QA: `MegaTurn` (new, [e2e/qa/scenarios/MegaTurn.md](../../e2e/qa/scenarios/MegaTurn.md)): a Gen 9
  National Dex Doubles battle (`mega-*.txt` fixtures, room `battle-gen9nationaldexdoubles-qa3`, starting at
  turn 1). Charizard is offered Mega and Tera and picks Mega, and Metagross is then offered Tera only:
  `/choose move 1 mega, move 4 terastallize`. Turn 2 offers no gimmick, and the log has the merged Mega
  line. VGC Reg I doesn't allow Megas, so this is a new scenario, not part of `DoublesTurn`, which still
  picks Tera through the same chip (`TestTags.gimmick`).
