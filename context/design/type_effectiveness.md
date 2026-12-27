# Type effectiveness

Design for [#49 Show type effectiveness in move selection screen](https://github.com/jaydenfont/ThorShowdown/issues/49).
Where it fits: [architecture.md](architecture.md). Battle menu: [battle_menu.md](battle_menu.md).
Two foes and targets: [doubles.md](doubles.md). Chips: [gimmicks.md](gimmicks.md).

## Purpose

While choosing a move, the player sees how effective it is against each opposing Pokémon, from what the
battle has shown publicly. Only types count: the target's ability and item are
[#56](https://github.com/jaydenfont/ThorShowdown/issues/56), and moves with unusual type rules, which get no
label here, are [#59](https://github.com/jaydenfont/ThorShowdown/issues/59).

## What the player sees

Words are chosen from the multiplier. The number shown is always the exact multiplier. One-hit KO moves
(Fissure, Guillotine, Horn Drill, Sheer Cold) show words in place of a multiplier.

| Multiplier | Label |
|---|---|
| 4× or more (4×, 8×, 16×…) | `4× extremely effective` |
| 2× | `2× super effective` |
| 1× | `1× neutral` |
| ½× | `½× not very effective` |
| ¼× or less (¼×, ⅛×, 1/16×…) | `¼× mostly ineffective` |
| 0× | `0× no effect` |
| None: a one-hit KO move the target's types don't stop | `one-hit knockout` |

- **Singles tile:** the full label on its own line, between "Type · Power" and PP.
- **Doubles tile:** short forms only, left foe then right foe: `Left 2× · Right ½×`. The short form is the multiplier, or `OHKO` for a one-hit knockout: `Left OHKO · Right 0×`. A foe without a label is left out: `Right ½×`.
- **Target picker:** the full label on a second line of each target button, foes and ally.
- **Long-press details:** every Physical or Special move adds "Effectiveness is by type only. The target's ability, item and other effects aren't counted."
- Text only, `bodySmall`, one line with ellipsis, in the tile's existing content color.
- A tile always has room for its label: when the screen is short of height the battle menu scrolls instead of squeezing the tiles ([battle_menu.md](battle_menu.md#layout)).
- Disabled moves and the greyed-out tiles shown while waiting keep their labels.
- "No label" means no text and no placeholder.

The type printed on a tile stays the bundled one, so a Pixilate Hyper Voice still reads "Normal · 90" while
its label is worked out as Fairy.

## Decisions

| Topic | Decision |
|---|---|
| Wording | The exact multiplier plus words, neutral included, text only (the user chose this). |
| Doubles | Both foes on the tile in short form, so spread moves are labelled too; full labels in the target picker, ally included (the user chose this). |
| What counts | Types only, with a note saying so in the details (the user chose this). Our own type-changing abilities, Scrappy and Mind's Eye do count, because the request tells us them. |
| One-hit KO moves | Say "one-hit knockout" unless the target's types stop them (the user chose this). |
| When unsure | No label rather than a guess: unknown species, types or generation, Inverse battles, and the moves left to #59. |
| Where the rules live | A pure `EffectivenessCalculator` in the app's data layer, which knows nothing about slots or positions, so #56 and #23 can use it. `:showdown-client` stays protocol only. |
| Older generations | `:tools` resolves what each generation inherits, so the app does plain lookups. |
| Move flags | Read from the server's source, so a new type-varying move gets no label, not a wrong one, when the data is regenerated. |
| Field | Typing stays "of this species" until a line names types, which keeps `BattleField` independent of the dex. |
| Chips | `SlotUi.movesByGimmick` is built with the state, so the screen holds no rules. |

## Architecture

```mermaid
flowchart TB
    subgraph tools [":tools (run by hand)"]
        TG["TypeDataGenerator<br/>pokedex.ts · typechart.ts · gen mods"]
        MG["MoveDataGenerator<br/>+ typeVaries · fixedDamage · oneHitKo · sound"]
    end
    subgraph client [":showdown-client"]
        P["ProtocolParser / BattleLineParser<br/>gen · rule · -start · -end · -transform<br/>switch: tera"]
    end
    subgraph data ["app data"]
        J[("assets/data/types.json")]
        TD["TypeDex → TypeData"]
        F["BattleField<br/>FieldPokemon.typing: FieldTyping"]
        S["BattleSession<br/>generation · inverse"]
        E["EffectivenessCalculator<br/>BattleTypes · AttackingType"]
    end
    subgraph ui ["app UI"]
        B["SlotsBuilder<br/>MoveButton.foes · TargetOption.effectiveness<br/>SlotUi.movesByGimmick"]
        FE["FieldEffectiveness<br/>who uses the move, who is where"]
        X["EffectivenessLabel"]
        SC["BattleScreen<br/>tile · target picker · details"]
    end
    TG --> J --> TD --> E
    MG -- moves.json --> B
    P --> F & S
    F & S --> FE
    B -- "onFoes · onTarget" --> FE
    FE -- "of(move, user, target)" --> E
    B --> SC
    X --> SC
```

## Sequence

A doubles turn: Charizard's Heat Wave against Garchomp and Kingambit, then Garchomp Terastallizes.

```mermaid
sequenceDiagram
    participant S as Showdown
    participant SM as SessionManager
    participant VM as GameViewModel
    participant B as SlotsBuilder
    participant E as FieldEffectiveness +<br/>EffectivenessCalculator
    participant UI as BattleScreen
    S-->>SM: |gen|9
    Note over SM: session.generation = 9
    S-->>SM: |request| (our moves, ability)
    S-->>SM: |switch|p2a: Garchomp · |switch|p2b: Kingambit
    Note over SM: field typing: OfSpecies(...)
    SM-->>VM: sessions
    VM->>B: BattleUiState.from(session, ..., typeData)
    B->>E: onFoes(Heat Wave, position 1)
    E-->>B: column 1: Multiplier(1), column 2: Multiplier(-1)
    B-->>UI: tile "Left 2× · Right ½×"
    S-->>SM: |-terastallize|p2a: Garchomp|Steel
    Note over SM: typing.tera = Steel
    SM-->>UI: tile "Left 2× · Right 2×"
```

## Bundled data

`:tools:generateMoveData` writes `app/src/main/assets/data/types.json` (`TypeDataGenerator`) next to
`moves.json`. All sources are in the MIT server repo smogon/pokemon-showdown:

- `data/pokedex.ts`, and `data/mods/genN/pokedex.ts` for N = 8, 7, 6, 5, 4, 2, 1 (gen 3 has none)
- `data/typechart.ts`, and `data/mods/genN/typechart.ts` for N = 8, 6, 5, 2, 1 (gens 7, 4 and 3 have none)
- `data/mods/genN/moves.ts` for N = 8 down to 1, only for its `type:` overrides

A missing expected file or a failed download stops the tool.

The generator resolves inheritance, so the app doesn't have to. Generation N starts from N+1 and applies
its own overrides; generation 9 is the base files.

```json
{
  "species": { "garchomp": ["Dragon", "Ground"] },
  "generations": {
    "9": { "chart": { "Dragon": { "Ice": "weak", "Fire": "resists", "Fairy": "weak" }, "Stellar": {} } },
    "5": { "chart": {}, "species": { "clefable": ["Normal"] }, "moves": { "charm": "Normal" } }
  }
}
```

The example is shortened: every generation from 1 to 9 is present, each with its full chart.

- `species`: Showdown ID → current types. An entry without `types` takes those of its `baseSpecies`, and every `cosmeticFormes` name gets an entry with its species' types (e.g. `burmysandy`, `unownb`).
- `chart`: defending type → attacking type → `weak`, `resists` or `immune` (`damageTaken` 1, 2, 3). Neutral pairs are omitted. Lowercase keys such as `par` or `sandstorm` aren't types and are dropped.
- Every type of that generation has a chart entry, even an empty one. Types marked `isNonstandard: 'Future'` in that generation are left out as defenders and attackers. An override's `damageTaken` replaces the inherited one whole; an override without it keeps the inherited one.
- `species` and `moves` inside a generation hold only what differs from generation 9, with inheritance applied (gen 4 also contains gen 5's overrides).

`moves.json` has four optional booleans per move, written only when true:

| Field | True when the move's block has, at its own level (two tabs) |
|---|---|
| `typeVaries` | an `onModifyType(` function |
| `fixedDamage` | `damage:` or `damageCallback(` |
| `oneHitKo` | `ohko:` (its value is `true`, or `'Ice'` for Sheer Cold) |
| `sound` | `sound: 1` in its `flags: { … }` line |

`AssetTypeDex` loads `types.json` once in the background, like `AssetMoveDex`.

## Types on the field

`FieldPokemon.typing` holds a base, an added type and a Tera type. `BattleField.handle` updates it:

| Event | New typing |
|---|---|
| `Switched` | `OfSpecies(species)`, no added type, `tera = event.teraType` |
| `FormeChanged` | `OfSpecies(new species)`, added cleared, tera kept |
| `IllusionEnded` | if base is `OfSpecies`, the real species; otherwise base kept. Added and tera kept |
| `Terastallized` | tera set, added cleared, base kept |
| `EffectStarted` `typechange` with a detail | `Named(detail split on "/")`, added cleared |
| `EffectStarted` `typechange` without a detail (Reflect Type) | from `of`: `Named([tera])` if it has a non-Stellar tera, else its base; plus its added type. No `of`, or nobody there: `Unknown`, added cleared |
| `EffectStarted` `typeadd` | added = detail (replacing an earlier one); ignored without a detail |
| `EffectEnded` `typechange` (Mimicry) | `OfSpecies(current species)`, added cleared |
| `Transformed` | base and added copied from `into`'s position, own tera kept; `Unknown` if nobody is there. `species` doesn't change |

Other effects return the same `BattleField` instance, because `SessionManager.addToLog` relies on `===`.
Ally Switch and fainting carry the typing along unchanged.

`BattleSession.generation` comes from `|gen|` and `BattleSession.inverse` from a `|rule|` starting with
`Inverse Mod`. A rejoin replays both lines, so nothing is saved.

## The calculation

**Target types.** A non-Stellar tera gives just that type. Otherwise the base types plus the added type;
`OfSpecies` looks up `toId(species)` in the generation's overrides, then in `species`. An unknown species
or `Unknown` base gives null. A Stellar tera keeps the base types. A defending type missing from the
chart (such as `???`) counts as neutral.

**No label (null), checked first:**

- no generation, a generation not in the data, or `inverse`
- a Status move
- Struggle, Bide, Future Sight, Doom Desire, Synchronoise; Beat Up before generation 5 (all left to [#59](https://github.com/jaydenfont/ThorShowdown/issues/59))
- a `fixedDamage` move in generation 1 (several ignore immunity there; one-hit KO moves don't, so they keep their label)

**Attacking type.** "Terastallized" means `typing.tera` is set or the picked gimmick is Terastallize; the
Tera type is the chip's `teraType`, else `typing.tera`.

1. Start from the generation's move override, else `info.type`. If `typeVaries`, replace it:

| Move | Type |
|---|---|
| Tera Blast | the Tera type if Terastallized, else Normal |
| Tera Starstorm | Stellar for Terapagos-Stellar, or Terapagos-Terastal with Terastallize picked; else Normal |
| Ivy Cudgel | Ogerpon and Ogerpon-Teal-Tera Grass, -Wellspring(-Tera) Water, -Hearthflame(-Tera) Fire, -Cornerstone(-Tera) Rock; any other user null |
| Raging Bull | Tauros-Paldea-Combat Fighting, -Blaze Fire, -Aqua Water; any other user null |
| Aura Wheel | Morpeko Electric, Morpeko-Hangry Dark; any other user null |
| Revelation Dance | the Tera type if Terastallized and not Stellar; else the user's first base type (the second if the first is `???`) |
| Hidden Power | the word after "Hidden Power" in the request's name ("Hidden Power Fire 60") if it is a type, else null |
| any other (Weather Ball, Terrain Pulse, Judgment, Multi-Attack, Techno Blast, Natural Gift, future moves) | null (#59) |

2. Then the user's own ability:

| Ability | Effect |
|---|---|
| Aerilate, Pixilate, Refrigerate, Galvanize, Dragonize | a Normal move becomes Flying, Fairy, Ice, Electric, Dragon |
| Normalize | any move becomes Normal |
| Liquid Voice | a `sound` move becomes Water |

The first two rows don't apply to Tera Blast when Terastallized, Revelation Dance, or moves already
null. Normalize also skips Hidden Power.

3. With Mega Evolve or Ultra Burst picked, the current ability counts for nothing, because the new form's ability replaces it before the move is used. Step 2 and the Scrappy / Mind's Eye exception below are skipped, and the move is judged by its type from step 1:

| Type from step 1 | Label |
|---|---|
| Normal, including Guillotine and Horn Drill | null: the new form may retype it (Aerilate, Pixilate and others) or have Scrappy |
| Fighting, and a target type is immune | null: the new form may have Scrappy (Mega Lopunny), or have lost it (Mega Kangaskhan) |
| Anything else | as usual, from that type. No Mega or Ultra Burst form in the Showdown data has Normalize or Liquid Voice |

Without a chip, and once the Pokémon has Mega Evolved, the ability in the request counts as before. The null cases are left to #59.

An attacking type that isn't in the generation's chart gives null.

**Multiplier.** A Stellar attack is exponent 1 against a Terastallized target and 0 otherwise. For
others, sum over the target's types: weak +1, resists −1. Any immune type gives `NoEffect`, except:

- our Scrappy or Mind's Eye ignores Normal and Fighting immunities (not with Mega Evolve or Ultra Burst picked, step 3)
- Nihil Light ignores the Dragon immunity
- an ignored immunity adds 0; the other types still count

Special moves:

- Freeze-Dry: Water counts +1.
- Flying Press: immunity is checked for its own type only; each of the target's types also adds its weak/resist value against Flying (an immunity there adds 0).
- Thousand Arrows: while it is a Ground move, a target with the Flying type is exponent 0; otherwise normal. Retyped by our ability (Normalize), it follows the usual rules for its new type.
- `fixedDamage` moves: `NoEffect` or null, never a multiplier.
- `oneHitKo` moves: `NoEffect` or `OneHitKnockout`, never a multiplier, in every generation including 1. Immunity uses the attacking type worked out above, so our Scrappy lets Guillotine hit a Ghost type. Weaknesses and resistances don't matter.
- Sheer Cold is also `NoEffect` on an Ice type from generation 7, whatever its attacking type became. Before that, an Ice type gives `OneHitKnockout`.

## Filling the menu

`BattleUiState.from(..., typeData)` passes the type data to `SlotsBuilder`, which asks `FieldEffectiveness`
(the only place that knows both positions and rules):

- **Foes** come from `session.field`. No label for an empty position, a fainted Pokémon, or a commanding one (moves aimed at it fail).
- `foes` is filled for every damaging move except those with target `AdjacentAlly`, `AdjacentAllyOrSelf`, `Allies`, `AllySide` or `AllyTeam`. `MoveTarget.Unknown` does count: a locked move arrives without a target.
- **Ally target:** typing from our field position. If our ally's ability is Illusion and its base is `OfSpecies`, use the request's species, since the field shows the disguise. Pollen Puff on an ally has no label, because it heals.
- **User:** species and typing from our field position (the request doesn't show temporary forms such as Morpeko-Hangry), or the request's species if the position is empty. Ability from the request: `ability`, or `baseAbility` when that is empty.
- A move with no `info` has no label.

A `|request|` can arrive just before the lines of the turn that led to it. Labels then correct
themselves when those lines arrive; no special handling.

`SlotUi.movesByGimmick` holds the moves again for each chip that changes any label, and
`movesWith(gimmick)` falls back to `moves`.

## Code

```kotlin
// app data: what the battle has shown
data class FieldTyping(val base: BaseTyping, val added: String? = null, val tera: String? = null)
sealed interface BaseTyping {
    data class OfSpecies(val species: String) : BaseTyping
    data class Named(val types: List<String>) : BaseTyping
    data object Unknown : BaseTyping
}

// app data: the calculation
sealed interface Effectiveness {
    data object NoEffect : Effectiveness
    data class Multiplier(val exponent: Int) : Effectiveness  // 2^exponent: 1 is 2×, 0 is 1×, -2 is ¼×
    data object OneHitKnockout : Effectiveness
}

val calculator = EffectivenessCalculator(typeDex.types.value, session.generation, session.inverse)
calculator.of(
    UsedMove("icebeam", "Ice Beam", moves.getValue("icebeam")),
    MoveUser(species = "Starmie", typing = null, ability = "naturalcure"),
    FieldTyping(BaseTyping.OfSpecies("Garchomp")),
)  // Multiplier(2): "4× extremely effective"

// app UI
data class FoeEffectiveness(val column: Int, val effectiveness: Effectiveness)  // MoveButton.foes, left to right
slot.movesWith(gimmick)  // the tiles to draw with that chip picked
```

## Failure behavior and security

- A missing or broken `types.json` is logged once by `AssetTypeDex`, and no labels appear. Choosing moves is unaffected.
- Server text is used only for lookups and display. Unknown types, species, effects and generations give no label and never throw.
- Only public battle lines and our own request are read, so nothing hidden is shown. A disguised Zoroark is judged by its disguise until `|replace|`.
- No new permission, network call at runtime, or stored data.

## Known limits

- Effects such as Foresight, Miracle Eye, Gravity, Tar Shot, Smack Down, Ring Target and suppressed
  abilities (Neutralizing Gas) aren't counted.
- A few fan-made formats change species' types without announcing it, so labels there can be wrong.
- `one-hit knockout` says what the move does if it lands: it is still shown when the target's higher level
  (or, in generation 1, higher Speed) or Sturdy would make it fail.
- The new form's ability isn't known before Mega Evolving, so under the Mega Evolve and Ultra Burst chips Normal moves lose their label, and so do Fighting moves on Ghost types (#59).

## For the opponent's team (#23)

It can reuse `TypeDex`, `FieldTyping`, `EffectivenessCalculator` and the new events. Typing is kept only for
active positions, so remembering a benched Pokémon's Tera is #23's work.

## Testing

- `:tools`: `TypeDataGeneratorTest` (inheritance, cosmetic forms, dropped keys, `Future` types),
  `MoveDataGeneratorTest` (the four flags).
- `:showdown-client`: `BattleLineParserTest`, `ProtocolParserTest` (the new lines, malformed ones stay
  `Unparsed`), `RequestParsingTest` (`baseAbility`).
- App JVM: `TypeDataTest` (the real bundled file), `BattleFieldTest` (each row of the typing table),
  `SessionManagerTest` (generation and Inverse, also after a rejoin), `EffectivenessCalculatorTest` (against
  the real `types.json` and `moves.json`), `BattleUiStateTest` and `BattleUiStateDoublesTest` (foes, targets,
  chips), `EffectivenessLabelTest` (wording, read from `strings.xml`).
- QA: labels are checked at the existing checkpoints of `BattleTurn`, `DoublesTurn` and `MegaTurn`
  ([e2e/qa/scenarios](../../e2e/qa/scenarios)).
- By hand: the note in the long-press details.
