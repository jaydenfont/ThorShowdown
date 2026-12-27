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
| B did nothing useful | B does what the on-screen Back or Cancel does: closes an inline dialog, the battle log, the party panel or the target picker, goes back a slot in doubles, leaves Active rooms or Teams. Each of those uses `BackButton` (the full-width Back button plus its handler) or `ScreenBackHandler`. With nothing open it does nothing (a no-op callback registered first in `MainActivity`), so a stray press never leaves a battle or the app. |
| Predictive back could skip the key listener | `targetSdk` is 37, and from Android 16 an app targeting it gets Back as an `OnBackInvokedCallback`, not a `KEYCODE_BACK` key, unless it opts out. The manifest sets `android:enableOnBackInvokedCallback="false"`, so B stays a key on the bottom screen and reaches `BackKeys`. |
| Dialogs didn't hold focus | `InlineDialog` takes focus while the buttons are in use and keeps it: the D-pad can't move out (`onExit` cancels any move that isn't a focus request), the scrim isn't focusable (a tap detector, not `clickable`), and if focus lands elsewhere (the first press, a dialog over it closing) the dialog pulls it back. `OpenDialogs` (one per `DialogHost`) says which dialog is on top, so a format picker opened from the team import takes focus and Back over it. |
| Focus could land behind a dialog | The `DialogHost` is modal for focus: the screen's content sits in `behindDialogs()`, which focus can't enter while any dialog is open. |
| Closing a dialog lost your place | `behindDialogs()` also remembers the control that had focus (`focusRestorer`), and when the last dialog closes the host asks for focus back, so B on the forfeit dialog leaves focus on Forfeit. On a scrolling screen `behindDialogs()` goes inside `verticalScroll`; around it, the restorer lost the control and focus went to the first one (found in #11). The battle menu can't do that, because its header and footer don't scroll, so its scrolling part adds `remembersFocusBehindDialogs()`: it saves its control when a dialog takes focus and gives it back when focus is requested again. D-pad moves don't trigger it, so Up from Party goes by position. |
| Part of a scrolling battle menu could be out of reach (#49) | The scroll area ([battle_menu.md](battle_menu.md#layout)) is never a stop itself. Its controls scroll into view when focused, hidden ones before the footer. Text can't take focus, so entering the header scrolls the area to its top (a short error, the prompt) and entering the footer scrolls it to its end (greyed-out targets). A long error is a stop: Up / Down scroll it first, then focus moves on. A focused control stays in view when what's around it changes: the next slot's prompt, a new message, the countdown or the banner. A new message is shown beside it when both fit; otherwise the control wins and the message waits above. If the long error line itself had focus, the new text replaces it and focus is dropped. |
| The reconnect overlay blocked touch only | While reconnecting, `BlocksInput` drops focus (forced, past the dialog's own guard), stops it entering the screen under the banner (`onEnter` cancels), and turns off every `ScreenBackHandler` below it (`LocalInputBlocked`), so only the banner's Log out can be reached and B does nothing. When it lifts, a dialog that was open takes focus back (the block is one of `holdsFocusWhen`'s keys), since the screen behind it can't. |
| The notice banner (#11) | It never takes focus by itself, and an open dialog keeps focus when it appears. The D-pad reaches it from the screen below when no dialog is open, scrolls its text (`keyScrollable`), and A presses Dismiss, also while reconnecting. B doesn't dismiss it. |
| Focus was hard to see | `Modifier.focusRing(shape)`: a 3 dp ring in the theme's primary color while the control has focus, on every button, chip, card and list row. A modifier node draws it, so a focus change redraws without recomposing. |
| Long text couldn't be scrolled | `Modifier.keyScrollable(state)` on the battle log, a team's text and a long battle error: the content takes focus and Up / Down scroll it a step (a held key jumps instead of queueing animations); at either end focus moves on. |

Out of scope: shortcut buttons (L/R, Select), a custom mapping, and a theme-wide focus indication in
place of `focusRing` on each control (follow-up). When a panel (not a dialog) closes, focus goes to the
first control on the screen, Compose's default when the focused control goes away.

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
    D --> BH["ScreenBackHandlers<br/>dialogs, panels, screens<br/>(off while BlocksInput blocks)"]
    D --> Noop["no-op root callback"]
    P -->|"DPAD_*, DPAD_CENTER"| C["Compose focus<br/>BottomScreen"]
    C --> FR["focusRing"]
    C --> BI["BlocksInput<br/>(reconnecting)"]
    C --> SA["ScrollArea (battle menu)<br/>focused control in view,<br/>remembersFocusBehindDialogs"]
    SA --> DH
    BI --> DH["DialogHost<br/>behindDialogs: no entry while open,<br/>focus restored on close"]
    DH --> ID["InlineDialog<br/>holds focus (OpenDialogs)"]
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
    C->>C: DialogHost: last dialog closed, focus back to Forfeit
    U->>IM: A on a move
    IM->>P: DPAD_CENTER
    P->>C: click
    C->>VM: onAction(ChooseTurn)
```

In a battle menu that is short of height (#49):

```mermaid
sequenceDiagram
    actor P as Player (D-pad)
    participant H as Header
    participant A as Scroll area
    participant E as Error line (long)
    participant T as Tiles
    participant F as Party / Forfeit
    P->>H: Down
    H->>E: focus
    P->>E: Down (scrolls the error to its end first)
    E->>T: focus moves to the chip or first tile
    T->>A: bring me into view
    P->>T: Down, Down
    T->>F: focus Party
    F->>A: scroll to the end
    P->>F: Up ... up to the header
    H->>A: scroll to the top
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

// A screen: B does what its Back button does (BackButton registers a ScreenBackHandler).
BackButton(onBack = { onAction(UserAction.Back) }, testTag = TestTags.TEAMS_BACK)

// A screen with dialogs: its content can't take focus while one is open, and gets it back after.
DialogHost {
    Column(modifier = Modifier.fillMaxSize().behindDialogs()) { /* the screen */ }
    if (confirmingForfeit) ForfeitDialog(onConfirm = { /* ... */ }, onDismiss = { confirmingForfeit = false })
}

// InlineDialog: the dialog on top holds focus while the buttons are in use.
Surface(modifier = Modifier.holdsFocusWhen(onTop)) { /* title, text, buttons */ }

// BottomScreen: while reconnecting, no focus and no Back below the banner.
BlocksInput(blocked = reconnecting != null) { Content(state, onAction) }
```

## Tests

- `BackKeysTest`: Back is consumed on press, goes back once on release, not on a canceled release;
  other keys are left alone.
- `OpenDialogsTest`: the newest dialog is on top; closing it hands back to the one below; whether any is open.
- `GamepadFocusTest` (instrumented, Compose):
  - a dialog takes focus and keeps it from every D-pad direction;
  - a dialog over another keeps focus on its own button even when Tab tries to leave;
  - closing a dialog puts focus back on its opener;
  - a blocked screen drops focus and refuses it, and a dialog open across a block gets focus back after it;
  - Back closes only the dialog on top (also over another dialog), runs the screen's Back with nothing
    open, and does nothing while blocked.
  - on the real bottom screen (#11): the notice banner is reached, scrolled and dismissed, and doesn't take focus
    from an open dialog or close with Back; a long battle error scrolls; the Share log dialog shares, cancels, closes with Back and hands focus back;
  - on a short battle screen (#49): the D-pad passes the error, chips, tiles or targets and the footer in order, with the
    focused control in view; a long error is read to its last line first; the header shows a short error and Back a
    greyed-out target; closing the move details returns to the scrolled tile, and Up from Party still goes by position;
    a new message, the countdown and the banner leave the focused tile, target or Cancel choice in view.
- `ForfeitAndLeave` (workflow test): the same on the real app, with key events injected into the bottom
  display (see [workflow_tests.md](workflow_tests.md)); also by hand on the Thor.
