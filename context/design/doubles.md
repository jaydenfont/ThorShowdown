# Doubles

Design for [#28 Doubles choices and target selection](https://github.com/jaydenfont/ThorShowdown/issues/28)
and [#37 Ally Switch, Commander and other position/identity changes](https://github.com/jaydenfont/ThorShowdown/issues/37),
part of [#15 VGC Support](https://github.com/jaydenfont/ThorShowdown/issues/15).
Where it fits: [architecture.md](architecture.md). Battle menu: [battle_menu.md](battle_menu.md).
Battle flow: [battle_sequence.txt](battle_sequence.txt).

## Purpose

Until #28 the battle menu played singles only: one active Pokémon, one move or switch sent at once,
and doubles formats were disabled in the format picker. In doubles (VGC, Random Doubles, 2v2) the
server asks for both active slots in one `|request|` and wants both answers in one `/choose`, with a
target for every single-target move. The bottom screen now takes the player through the slots one
at a time, asks for a target when the move needs one, and sends the turn after the last slot.
Triples, multi and free-for-all stay unsupported.

## Protocol (from the MIT server source, `sim/side.ts` and `sim/battle.ts`)

```
|request|{"active":[{…moves with "target"…},{…}],"side":{…},"rqid":7}
>> battle-…|/choose move 1 +2 terastallize, switch 3|7       one action per slot, left to right, ", " between
>> battle-…|/choose pass, switch 4|8                         forced switch for slot 2 only (forceSwitch [false,true])

Target locations (the server's numbering):
   +2  +1        the opponent's side, as we see it: +1 is across from our -2
   -1  -2        our side, left to right
```

- Only `normal`, `any`, `adjacentAlly`, `adjacentAllyOrSelf` and `adjacentFoe` moves take a target. The
  server requires one when two or more Pokémon are active and rejects one for any other move type.
- The target comes before `terastallize`. Only one Pokémon a side Terastallizes a turn.
- A move request auto-passes fainted slots. A switch request auto-passes slots without `switchFlag`;
  a flagged slot may `pass` only when the bench can't fill every flagged slot.

## Decisions

| Topic | Decision |
|---|---|
| Formats | Doubles only. `FormatSupport` is `Playable` or `Unsupported` (triples, multi, free-for-all, matched as whole words in the name and section). VGC, Random Doubles and 2v2 are playable. |
| Choice API | Typed per slot (the user chose this). `SlotChoice` is `Move(slot, target?, gimmick?)` (a `terastallize` flag until #29, see [gimmicks.md](gimmicks.md)), `Switch(slot)` or `Pass`. `Choice.Actions(List<SlotChoice>)` replaces `Choice.Move` and `Choice.Switch`, so singles sends a one-item list. `Team`, `Default` and `Undo` are unchanged. |
| Targets | `MoveSlot.target: MoveTarget`, parsed from the request (`Unknown`, logged, for a name the app doesn't know). `MoveTarget.validTargets(ourSlot, slotsPerSide)` is a port of the server's `validTargetLoc` (MIT, noted in `THIRD_PARTY.md`); it's empty for moves that don't take a target and in singles. `TargetLoc` is the server's signed number (`+1`, `-2`). |
| Naming targets | Track the field (the user chose this). `BattleSession.field: BattleField` keeps who is in each position from `\|switch\|`, `\|drag\|` and `\|faint\|`, because the request only describes our side. Our own positions are named from the request. A position nobody has entered, or whose Pokémon fainted, is shown greyed out. |
| UI state | `BattleUiState.slots: List<SlotUi>` replaces `moves` and `teraType`: one per active position, with species, `SlotMode` (`Choose`, `Switch`, `Pass`), moves (each with its `TargetOption`s), Tera type and whether it can switch. `party` stays. |
| Turn flow | Send after the last slot (the user chose this). The pure `TurnDraft` (screen state) holds the picks: `Pass` slots are filled automatically, Back takes back the last pick the player made, one Tera per turn, a benched Pokémon can be switched in by one slot only, and Pass is offered on a forced switch only when the bench is short. Picking for the last slot sends the whole turn. After sending, Cancel choice (the server's undo) takes back both slots. |
| Screen | In doubles a prompt names the slot ("What will Gholdengo do?") with Back. A move that needs a target opens the target picker in place of the moves: the opponent's side on top, ours below, each left to right as on the field ("Garchomp (foe, right)"). A forced switch names the Pokémon being replaced, and so does the Party panel when switching by choice. While the target picker is open, only its own Back is shown (not the slot's). When the screen is short of height the prompt, title and target buttons scroll, but the picker's Back stays at the bottom ([battle_menu.md](battle_menu.md#layout)). Singles looks as before. |
| Effectiveness | #49: a tile shows both foes in short form, `Left 2× · Right ½×`, leaving out one without a label, and each target button has the full label on a second line (`TargetOption.effectiveness`, `MoveButton.foes`). Empty, fainted and commanding targets have none. See [type_effectiveness.md](type_effectiveness.md). |
| Action | `UserAction.ChooseTurn(List<SlotChoice>)` replaces `ChooseMove` and `SwitchTo` → `ShowdownRepository.chooseTurn` → `SessionManager.chooseTurn` → `client.choose(room, Choice.Actions(…), rqid)`, through the same claim-once path as before. |
| Out of scope | Triples, multi, free-for-all (and so shifting); showing the opponent's team (#23); Mega Evolution (#29). Ally Switch, form changes, Illusion and Commander were added in #37 (below). |

## Architecture

```mermaid
flowchart TB
    subgraph client [":showdown-client"]
        REQ["BattleRequest<br/>MoveSlot.target: MoveTarget"]
        MT["MoveTarget.validTargets(ourSlot, slotsPerSide)<br/>TargetLoc (+1, -2)"]
        CH["Choice.Actions(List&lt;SlotChoice&gt;)<br/>move 1 +2, switch 3"]
    end
    subgraph data ["app data"]
        SM["SessionManager<br/>chooseTurn(room, actions)"]
        BS["BattleSession<br/>request · field: BattleField · log"]
    end
    subgraph ui ["app UI"]
        UIS["BattleUiState.slots: List&lt;SlotUi&gt;<br/>moves with TargetOptions"]
        TD["TurnDraft (screen state)<br/>pick · back · canPass · gimmicks"]
        BSCR["BattleScreen<br/>slot prompt · target picker · party"]
        VM["GameViewModel<br/>ChooseTurn(actions)"]
    end
    REQ --> BS
    BS --> UIS
    MT --> UIS
    UIS --> TD
    TD --> BSCR
    BSCR -- "ChooseTurn(picks)" --> VM
    VM --> SM
    SM --> CH
```

## Sequences

A doubles turn: a move with a target, then a switch.

```mermaid
sequenceDiagram
    participant S as Showdown
    participant C as ShowdownClient
    participant SM as SessionManager
    participant B as BattleScreen
    participant VM as GameViewModel
    S-->>C: |request| {active: [Gholdengo, Amoonguss], rqid: 7}
    C-->>SM: Request
    SM-->>B: BattleUiState.slots (2, field names the foes)
    Note over B: TurnDraft.start: slot 1
    B->>B: Shadow Ball → target picker
    B->>B: Garchomp (foe, right) → pick Move(2, +1)
    Note over B: slot 2: "What will Amoonguss do?"
    B->>B: Party → Switch in Rillaboom → pick Switch(3)
    Note over B: last slot: the draft is complete
    B->>VM: ChooseTurn([Move(2, +1), Switch(3)])
    VM->>SM: chooseTurn(room, actions)
    SM->>C: choose(room, Actions(…), rqid 7)
    C->>S: room|/choose move 2 +1, switch 3|7
```

A faint at the end of a turn, with only one Pokémon left on the bench.

```mermaid
sequenceDiagram
    participant S as Showdown
    participant SM as SessionManager
    participant B as BattleScreen
    participant VM as GameViewModel
    S-->>SM: |faint|p1a: Gholdengo, |faint|p1b: Amoonguss
    S-->>SM: |request| {forceSwitch: [true, true], rqid: 9}
    SM-->>B: slots: [Switch, Switch], bench {3}
    Note over B: "Choose a Pokémon to replace Gholdengo"
    B->>B: Switch in Rillaboom → pick Switch(3)
    Note over B: slot 2: bench empty, so only "Send no one"
    B->>B: Send no one → pick Pass
    B->>VM: ChooseTurn([Switch(3), Pass])
    VM->>SM: chooseTurn → /choose switch 3, pass|9
```

## Code

```kotlin
// :showdown-client
sealed interface SlotChoice {
    data class Move(val slot: Int, val target: TargetLoc? = null, val gimmick: Gimmick? = null) : SlotChoice
    data class Switch(val slot: Int) : SlotChoice
    data object Pass : SlotChoice
}
Choice.Actions(listOf(SlotChoice.Move(2, TargetLoc.foe(1), Gimmick.Terastallize), SlotChoice.Switch(3)))
    .toProtocol()  // "move 2 +1 terastallize, switch 3"

MoveTarget.Normal.validTargets(ourSlot = 1, slotsPerSide = 2)  // [+1, +2, -2]
MoveTarget.AllAdjacentFoes.validTargets(ourSlot = 1, slotsPerSide = 2)  // [] (spread move)

// app UI: the screen's draft
var draft = TurnDraft.start(state.slots, bench = setOf(3, 4))
draft = draft.pick(SlotChoice.Move(2, TargetLoc.foe(1)))  // now on slot 2
draft = draft.back()                                       // back on slot 1
val next = draft.pick(SlotChoice.Move(1)).pick(SlotChoice.Switch(3))
if (next.isComplete) onAction(UserAction.ChooseTurn(next.picks))
```

## Positions and identity changes (#37)

The field from #28 only followed `|switch|`, `|drag|` and `|faint|`, so after Ally Switch, a form
change or an Illusion ending the target picker named the wrong Pokémon, and Commander wasn't shown.

### Protocol (from the MIT server source, `data/moves.ts`, `data/abilities.ts`, `sim/side.ts`)

```
|swap|p1a: Gholdengo|1|[from] move: Ally Switch        named by its old place; 1 is the new place, counted from 0
|detailschange|p2a: Mimikyu|Mimikyu-Busted, L50, F      permanent
|-formechange|p2a: Aegislash|Aegislash-Blade||          temporary
|replace|p2b: Zoroark|Zoroark, L50, M                   Illusion ended; the ref names the real Pokémon
|-activate|p2a: Tatsugiri|ability: Commander|[of] p2b: Dondozo
|request|{"side":{"pokemon":[{…},{"ident":"p1: Tatsugiri",…,"commanding":true}]}}
```

- Ally Switch also swaps the order of `side.pokemon`, so our request already lists the new order.
- Commanding ends without a line when the Dondozo faints (`removeVolatile`). While it lasts, both are
  trapped (the request's `trapped`), moves aimed at the Tatsugiri fail, and the server auto-passes its slot
  (an explicit `pass` is accepted too: `choosePass` allows a commanding Pokémon).

### Decisions

| Topic | Decision |
|---|---|
| Events | `:showdown-client` types the four lines: `Swapped(pokemon, position)`, `FormeChanged(pokemon, species, permanent)`, `IllusionEnded(pokemon, details)`, `Activated(pokemon, effect, of)`. A `swap` without a numeric position stays `Unparsed`. `SidePokemon.commanding` is read from the request. |
| Field | `BattleField` swaps the two places on `Swapped` (moving into an empty place leaves the old one empty), renames on `FormeChanged` and `IllusionEnded`, sets `FieldPokemon.commanding` on Commander, and clears it on that side when a Pokémon there faints. |
| Log | All four are logged (the user chose this): "Gholdengo switched places with its ally.", "The opposing Mimikyu changed form to Mimikyu-Busted.", "The opposing Zoroark's illusion wore off!", "The opposing Tatsugiri is now commanding its ally Dondozo." Other `-activate` lines aren't logged. |
| Commanding target | Enabled, labelled (the user chose this): `TargetOption.commanding` (from the field for foes, from the request for our ally), shown as "Tatsugiri (foe, left, commanding)". The move will fail, but the player can still pick it. |
| Our commanding slot | Skipped with a note (the user chose this): `SlotUi.commanding`, `SlotMode.Pass`, so `TurnDraft` fills `pass` for it like a fainted slot. The partner's slot shows "Tatsugiri is commanding Dondozo." under its prompt. |

### Architecture

```mermaid
flowchart LR
    subgraph client [":showdown-client"]
        L["BattleLineParser<br/>swap · detailschange · -formechange<br/>replace · -activate"]
        R["BattleRequest<br/>SidePokemon.commanding"]
    end
    subgraph data ["app data"]
        F["BattleField<br/>FieldPokemon(species, fainted, commanding)"]
        LG["BattleLog<br/>SwappedPlaces · FormeChanged<br/>IllusionEnded · Commanding"]
    end
    subgraph ui ["app UI"]
        SB["SlotsBuilder<br/>SlotUi.commanding → Pass<br/>TargetOption.commanding"]
        SCR["BattleScreen<br/>commanding note · target label"]
        LP["BattleLogPanel wording"]
    end
    L --> F
    L --> LG
    R --> SB
    F --> SB
    SB --> SCR
    LG --> LP
```

### Sequence

The opponent Ally Switches, then our Tatsugiri goes into our Dondozo.

```mermaid
sequenceDiagram
    participant S as Showdown
    participant SM as SessionManager
    participant B as BattleScreen
    S-->>SM: |swap|p2a: Garchomp|1|[from] move: Ally Switch
    Note over SM: field: p2a Incineroar, p2b Garchomp; log "…switched places with its ally."
    S-->>SM: |-activate|p1a: Tatsugiri|ability: Commander|[of] p1b: Dondozo
    S-->>SM: |request| {side.pokemon[0].commanding: true, rqid: 8}
    SM-->>B: slots: [Pass (commanding), Choose]
    Note over B: TurnDraft fills pass for slot 1
    Note over B: "What will Dondozo do?" / "Tatsugiri is commanding Dondozo."
    B->>B: Wave Crash → picker: Garchomp (foe, left), Incineroar (foe, right)
    B->>SM: chooseTurn → /choose pass, move 1 +2|8
```

### Code

```kotlin
// :showdown-client
ShowdownEvent.Swapped(roomId, PokemonRef("p2", "a", "Garchomp"), position = 1)
ShowdownEvent.Activated(roomId, tatsugiri, effect = "ability: Commander", of = dondozo)

// app data
fun handle(event: ShowdownEvent): BattleField =
    when (event) {
        is ShowdownEvent.Swapped -> swap(FieldPosition.of(event.pokemon.side, event.pokemon.position), event.position + 1)
        is ShowdownEvent.FormeChanged -> rename(event.pokemon, event.species)
        is ShowdownEvent.IllusionEnded -> rename(event.pokemon, event.details.species)
        is ShowdownEvent.Activated -> if (event.effect == COMMANDER) markCommanding(event.pokemon) else this
        // …switch, drag, faint (a faint also ends Commander on that side)
    }

// app UI
ourFainted(position) || ourCommanding(position) -> SlotMode.Pass
TargetOption(TargetLoc.foe(2), "Tatsugiri", TargetSide.Foe, column = 1, enabled = true, commanding = true)
```

### Testing (#37)

- `:showdown-client`: `BattleLineParserTest` (each of the four lines, `-activate` with and without `[of]`,
  a `swap` without a position stays `Unparsed`), `RequestParsingTest` (`commanding` on a team entry).
- App JVM: `BattleFieldTest` (Ally Switch trades places, a swap into an empty place, form change, Illusion,
  Commander set and cleared by a faint, other activations ignored), `BattleLogTest` and `BattleLogUiTest`
  (the four entries; other activations and Commander without `[of]` not logged), `BattleUiStateDoublesTest`
  (our commanding slot passes and is marked; a commanding foe or ally is an enabled, labelled target).
- QA: `DoublesTurn` gained three checkpoints after the pass (`doubles-ally-switch.txt`, `doubles-commander.txt`).
  `SwappedTargets`: the opponent's Farigiraf uses Ally Switch, and the picker shows Garchomp on the left.
  `CommandingTarget`: "Tatsugiri (foe, right, commanding)" is enabled. `CommanderLogged`: the swap and
  Commander log lines. Farigiraf replaces the opponent's lead Incineroar, and Tatsugiri and Dondozo join
  their preview, so the opponent's four can really do this. Our own commanding slot (the note and the auto
  pass) is covered by unit tests only, because bringing Tatsugiri and Dondozo would remove the short-bench
  pass check.

## Testing

- `:showdown-client`: `MoveTargetTest` (valid targets per move type and slot, wire names, `TargetLoc`
  text), `ChoiceTest` (one slot, two slots with a target and Tera, pass), `RequestParsingTest` (move
  targets), `ShowdownClientTest` (a two-slot choice on the wire).
- App JVM: `BattleFieldTest` (switch, faint, replace, empty position), `SessionManagerTest` (a switch
  line updates the field; `chooseTurn` sends `Choice.Actions`), `BattleUiStateDoublesTest` (slots, modes,
  targets named from the field, disabled targets, trapped slot, Tera per slot), `TurnDraftTest` (slot
  order, automatic passes, Back, one Tera, no double switch-in, Pass only with a short bench),
  `GameViewModelBattleTest` (a two-slot turn is one choice), `FormatSupportTest` (doubles playable;
  triples, multi and free-for-all unsupported; "Multibility" is singles).
- QA: `DoublesTurn` (new, [e2e/qa/scenarios/DoublesTurn.md](../../e2e/qa/scenarios/DoublesTurn.md)) runs a hand-written VGC
  battle (`doubles-*.txt` fixtures, room `battle-gen9vgc2026regi-qa2`): bring four, the slot prompt, the target
  picker laid out like the field, Back, one Tera per turn, `/choose move 1 terastallize, move 1 +2`, then a
  double faint with one Pokémon left, where the second slot can't reuse it and passes (`/choose switch 3, pass`).
  `SearchAndCancel` now checks VGC is playable and Free-For-All is disabled.
- By hand: a real VGC battle on the emulator with the QA account.
