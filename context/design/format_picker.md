# Format Picker

Design for [#30 Format picker](https://github.com/jaydenfont/ThorShowdown/issues/30), the first step of
[#15 VGC Support](https://github.com/jaydenfont/ThorShowdown/issues/15).
Where it fits: [architecture.md](architecture.md). Search: [battle_start.md](battle_start.md).
Protocol: [showdown_api_notes.md](../research/showdown_api_notes.md) §3 (Formats list).

## Purpose

Lets the user pick the ladder format before searching, instead of the hard-coded Random Battle
from #10. The list comes from the server, so new formats (such as a new VGC regulation) show up
without an app update. Formats the app can't play yet are listed but disabled, with the reason.

## Decisions

| Topic | Decision |
|---|---|
| Source | The server's `\|formats\|` message, sent on every connect. The client parses it into `ShowdownEvent.Formats(List<FormatInfo>)`. |
| Parsing | Flat `\|`-separated list. An empty field or one starting with `,` (e.g. `,1`) is a section marker, and the next field is the section name. `,LL` (local ladder) is skipped. Every other field is `<name>,<hex flags>`: bit `1` preset team, bit `2` searchable. The ID is `toId(name)`. An entry without hex flags is skipped and logged. The legacy suffix forms (`,#`, `,,`) aren't handled: the live server no longer sends them. |
| Listed | Only searchable formats, in the server's order and grouped by section. The live list (December 2026) has 351 formats, 89 of them searchable. |
| Support | `FormatInfo.support()`: `Unsupported` ("Triples, multi and free-for-all aren't supported") if the name or section has the whole word triples, multi or free-for-all; otherwise `Playable`, singles and doubles alike. (Until #17 a format without a preset team was `NeedsTeam`; until #28 doubles, VGC and 2v2 were `NotSingles`. See [team_selection.md](team_selection.md) and [doubles.md](doubles.md).) The catalogue doesn't give the game type, so the name is checked as well as the section, like Showdown's own client does. Whole words, so "Multibility" (singles) stays playable. |
| Owner | `FormatCatalog`, a small class owned by the Repository next to the `Matchmaker`. It keeps the catalogue and the pick. The Matchmaker only searches, and looks formats up through `FormatCatalog::find`. |
| Pick | `FormatsState.selected`: the most recent playable pick that's still in the catalogue; otherwise `gen9randombattle`; otherwise the first playable format. A pick that isn't catalogued or playable is ignored. |
| Recent | The last 3 picks, most recent first, saved as format IDs through `LocalDataSource` (`FormatPreferences`, DataStore file `formats`). Saved IDs that aren't in the catalogue stay saved but aren't shown. If the picks can't be saved they last until the app closes, with a notice; if they can't be read there are none, without one; a damaged file is replaced, with a notice (#11, [error_handling.md](error_handling.md)). |
| Loading | `formats`/`selected` are null until the catalogue arrives. The format row and Find are disabled meanwhile ("Loading formats…"). There's no built-in fallback list. |
| Disconnect | The catalogue is kept; the server sends it again on the next connect. |
| Search | `startSearch()` takes no argument and searches the pick. It's ignored before login and before the catalogue arrives. A preset-team format sends `\|/utm null` first; any other format sends its chosen team, packed (#17, [team_selection.md](team_selection.md)). |
| UI | Main menu (bottom screen, [main_menu.md](main_menu.md)): "Format: <name>" (opens the picker) above "Start battle". The picker is an `InlineDialog`: a Recent section, then every section, with disabled formats saying why. While searching, the menu shows the format being searched. The picker parts are `FormatRow` and `FormatPickerDialog` (`FormatPicker.kt`), with `FormatPickerUiState` in `MenuUiState.picker`. |

## Architecture

```mermaid
flowchart TB
    Bottom["BottomScreen<br/>MenuScreen: FormatRow, Start battle, FormatPickerDialog"]
    VM["GameViewModel<br/>MenuUiState.picker"]

    subgraph data ["Data (:app)"]
        Repo["ShowdownRepository<br/>formats, selectFormat, startSearch"]
        FC["FormatCatalog<br/>catalogue + pick<br/>FormatSupport rule"]
        MM["Matchmaker<br/>search state"]
        Local["LocalDataSource"]
        Prefs["FormatPreferences<br/>(DataStore 'formats')"]
    end

    Client["ShowdownClient<br/>FormatsParser → Formats event"]
    Server[("Showdown")]

    Bottom -- "SelectFormat(id) / FindBattle" --> VM
    VM -- "selectFormat / startSearch" --> Repo
    VM -. "observes formats, searchState" .-> Repo
    Repo -- "handle(Formats)" --> FC
    Repo -- "start(selected)" --> MM
    MM -. "find(id)" .-> FC
    FC -- "recent IDs" --> Local
    Local --> Prefs
    MM -- "useTeam(null), search(id)" --> Client
    Client <--> Server
```

## Sequence

```mermaid
sequenceDiagram
    participant B as BottomScreen
    participant VM as GameViewModel
    participant R as Repository
    participant FC as FormatCatalog
    participant MM as Matchmaker
    participant C as ShowdownClient
    participant S as Showdown

    R->>FC: load(): recent IDs from DataStore
    C->>S: connect
    S-->>C: |formats|,1|Featured Tiers|[Gen 9] Random Battle,4f|...
    C-->>R: Formats(list)
    R->>FC: handle(Formats)
    FC-->>VM: formats, selected (saved pick or Random Battle)
    B->>VM: SelectFormat("gen9randombattleblitz")
    VM->>R: selectFormat(id)
    R->>FC: select(id): playable, so picked and saved first
    B->>VM: FindBattle
    VM->>R: startSearch()
    R->>MM: start(selected)
    MM->>C: useTeam(null), search("gen9randombattleblitz")
    S-->>C: |updatesearch|{"searching":["gen9randombattleblitz"]}
    R->>MM: handle(UpdateSearch): Searching(find(id))
```

## Code examples

```kotlin
// :showdown-client
data class FormatInfo(val id: String, val name: String, val section: String, val presetTeam: Boolean, val searchable: Boolean)
data class Formats(val formats: List<FormatInfo>) : ShowdownEvent

ProtocolParser.parse("|formats|,1|Featured Tiers|[Gen 9] Random Battle,4f|[Gen 9] OU,e")
// [Formats([FormatInfo("gen9randombattle", "[Gen 9] Random Battle", "Featured Tiers", presetTeam = true, searchable = true),
//           FormatInfo("gen9ou", "[Gen 9] OU", "Featured Tiers", presetTeam = false, searchable = true)])]
```

```kotlin
// :app data
enum class FormatSupport { Playable, Unsupported }
fun FormatInfo.support(): FormatSupport

data class FormatsState(
    val formats: List<FormatInfo>? = null, // searchable, server order; null until the catalogue arrives
    val selected: FormatInfo? = null,
    val recent: List<FormatInfo> = emptyList(),
)

class ShowdownRepository(/* ... */) {
    val formats: StateFlow<FormatsState>
    suspend fun selectFormat(formatId: String)
    suspend fun startSearch() // searches formats.value.selected
}
```

```kotlin
// :app UI
data class MenuUiState(val search: SearchState, val picker: FormatPickerUiState, val hasUnfinishedBattle: Boolean)
data class FormatPickerUiState(val selected: FormatOption?, val recent: List<FormatOption>, val sections: List<FormatSection>)
data class FormatOption(val id: String, val name: String, val support: FormatSupport)

sealed interface UserAction {
    data class SelectFormat(val formatId: String) : UserAction
    data object FindBattle : UserAction
}
```

## Tests
- `ProtocolParserTest`: a live `|formats|` excerpt, the `,LL` marker, an entry without flags.
- `FormatSupportTest`: cases from the live catalogue (VGC under Featured Tiers, Random Doubles and 2v2 playable; Triples, Multi and Free-For-All unsupported; Multibility and BSS playable).
- `ShowdownRepositoryFormatsTest`: catalogue, default and saved picks, recent order and limit, ignored picks, disconnect, searching the pick.
- `DataStoreFormatPreferencesTest`: a JVM test against a temporary DataStore file.
- `GameViewModelMenuTest`: picker state, select, find.
- QA: the fake server sends `qa/formats.txt` (Featured Tiers, S/V Singles and S/V Doubles from the live list) on connect, so the menu scenarios start with Random Battle picked. `SearchAndCancel` opens the picker (Random Battle, OU and VGC playable, Free-For-All disabled), picks Random Battle (Blitz), checks `/search gen9randombattleblitz`, cancels, and reopens the picker to see it under Recent.
- The picker is a lazy list inside `InlineDialog`, whose content area now shrinks to fit so the Close button stays on the bottom screen (found by QA).
