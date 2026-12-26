# Team Selection

Design for [#17 Team Selection](https://github.com/jaydenfont/ThorShowdown/issues/17), part of
[#15 VGC Support](https://github.com/jaydenfont/ThorShowdown/issues/15).
Where it fits: [architecture.md](architecture.md). Formats: [format_picker.md](format_picker.md).
Search: [battle_start.md](battle_start.md). Cloud teams are split out as
[#32](https://github.com/jaydenfont/ThorShowdown/issues/32).

## Purpose

Lets the user bring their own team to formats that don't give teams out (OU, Ubers, BSS, and VGC once
#28 lands). Teams are imported from Showdown's export text or a pokepast.es link, saved on the device,
and sent to the server, packed, only when a search starts.

## Decisions

| Topic | Decision |
|---|---|
| Module | A standalone pure-Kotlin JVM module, `:teams`, reusable outside the app (like `:showdown-client`). It holds the parsers, the selector, the importer, the packer and the PokePaste fetcher. It depends on OkHttp and kotlinx.serialization only. |
| Inputs | `enum TeamInputType { ExportText, PokePaste }`. `TeamInputSelector.select(input)` checks the input once: blank → `Invalid(Blank)`; a pokepast.es link → `PokePaste`; any other link → `Invalid(UnsupportedLink)`; anything else → `ExportText`. There's no try-each-parser loop. |
| Parsers | `interface TeamParser { fun parse(text: String): TeamParseResult }`. Parsers only parse: they get the whole text, never do I/O and don't know where it came from. `ExportTextParser` reads export text. `PokePasteParser` reads PokePaste's JSON (`{title, paste, …}`) and hands `paste` to an export text parser. |
| Fetching | `interface PasteFetcher { suspend fun fetch(pasteId): String }`, implemented by `OkHttpPasteFetcher` (`GET https://pokepast.es/<id>/json`). It's the only network part, and it's injected through the `AppContainer`. |
| Importer | `TeamImporter(selector, fetcher, parsers: Map<TeamInputType, TeamParser>)`: select, then get the raw text for that type (the input itself, or the fetched paste), then `parsers[type].parse(raw)`. It refuses to build without a parser for every type. `TeamImporter.create(fetcher)` wires the standard parsers. |
| Export text rules | A port of Showdown's `Teams.import` (`sim/teams.ts`, MIT): each line is trimmed; a blank line or `---` ends a Pokémon; `===` headers are skipped; unknown lines (including `Dynamax Level:`) are ignored. Without a Pokédex the species is kept as written, and `Hidden Power [Type]` doesn't set that type's IVs (only Gens 2-6 need them). A lone `-` adds no move. Text with no Pokémon fails as `NoPokemon`. |
| Packing | `PackedTeam.pack(sets)`: a port of `Teams.pack`. `/utm` takes the packed format. Names keep their case and lose everything but letters and digits (`Choice Specs` → `ChoiceSpecs`), as Showdown's own `pack` does. The server looks them up and checks legality, so the app doesn't. |
| Storage | `TeamStore` in DataStore (file `teams`): one JSON value `{teams: [{id, name, formatId, text}], chosenByFormat}`. Not Room: a handful of teams needs no database, and nothing is stored about a battle room. Teams are only sent to the server when a search starts. JSON that can't be parsed is treated as no teams, and only the exception's class name is logged. A damaged file is replaced and the player told. If the teams couldn't be **read**, nothing is written for the rest of that run, so an import can't overwrite them; if a change can't be saved it stays in memory. Both show a notice (#11, [error_handling.md](error_handling.md)). |
| Format | Each team belongs to one ladder format, chosen when it's imported. It defaults to the menu's format if that takes a team, else the first such format. Only catalogued, playable formats without preset teams are offered. |
| Name | The PokePaste title; otherwise the species, comma-separated. |
| Choice | The last team chosen for each format is remembered. Without a choice, the format's newest team is used. Importing a team chooses it. Deleting the chosen team falls back to the newest remaining one. |
| Owner | `TeamLibrary`, a small class owned by the Repository next to `FormatCatalog`. It keeps `StateFlow<SavedTeams>`, imports, chooses, deletes, and packs the chosen team. Changes are saved one at a time behind a mutex. |
| Search | `startSearch()`: a preset-team format sends `/utm null` as before. Any other format sends `/utm <packed team>` with the format's team, then `/search`. Without a team, the search is ignored and Start battle is disabled. `Matchmaker.start(format, packedTeam)`. |
| Support | `FormatSupport.NeedsTeam` is removed: singles formats without preset teams are now `Playable`. Doubles stayed `NotSingles` until #28, when it became `Unsupported` for triples, multi and free-for-all only ([doubles.md](doubles.md)). |
| UI | Menu: a "Team: <name>" row under the format row for formats that take a team (opens the team picker: choose, or go to Teams). "Teambuilder (coming soon)" becomes **Teams** (`Destination.Teams`): the saved teams with their formats; tap one to read it (read-only) or delete it (asks first); "Import a team" opens a dialog with the format, one text box for export text or a link, and the error if the import fails. Teams can't be edited in the app. |
| Licenses | The export text rules and the packer are ported from the Showdown **server** repo (MIT); the notice is in `THIRD_PARTY.md` and in the ported files' headers. Nothing comes from the AGPL client repo. PokePaste is only called over HTTP; no PokePaste code or data is copied. |

## Architecture

```mermaid
flowchart TB
    subgraph ui ["UI (:app)"]
        Menu["MenuScreen<br/>FormatRow, TeamRow, TeamPickerDialog"]
        Teams["TeamsScreen<br/>list, view, delete, TeamImportDialog"]
    end
    VM["GameViewModel<br/>MenuUiState.team, TeamsUiState<br/>import dialog draft"]

    subgraph data ["Data (:app)"]
        Repo["ShowdownRepository<br/>teams, importTeam, chooseTeam,<br/>deleteTeam, startSearch"]
        TL["TeamLibrary<br/>saved teams + choice per format<br/>packedTeamFor(format)"]
        FC["FormatCatalog"]
        MM["Matchmaker<br/>start(format, packedTeam)"]
        Local["LocalDataSource<br/>TeamStore (DataStore: teams)"]
    end

    subgraph teamsmod [":teams module (pure Kotlin)"]
        Imp["TeamImporter"]
        Sel["TeamInputSelector<br/>→ TeamInputType"]
        PF{{"PasteFetcher"}}
        OK["OkHttpPasteFetcher"]
        ETP["ExportTextParser"]
        PPP["PokePasteParser"]
        Pack["PackedTeam.pack"]
    end

    Client["ShowdownClient<br/>useTeam, search"]
    PP[("pokepast.es<br/>/id/json")]
    Server[("Showdown server")]

    Menu -- onAction --> VM
    Teams -- onAction --> VM
    VM --> Repo
    Repo -- owns --> TL
    Repo -- owns --> FC
    Repo -- owns --> MM
    TL --> Local
    TL -- import --> Imp
    TL -- "read saved text, pack" --> ETP
    TL --> Pack
    Imp --> Sel
    Imp -- PokePaste --> PF
    OK -. implements .-> PF
    OK --> PP
    Imp -- "parsers[type]" --> ETP
    Imp -- "parsers[type]" --> PPP
    PPP -- "paste field" --> ETP
    MM --> Client
    Client --> Server
```

## Sequence: import a PokePaste link

```mermaid
sequenceDiagram
    participant T as TeamsScreen
    participant VM as GameViewModel
    participant R as Repository
    participant L as TeamLibrary
    participant I as TeamImporter
    participant S as TeamInputSelector
    participant F as OkHttpPasteFetcher
    participant P as PokePasteParser
    participant E as ExportTextParser
    participant St as TeamStore

    T->>VM: onAction(ImportTeam(link))
    VM->>VM: draft.importing = true
    VM->>R: importTeam(link, formatId)
    R->>R: format catalogued and takes a team?
    R->>L: import(link, formatId)
    L->>I: import(link)
    I->>S: select(link)
    S-->>I: Valid(PokePaste)
    I->>F: fetch(pasteId)
    F->>F: GET pokepast.es/<id>/json
    F-->>I: JSON {title, paste, …}
    I->>P: parse(json)
    P->>E: parse(paste)
    E-->>P: Parsed(sets, text)
    P-->>I: Parsed(title, sets, text)
    I-->>L: Parsed
    L->>St: save {id, name = title, formatId, text}, chosen[formatId] = id
    L-->>R: Imported(team)
    R-->>VM: Imported(team)
    VM->>VM: close the dialog
    Note over VM,T: a failure keeps the dialog open with the reason (Blank, UnsupportedLink, FetchFailed, UnreadablePaste, NoPokemon)
```

## Sequence: search with a team

```mermaid
sequenceDiagram
    participant B as MenuScreen
    participant VM as GameViewModel
    participant R as Repository
    participant L as TeamLibrary
    participant MM as Matchmaker
    participant C as ShowdownClient
    participant S as Showdown Server

    B->>VM: onAction(FindBattle) (enabled only with a team)
    VM->>R: startSearch()
    R->>R: selected = gen9ou, not a preset-team format
    R->>L: packedTeamFor(gen9ou)
    L->>L: chosen team's text → ExportTextParser → PackedTeam.pack
    L-->>R: packed team
    R->>MM: start(format, packedTeam)
    MM->>C: useTeam(packedTeam), search(gen9ou)
    C->>S: |/utm <packed>, |/search gen9ou
    S-->>C: |updatesearch| searching = [gen9ou]
    Note over S: an illegal team is refused with a |popup|, shown as the search error
```

## Code examples

```kotlin
// :teams: pick the parser by input type, once; parsers only see a string.
enum class TeamInputType { ExportText, PokePaste }

interface TeamParser { fun parse(text: String): TeamParseResult }

class TeamImporter(
    private val selector: TeamInputSelector,
    private val fetcher: PasteFetcher,
    private val parsers: Map<TeamInputType, TeamParser>,
) {
    suspend fun import(input: String): TeamParseResult =
        when (val selection = selector.select(input)) {
            is TeamInputSelection.Invalid -> TeamParseResult.Failed(selection.error)
            is TeamInputSelection.Valid -> parseAs(selection.type, input)   // raw text, then parsers.getValue(type)
        }
}

val importer = TeamImporter.create(OkHttpPasteFetcher())
when (val result = importer.import("https://pokepast.es/5c46f9ec443664cb")) {
    is TeamParseResult.Parsed -> PackedTeam.pack(result.sets)   // "Pelipper||DampRock|Drizzle|Hurricane|||||||]…"
    is TeamParseResult.Failed -> show(result.error)
}
```

```kotlin
// :app: the repository picks the team for a search.
suspend fun startSearch() {
    val format = formats.value.selected
    when {
        _loginState.value !is LoginState.LoggedIn -> logger.warning { "Ignoring search: not logged in" }
        format == null -> logger.warning { "Ignoring search: no format catalogue yet" }
        format.presetTeam -> matchmaker.start(format, packedTeam = null)
        else -> searchWithTeam(format)   // teamLibrary.packedTeamFor(format.id) ?: ignore
    }
}
```

## Tests

| Seam | Test | Catches |
|---|---|---|
| `ExportTextParser` | `ExportTextParserTest` | Every export line Showdown reads, separators, headers, bad values, no Pokémon |
| `PackedTeam` | `PackedTeamTest` | Every field, blanks for defaults, the species shortcut, the misc tail, set separators |
| `PokePasteParser` | `PokePasteParserTest` (JSON strings) | Title, blank title, non-JSON, missing paste, empty paste |
| `TeamInputSelector`, `PokePasteLink` | `TeamInputSelectorTest` | Blank, PokePaste link forms, other links, export text, paste ID |
| `TeamImporter` | `TeamImporterTest` (fake `PasteFetcher`) | Text isn't fetched, links are, fetch failures, invalid input, missing parser |
| `OkHttpPasteFetcher` | `OkHttpPasteFetcherTest` (MockWebServer) | URL, User-Agent, HTTP errors |
| `DataStoreTeamStore` | `DataStoreTeamStoreTest` (temporary file) | Round trip, nothing saved, unreadable data |
| Repository | `ShowdownRepositoryTeamsTest` | Import, naming, refusal for preset formats, load, choose, delete, `/utm <packed>` search, no team → no search |
| ViewModel | `GameViewModelTeamsTest` | Team row and Start battle, Teams list, import dialog (format, success, failure, close), delete, back |
| QA | `MainMenu` (Teams entry), `SearchAndCancel` (OU playable) | Layout and wording on the emulator |

## Limits

- Teams can't be edited; re-import to change one.
- Packed input (a single `|` line) and Showdown's JSON team format aren't read; export text and PokePaste cover the ways players share teams.
- Cloud teams (`psim.us/t/<id>`) have no API and are tracked in #32.
