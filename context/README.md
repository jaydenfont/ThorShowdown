# Context

Project knowledge for humans and Claude. Code lives in `app/`; everything about
*why* and *what next* lives here.

| Folder | What goes here | Files |
|---|---|---|
| `design/` | The current design. Kept up to date with the code. | [architecture.md](design/architecture.md): layers and responsibilities (source of truth)<br>[showdown_client.md](design/showdown_client.md): `:showdown-client` protocol library<br>[login.md](design/login.md): login and saved credentials<br>[session_manager.md](design/session_manager.md): battle sessions and room commands<br>[battle_start.md](design/battle_start.md): ladder search and the start of a battle<br>[webview.md](design/webview.md): top-screen WebView<br>[battle_menu.md](design/battle_menu.md): bottom-screen battle menu<br>[team_selection.md](design/team_selection.md): `:teams` library, team import, storage and choice<br>[team_preview.md](design/team_preview.md): team preview, picks and lead<br>[doubles.md](design/doubles.md): doubles turns, per-slot choices and targets<br>[gimmicks.md](design/gimmicks.md): Mega Evolution, Ultra Burst and Terastallization<br>[type_effectiveness.md](design/type_effectiveness.md): how effective each move is, by type<br>[reconnect.md](design/reconnect.md): reconnecting and rejoining battles<br>[gamepad.md](design/gamepad.md): the Thor's buttons: Back, focus and dialogs<br>[error_handling.md](design/error_handling.md): server messages, refused choices, storage failures, logging and sharing the log<br>[release.md](design/release.md): versions, signing and the release workflow<br>[workflow_tests.md](design/workflow_tests.md): emulator workflow tests, QA runner and reports<br>[battle_sequence.txt](design/battle_sequence.txt): battle flow, sequencediagram.org format |
| `design/images/` | Diagrams referenced by design docs. | `app_architecture.png`: original whiteboard architecture<br>`battle_sequence_draft.png`: first draft of the battle sequence |
| `research/` | Findings about external systems. Reference only; may go stale. | [showdown_api_notes.md](research/showdown_api_notes.md): Showdown protocol, from the pokemon-slowdown CLI client<br>[webview_spike.md](research/webview_spike.md): WebView spike findings (login, CSS, tooltips) |
| `planning/` | Work tracking. | [workplan.md](planning/workplan.md): P0 build order, dependencies, GitHub issue links |

## Conventions
- New design decisions go in `design/architecture.md`, not in new files, unless
  the topic is big enough for its own doc (then link it from architecture.md).
- Every design doc has an architecture diagram, a sequence diagram and code
  snippet examples. Diagrams are Mermaid, so they render on GitHub and in the
  Android Studio Markdown preview.
- Images go in `design/images/` and are referenced with relative paths.
- Research docs say where their information came from and mark anything inferred.
