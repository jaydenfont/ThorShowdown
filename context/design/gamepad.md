# Gamepad controls (#9)

The Thor's buttons drive the bottom screen with no button mapping of our own. Android and Compose
already do most of the work; the app only fills the gaps that show up without touch.

## What Android and Compose already do

- Android's default gamepad keymap (`/system/usr/keychars/Generic.kcm`) gives each button a fallback
  key when the app doesn't handle the button itself: **A**, Start, C, Z and the stick clicks become
  `DPAD_CENTER` (select), **B** becomes `BACK`, **Y** becomes `SPACE` (also select in Compose),
  X becomes `DEL`, Select becomes `MENU`. The D-pad sends `DPAD_*`; the analog sticks are turned into
  `DPAD_*` by the framework.
- Compose moves focus with `DPAD_*` and presses the focused control on `DPAD_CENTER`, Enter or Space
  (`Clickable.kt`); holding the key is a long press, so move descriptions open with a held A.
- Clickable controls can't take focus in touch mode (`Focusability.SystemDefined`), so focus, and the
  ring below, only show once a button is pressed.

## What the app adds

| Gap | Fix |
|---|---|
| B closed the bottom screen | The bottom screen is a `Presentation` (a dialog), which Back cancels. `PresentationBottomScreen` (#14) makes it not cancelable, and its key listener (`BackKeys`) sends Back to the Activity's `OnBackPressedDispatcher`. The presentation's views get the Activity as their `OnBackPressedDispatcherOwner`, so the bottom screen's `BackHandler`s register there. |
| B did nothing useful | B does what the on-screen Back or Cancel does: closes an inline dialog, the battle log, the party panel or the target picker, goes back a slot in doubles, leaves Active rooms or Teams. With nothing open it does nothing (a no-op callback registered first in `MainActivity`), so a stray press never leaves a battle or the app. |
| Dialogs didn't hold focus | `InlineDialog` takes focus while the buttons are in use and keeps it: the D-pad can't move out (`onExit` cancels any move that isn't a focus request), the scrim isn't focusable (a tap detector, not `clickable`), and if focus lands elsewhere (the first press, a dialog over it closing) the dialog pulls it back. `OpenDialogs` (one per `DialogHost`) says which dialog is on top, so a format picker opened from the team import takes focus and Back over it. |
| The reconnect overlay blocked touch only | While reconnecting, focus is dropped and can't enter the screen under the banner (`onEnter` cancels), so only the banner's Log out can be reached. |
| Focus was hard to see | `Modifier.focusRing(shape)`: a 3 dp ring in the theme's primary color while the control has focus, on every button, chip, card and list row. |
| Long text couldn't be scrolled | `Modifier.keyScrollable(state)` on the battle log and a team's text: the content takes focus and Up / Down scroll it a step; at either end focus moves on. |

Out of scope: shortcut buttons (L/R, Select) and a custom mapping. When a dialog or panel closes, focus
goes to the first control on the screen (Compose's default when the focused control goes away), not back
to the control that opened it.

**Not fixed here (#53):** Android sends key presses to the display that has input focus, which follows
the last touch, so after a tap on the top screen the buttons drive the web page. Keeping the top window
out of focus (`FLAG_NOT_FOCUSABLE`) was tried and dropped: the bottom screen then always has focus, and
Home with the bottom screen focused does nothing (#14), so Home would never work. Both are fixed
together in #53, after checking how the Thor's Home key routes.

## Architecture

```mermaid
flowchart LR
    Pad["Thor buttons"] -->|"BUTTON_A, DPAD_*"| IM["InputManager<br/>Generic.kcm fallbacks"]
    IM -->|"focused window<br/>(last touched)"| P["PresentationBottomScreen<br/>(display 1)"]
    P -->|"BACK"| BK["BackKeys"]
    BK --> D["OnBackPressedDispatcher<br/>(MainActivity)"]
    D --> BH["BackHandlers<br/>dialogs, panels, screens"]
    D --> Noop["no-op root callback"]
    P -->|"DPAD_*, DPAD_CENTER"| C["Compose focus<br/>BottomScreen"]
    C --> FR["focusRing"]
    C --> ID["InlineDialog<br/>holds focus (OpenDialogs)"]
    C --> KS["keyScrollable"]
    C -->|"onAction"| VM["GameViewModel"]
```

## Sequence

```mermaid
sequenceDiagram
    participant U as Player
    participant IM as InputManager
    participant P as Bottom Presentation
    participant C as Compose (BottomScreen)
    participant D as OnBackPressedDispatcher
    participant VM as GameViewModel

    U->>IM: press A (BUTTON_A)
    IM->>P: BUTTON_A
    P-->>IM: not handled
    IM->>P: fallback DPAD_CENTER
    P->>C: dispatchKeyEvent
    C->>C: click the focused button (Forfeit)
    C->>C: InlineDialog opens, takes focus
    U->>IM: D-pad down
    IM->>P: DPAD_DOWN
    P->>C: move focus within the dialog only
    U->>IM: press B (BUTTON_B)
    IM->>P: fallback BACK
    P->>D: BackKeys.onKey → onBackPressed()
    D->>C: topmost BackHandler: dismiss the dialog
    U->>IM: A on a move
    IM->>P: DPAD_CENTER
    P->>C: click
    C->>VM: onAction(ChooseTurn)
```

## Code

```kotlin
// MainActivity: with nothing open, Back does nothing.
onBackPressedDispatcher.addCallback(this) {}

// PresentationBottomScreen (#14): Back on the bottom screen goes to the Activity's dispatcher.
private val backKeys = BackKeys(onBack)
Presentation(activity, display).apply {
    setCancelable(false)
    setOnKeyListener { _, keyCode, event -> backKeys.onKey(keyCode, event.action, event.isCanceled) }
    window?.decorView?.setViewTreeOnBackPressedDispatcherOwner(activity)
}

// A screen: B does what its Back button does.
BackHandler { onAction(UserAction.Back) }
OutlinedButton(onClick = { onAction(UserAction.Back) }, modifier = Modifier.focusRing()) { Text("Back") }

// InlineDialog: the dialog on top holds focus while the buttons are in use.
Surface(modifier = Modifier.holdsFocusWhen(onTop)) { /* title, text, buttons */ }
```

## Tests

- `BackKeysTest`: Back is consumed on press, goes back once on release, not on a canceled release;
  other keys are left alone.
- `OpenDialogsTest`: the newest dialog is on top; closing it hands back to the one below.
- The rest is input routing and focus, checked on the emulator by injecting key events (see
  [workflow_tests.md](workflow_tests.md)) and by hand on the Thor.
