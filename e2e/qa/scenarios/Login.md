# Login

A first-time login with the username and password form, landing on the main menu.
Test: `app/src/e2e/kotlin/.../qa/scenarios/LoginScenario.kt`.

## FormShown
- Bottom: "Log in to Pokémon Showdown" title, Username and Password fields, a disabled Log in button and a "Share log" text button below it. No error text.
- Top: the idle status line; no WebView content yet.

## MenuShown
- Bottom: "Logged in as qa-player", a "Format: [Gen 9] Random Battle" button and a "Start battle" button. No spinner, no error text.
- Top: the idle status line (no battle). If the WebView is visible it shows no Showdown header, chat or controls.
