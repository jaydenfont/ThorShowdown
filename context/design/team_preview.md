# Team Preview

Design for [#27 Team preview](https://github.com/jaydenfont/ThorShowdown/issues/27), part of
[#15 VGC Support](https://github.com/jaydenfont/ThorShowdown/issues/15).
Where it fits: [architecture.md](architecture.md). Teams: [team_selection.md](team_selection.md).
Battle flow: [battle_sequence.txt](battle_sequence.txt).

## Purpose

Formats with the Team Preview rule (OU, Ubers, BSS, and VGC once #28 lands) start with both teams
shown and each player picking who to bring and who leads. Before #27 the app had no handling for it:
the preview request looked like a move request with no moves, so the player was stuck. The bottom
screen now shows our six and the opponent's six, lets the player pick N in order, and sends
`/choose team …` with the request's rqid. Undo and the battle timer work as they do for moves.

## Protocol (from the MIT server source, `sim/battle.ts` and `sim/side.ts`)

```
|clearpoke
|poke|p1|Gengar, L50, M|item        one line per Pokémon, both sides; some formes hidden (Urshifu-*)
|poke|p2|Garchomp, L50, F|item
|teampreview|3                      |3 = Picked Team Size (BSS 3, VGC 4); bare |teampreview = lead only (OU)
|request|{"teamPreview":true,"maxChosenTeamSize":3,"side":{…},"rqid":2}
>> battle-…|/choose team 3,1,2|2     1-based team slots; the first leads; the server fills in any left out
```

## Decisions

| Topic | Decision |
|---|---|
| Protocol | `:showdown-client` parses `\|clearpoke` → `ShowdownEvent.ClearPoke`, `\|poke\|SIDE\|DETAILS\|…` → `PreviewPokemon(side, PokemonDetails)` and `\|teampreview\|N` → `TeamPreview(count?)`. `BattleRequest` gains `teamPreview` and `maxChosenTeamSize`. |
| Choice | `Choice.Team(slots)` → `team 3,1,2`. The server splits on commas when there are any, so the same text works for any team size. |
| Session | `BattleSession.preview: TeamPreview` keeps the previewed Pokémon by side ID and the count. `\|clearpoke` resets it. It is kept after preview ends as a record of the opponent's team (for #23). Our side comes from `request.side.id`, so it doesn't matter whether the poke lines arrive before or after the request. |
| Phase | `BattlePhase.TeamPreview` while a `teamPreview` request awaits our choice. After Confirm the phase is `Waiting` (with Undo), and `BattleUiState.teamPreview` stays non-null until the next request, so the picks stay on screen. |
| Pick count | `maxChosenTeamSize`, else the `\|teampreview\|N` count, else 1 (lead only, as in OU; the user chose this), capped at the team size. |
| Pick order | Screen state in `TeamPreviewPanel`; the server only hears the final order. The pure `togglePick(picks, slot, count)`: tapping a picked Pokémon removes it (later picks move up), tapping another adds it while there's room, and with a lead-only pick it replaces the lead. Confirm is enabled at exactly N. |
| Cards | Our Pokémon: name and level, item, ability, Tera type (the user chose this), with the pick number. The opponent: one line of species. |
| Action | `UserAction.ChooseTeamOrder(slots)` → `ShowdownRepository.chooseTeamOrder` → `SessionManager.chooseTeamOrder` → `client.choose(room, Choice.Team(slots), rqid)`, through the same claim-once path as moves, so two taps can't both send. |
| Timer | Unchanged: it ticks while a choice is awaited, team preview included. On timeout the server picks the team in order. |
| Top screen | The WebView shows Showdown's own preview scene. Its pick buttons are in `.battle-controls`, which `battle.css` already hides. Checked by hand in a real battle; QA can't see the top screen. |
| Out of scope | The "Tera Type Preview" rule's HTML line, doubles battling (#28), and showing the opponent's team during the battle (#23). |

## Architecture

```mermaid
flowchart TB
    subgraph ui ["UI (:app)"]
        BS["BattleScreen<br/>routes on teamPreview"]
        TPP["TeamPreviewPanel<br/>picks (screen state), togglePick<br/>PreviewCard, Confirm"]
        WS["WaitingStatus<br/>Cancel choice"]
    end
    VM["GameViewModel<br/>UserAction.ChooseTeamOrder"]
    UIS["BattleUiState.from<br/>phase TeamPreview, TeamPreviewUi(pickCount, opponent)"]

    subgraph data ["Data (:app)"]
        Repo["ShowdownRepository<br/>chooseTeamOrder"]
        SM["SessionManager<br/>handle(ClearPoke, PreviewPokemon, TeamPreview)<br/>chooseTeamOrder, undo"]
        Sess["BattleSession<br/>request, preview: TeamPreview"]
    end

    subgraph client [":showdown-client"]
        PP["ProtocolParser<br/>clearpoke, poke, teampreview, request"]
        SC["ShowdownClient.choose<br/>Choice.Team → team 3,1,2"]
    end
    Server[("Showdown server")]

    Server --> PP
    PP -- events --> SM
    SM --> Sess
    Sess --> UIS
    UIS --> BS
    BS --> TPP
    TPP --> WS
    TPP -- onAction --> VM
    VM --> Repo
    Repo --> SM
    SM --> SC
    SC --> Server
```

## Sequence: pick and send a team

```mermaid
sequenceDiagram
    participant S as Showdown server
    participant C as ShowdownClient
    participant SM as SessionManager
    participant UI as TeamPreviewPanel
    participant VM as GameViewModel

    S->>C: |clearpoke, |poke|p1|…| ×6, |poke|p2|…| ×6, |teampreview|3
    C->>SM: ClearPoke, PreviewPokemon ×12, TeamPreview(3)
    S->>C: |request|{"teamPreview":true,"maxChosenTeamSize":3,…,"rqid":2}
    C->>SM: Request
    SM-->>UI: BattleUiState(phase TeamPreview, pickCount 3, opponent ×6, party ×6)
    Note over UI: tap 3, 1, 2 → togglePick → badges 1, 2, 3
    UI->>VM: ChooseTeamOrder([3, 1, 2])
    VM->>SM: chooseTeamOrder(room, [3, 1, 2])
    SM->>C: choose(room, Choice.Team([3, 1, 2]), rqid 2)
    C->>S: battle-…|/choose team 3,1,2|2
    SM-->>UI: phase Waiting, picks still shown, Cancel choice
```

## Sequence: undo, then the battle starts

```mermaid
sequenceDiagram
    participant S as Showdown server
    participant C as ShowdownClient
    participant SM as SessionManager
    participant UI as TeamPreviewPanel

    UI->>SM: undo(room)
    SM->>C: choose(room, Choice.Undo, rqid 2)
    C->>S: battle-…|/choose undo|2
    SM-->>UI: phase TeamPreview again, picks kept
    UI->>SM: chooseTeamOrder(room, [1, 3, 2])
    SM->>C: choose(room, Choice.Team([1, 3, 2]), rqid 2)
    C->>S: battle-…|/choose team 1,3,2|2
    S->>C: |request|{"active":[…],…,"rqid":3}, |start, |switch|…, |turn|1
    C->>SM: Request (no teamPreview)
    SM-->>UI: teamPreview null → the move menu (phase Choose)
```

## Code examples

```kotlin
// :showdown-client: the choice text.
is Choice.Team -> "${Protocol.Choice.TEAM}${Protocol.ARG_SEPARATOR}${slots.joinToString(Protocol.Choice.TEAM_SLOT_SEPARATOR)}"

// :app SessionManager: preview lines build the session's TeamPreview.
is ShowdownEvent.ClearPoke -> updateSession(event.roomId) { it.copy(preview = TeamPreview()) }
is ShowdownEvent.PreviewPokemon ->
    updateSession(event.roomId) { it.copy(preview = it.preview.with(event.side, event.details)) }
is ShowdownEvent.TeamPreview -> updateSession(event.roomId) { it.copy(preview = it.preview.copy(count = event.count)) }
```

```kotlin
// :app BattleUiState: how many to pick, and the opponent's team.
val count = request.maxChosenTeamSize ?: session.preview.count ?: LEAD_ONLY_PICK_COUNT
val opponent = session.preview.pokemon.filterKeys { it != ourSideId }.values.flatten()
TeamPreviewUi(pickCount = count.coerceAtMost(teamSize).coerceAtLeast(LEAD_ONLY_PICK_COUNT), opponent = opponent.map { it.species })

// The pick order, pure and unit-tested.
fun togglePick(picks: List<Int>, slot: Int, count: Int): List<Int> =
    when {
        slot in picks -> picks - slot
        picks.size < count -> picks + slot
        count == LEAD_ONLY_PICK_COUNT -> listOf(slot)
        else -> picks
    }
```

## Tests

| Seam | Tests |
|---|---|
| Parsing | `ProtocolParserTest` (clearpoke, poke incl. `Urshifu-*` and a malformed line, teampreview with and without a count), `RequestParsingTest` (`teamPreview`, `maxChosenTeamSize`) |
| Sending | `ShowdownClientTest`: `Choice.Team(listOf(3, 1, 2))` → `room\|/choose team 3,1,2\|rqid` |
| Session | `SessionManagerTest`: preview per side, clearpoke, count, choose and undo at preview |
| Pick order | `TeamPreviewPicksTest`: add, remove and renumber, full, replace the lead |
| UI state | `BattleUiStateTest`: phase, pick count from each source and capped, waiting after Confirm, gone after the next request |
| ViewModel | `GameViewModelBattleTest`: `ChooseTeamOrder` sends the team and shows Waiting |
| Whole flow | `SessionTranscriptTest` and `BattleUiStateTest` replay the real `gen9-singles.txt` capture up to `\|start`: a lead-only preview of six against six |

## Limits

- Doubles formats (VGC) stay unplayable until #28; the pick count already follows `maxChosenTeamSize`, so VGC's 4 works once they can be searched.
- The opponent's hidden formes show as written (`Urshifu-*`).
- The opponent's team isn't shown during the battle yet (#23).
