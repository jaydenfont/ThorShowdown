# Both screens as one app

Design for [#14 Unify home button logic between top and bottom screen](https://github.com/jaydenfont/ThorShowdown/issues/14).
Where it fits: [architecture.md](architecture.md) (MainActivity). QA: [workflow_tests.md](workflow_tests.md).

## Purpose

The app is one activity on the top display (display 0) plus a `Presentation` on the bottom display. Before
#14, pressing Home sent only the top screen away: the bottom screen stayed up over the bottom display's
own home until the app was killed. Back did the same on the top screen, and Back on the bottom screen did
the opposite (it closed the bottom screen and left the top). Now Home sends the whole app to the
background, and coming back from the launcher or recents brings both screens back as they were. Back on
either screen goes to the app's back handling; since #9 it closes what's open and otherwise does nothing
(see [gamepad.md](gamepad.md)), so it no longer sends the app away.

## What was wrong

Checked on the emulator (API 33, secondary display) with `dumpsys window` before and after each key.

| Action | Before #14 | Why |
|---|---|---|
| Home (top screen focused) | Top: launcher. Bottom: the app, still visible. | The activity stops, but the `Presentation` is a separate `TYPE_PRESENTATION` window on another display. The system only hides the activity's own windows, and the app never hid the presentation on `onStop`. |
| Back (top screen focused) | Same as Home. | Since Android 12, Back on a launcher's root activity moves the task to the back (`onStop`, not `onDestroy`), so the same bug applies. |
| Back (bottom screen focused) | Bottom: the presentation closed. Top: the app, still visible. | A `Presentation` is a `Dialog`, and Back cancels a dialog. The window was gone for good: it only came back after a restart. |

## Decisions

| Topic | Decision |
|---|---|
| Keep the `Presentation` | The bottom screen stays a `Presentation` owned by `MainActivity`, not a second activity on display 1 (an earlier idea for #14). A second activity would be a separate task with its own lifecycle, so Home would still need the two tied together, and the shared `GameViewModel` would need an app-scoped owner. The presentation already shares the activity's ViewModel, lifecycle and saved state. |
| `BottomScreenLifecycle` | A `DefaultLifecycleObserver` on the activity. `onStart`: open the window if there isn't one, then show it. `onStop`: hide it. `onDestroy`: dismiss it. All bottom-screen visibility logic lives here and is unit tested with a fake window. |
| Hide, don't dismiss | `Dialog.hide()` keeps the window and its `ComposeView`, so `remember` state (typed text, an open panel, scroll position) is still there after Home. The ViewModel's state survives either way. |
| `BottomScreenWindow` | A small interface (`show`, `hide`, `dismiss`, `isClosed`) between the observer and the `Presentation`, so the observer can be tested without Android windows. `PresentationBottomScreen` is the real one. |
| Opening late | The window is opened on the first `onStart` instead of in `onCreate`. If there is no second display, or the system closed the window (its display went away), the next start tries again. |
| Back on the bottom screen | The presentation isn't cancelable, and its key listener sends Back to the activity's `onBackPressedDispatcher`. Back on either screen does the same thing: the bottom screen's `BackHandler`s close what's open, and with nothing open a no-op root callback makes it do nothing (#9). |
| Keyboard (#11) | The window sets `SOFT_INPUT_ADJUST_RESIZE` itself, because the activity's `windowSoftInputMode` doesn't reach a `Presentation`. The keyboard leaves about 210 dp on the emulator, so anything with a text field must scroll: the login screen does, and an `InlineDialog` with less than 300 dp scrolls as a whole card. |
| Home on the bottom screen | Not handled (see below). |

### Home while the bottom screen has focus

Since Android 10 Home goes to the home of the display that has focus, and a tap moves focus to the display
that was tapped. After a tap on the bottom screen, Home starts the bottom display's home activity, which sits
**under** the presentation window, so nothing visible happens on either screen. The app gets no callback at
all (checked: no lifecycle event, no window-focus change, no window detach), so it can't react to it.

What the Thor does here depends on AYN's launcher and is not yet checked on the device. If it is a problem
there, the follow-up options are: make the bottom window non-focusable (taps no longer move focus, so Home
and Back always go to the top display; text fields on the bottom screen need focus switched on while they are
being edited), or move the bottom screen into its own activity so the bottom display's home covers it.

## Architecture

```mermaid
flowchart TB
    subgraph activity ["MainActivity (display 0)"]
        Top["setContent { TopScreen }"]
        LC["Lifecycle<br/>(onStart / onStop / onDestroy)"]
        Back["onBackPressedDispatcher"]
    end
    BSL["BottomScreenLifecycle<br/>(DefaultLifecycleObserver)"]
    W["BottomScreenWindow<br/>(interface)"]
    PBS["PresentationBottomScreen<br/>(Presentation on display 1,<br/>ComposeView { BottomScreen })"]
    VM["GameViewModel"]

    LC -- "observed by" --> BSL
    BSL -- "show / hide / dismiss" --> W
    PBS -. implements .-> W
    BSL -- "openWindow()" --> PBS
    PBS -- "Back key" --> Back
    PBS -- "ViewModel, lifecycle and<br/>saved-state owners" --> activity
    Top --> VM
    PBS --> VM
```

## Sequence

```mermaid
sequenceDiagram
    actor P as Player
    participant Sys as Android
    participant A as MainActivity
    participant L as BottomScreenLifecycle
    participant W as PresentationBottomScreen

    Sys->>A: onCreate: setContent(TopScreen), addObserver(L)
    Sys->>A: onStart
    A->>L: onStart
    L->>W: openWindow() (first non-default display)
    L->>W: show()
    P->>Sys: Home (top screen focused)
    Sys->>A: onStop (task goes to the back)
    A->>L: onStop
    L->>W: hide() (window and Compose state kept)
    Note over Sys: Both displays show their home
    P->>Sys: Launcher icon or recents
    Sys->>A: onStart
    A->>L: onStart
    L->>W: show() (same window, same state)
    P->>Sys: App closed (finish)
    Sys->>A: onDestroy
    A->>L: onDestroy
    L->>W: dismiss()
```

## Code

```kotlin
class BottomScreenLifecycle(
    private val openWindow: () -> BottomScreenWindow?,
) : DefaultLifecycleObserver {
    private var window: BottomScreenWindow? = null

    override fun onStart(owner: LifecycleOwner) {
        currentOrNewWindow()?.show()
    }

    override fun onStop(owner: LifecycleOwner) {
        window?.hide()
    }

    override fun onDestroy(owner: LifecycleOwner) {
        window?.dismiss()
        window = null
    }

    private fun currentOrNewWindow(): BottomScreenWindow? {
        val open = window?.takeUnless { it.isClosed } ?: openWindow()
        window = open
        return open
    }
}

// MainActivity.onCreate
lifecycle.addObserver(BottomScreenLifecycle(::openBottomScreen))

// PresentationBottomScreen: Back on the bottom screen does what Back on the top screen does
window?.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE)
setCancelable(false)
setOnKeyListener { _, keyCode, event -> backKeys.onKey(keyCode, event.action, event.isCanceled) }
```

## Tests

- Unit: `BottomScreenLifecycleTest` drives a real `LifecycleRegistry` through start, stop, start again and
  destroy with a `FakeBottomScreenWindow`: shown on start, hidden (not closed) on stop, the same window shown
  again, dismissed on destroy, no display, a display added later, a window the system closed.
- Instrumented: `PresentationBottomScreenTest` opens the real window on the second display. With the real keyboard open, it
  drags every control of the login form and the team import dialog into view; it also checks that the menu fits.
- QA: `MainMenu` presses Home on the top display (`input -d 0 keyevent KEYCODE_HOME`), captures
  `InBackground` (both displays show their home), brings the app back and captures `BackFromHome` (the same
  menu). Compose's test rule only sees resumed screens, so the hidden bottom screen is checked on the
  screenshot, not by an assertion.
- Not automated: Back on the bottom screen and Home with the bottom screen focused were checked by hand on
  the emulator.
