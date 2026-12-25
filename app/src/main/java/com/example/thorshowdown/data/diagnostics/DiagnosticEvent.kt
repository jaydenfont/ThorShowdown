package com.example.thorshowdown.data.diagnostics

import com.example.thorshowdown.data.local.StorageOperation
import com.example.thorshowdown.data.local.StoreKind
import com.example.thorshowdown.showdown.BattleErrorKind
import com.example.thorshowdown.showdown.LoginFailure

/**
 * Something technical that happened. Players may share these with anyone, so the rule for this type is:
 * a field is an enum, a number, a boolean, or an [ExceptionName] or [ExceptionTrace], which can only be
 * built from a `Throwable` and leave its message out. Never add a `String`. A `battle` is the battle's
 * number since the app started, from 1, not its room ID.
 */
sealed interface DiagnosticEvent {
    data object AppStarted : DiagnosticEvent

    data object Connected : DiagnosticEvent

    data class Disconnected(
        val closedByClient: Boolean,
    ) : DiagnosticEvent

    data object LoginStarted : DiagnosticEvent

    data object LoginSucceeded : DiagnosticEvent

    data class LoginFailed(
        val reason: LoginFailure,
    ) : DiagnosticEvent

    data object LoggedOut : DiagnosticEvent

    data class Reconnecting(
        val attempt: Int,
    ) : DiagnosticEvent

    /** Reconnecting stopped at [attempt]: it worked, gave up or was stopped; the login events say which. */
    data class ReconnectEnded(
        val attempt: Int,
    ) : DiagnosticEvent

    /** The ladder search moved to [step]; [error] is why it ended, if it failed. */
    data class SearchChanged(
        val step: SearchStep,
        val error: SearchErrorKind? = null,
    ) : DiagnosticEvent

    data class BattleOpened(
        val battle: Int,
    ) : DiagnosticEvent

    data class BattleRejoined(
        val battle: Int,
    ) : DiagnosticEvent

    data class BattleEnded(
        val battle: Int,
    ) : DiagnosticEvent

    data class BattleExpired(
        val battle: Int,
    ) : DiagnosticEvent

    data class BattleClosed(
        val battle: Int,
    ) : DiagnosticEvent

    /** The server asked for a decision; [correction] is whether it corrects the current request. */
    data class RequestReceived(
        val battle: Int,
        val kind: RequestKind,
        val correction: Boolean,
    ) : DiagnosticEvent

    data class BattleErrorReceived(
        val battle: Int,
        val kind: BattleErrorKind,
    ) : DiagnosticEvent

    data class BigErrorReceived(
        val battle: Int,
    ) : DiagnosticEvent

    data class ServerMessageReceived(
        val source: MessageSource,
        val activity: PlayerActivity,
    ) : DiagnosticEvent

    data class StorageFailed(
        val store: StoreKind,
        val operation: StorageOperation,
        val cause: ExceptionName,
    ) : DiagnosticEvent

    data class StorageReset(
        val store: StoreKind,
        val cause: ExceptionName,
    ) : DiagnosticEvent

    data class Crashed(
        val trace: ExceptionTrace,
    ) : DiagnosticEvent
}

enum class SearchStep { Requested, Searching, Idle }

enum class SearchErrorKind { Refused, Interrupted, NoResponse, SendFailed, ConnectionLost }

enum class RequestKind { Wait, TeamPreview, Switch, Move }

/** How a message from the server arrived. */
enum class MessageSource { Popup, SystemMessage }

/** What the player was doing. */
enum class PlayerActivity { LoggedOut, LoggingIn, Searching, InBattle, Idle }
