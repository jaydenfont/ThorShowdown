package com.example.thorshowdown.data.diagnostics

private const val FIELD_SEPARATOR = " "
private const val VALUE_SEPARATOR = "="
private const val FRAME_SEPARATOR = ","

private const val ATTEMPT = "attempt"
private const val BATTLE = "battle"
private const val CAUSE = "cause"
private const val KIND = "kind"
private const val STORE = "store"

/** This event as `Name key=value …`, on one line. Names are spelled out, so renaming a class can't change the log. */
internal fun DiagnosticEvent.toLine(): String =
    when (this) {
        DiagnosticEvent.AppStarted -> line("AppStarted")
        DiagnosticEvent.Connected -> line("Connected")
        is DiagnosticEvent.Disconnected -> line("Disconnected", "closedByClient" to closedByClient)
        DiagnosticEvent.LoginStarted -> line("LoginStarted")
        DiagnosticEvent.LoginSucceeded -> line("LoginSucceeded")
        is DiagnosticEvent.LoginFailed -> line("LoginFailed", "reason" to reason)
        DiagnosticEvent.LoggedOut -> line("LoggedOut")
        is DiagnosticEvent.Reconnecting -> line("Reconnecting", ATTEMPT to attempt)
        is DiagnosticEvent.ReconnectEnded -> line("ReconnectEnded", ATTEMPT to attempt)
        is DiagnosticEvent.SearchChanged -> line("SearchChanged", "step" to step, "error" to error)
        is DiagnosticEvent.BattleOpened -> line("BattleOpened", BATTLE to battle)
        is DiagnosticEvent.BattleRejoined -> line("BattleRejoined", BATTLE to battle)
        is DiagnosticEvent.BattleEnded -> line("BattleEnded", BATTLE to battle)
        is DiagnosticEvent.BattleExpired -> line("BattleExpired", BATTLE to battle)
        is DiagnosticEvent.BattleClosed -> line("BattleClosed", BATTLE to battle)
        is DiagnosticEvent.RequestReceived -> line("RequestReceived", BATTLE to battle, KIND to kind, "correction" to correction)
        is DiagnosticEvent.BattleErrorReceived -> line("BattleErrorReceived", BATTLE to battle, KIND to kind)
        is DiagnosticEvent.BigErrorReceived -> line("BigErrorReceived", BATTLE to battle)
        is DiagnosticEvent.ServerMessageReceived -> line("ServerMessageReceived", "source" to source, "activity" to activity)
        is DiagnosticEvent.StorageFailed -> line("StorageFailed", STORE to store, "operation" to operation, CAUSE to cause)
        is DiagnosticEvent.StorageReset -> line("StorageReset", STORE to store, CAUSE to cause)
        is DiagnosticEvent.Crashed -> line("Crashed", *fieldsOf(trace))
    }

/** `exception1=… frames1=… exception2=…`, from the exception that was thrown to its root cause. */
private fun fieldsOf(trace: ExceptionTrace): Array<Pair<String, Any?>> =
    trace.exceptions
        .flatMapIndexed { index, exception ->
            listOf(
                "exception${index + 1}" to exception.name,
                "frames${index + 1}" to exception.frames.joinToString(FRAME_SEPARATOR),
            )
        }.toTypedArray()

/** Fields without a value are left out. */
private fun line(
    name: String,
    vararg fields: Pair<String, Any?>,
): String =
    (
        listOf(name) +
            fields.filter { it.second != null }.map { (key, value) ->
                "$key$VALUE_SEPARATOR$value"
            }
    ).joinToString(FIELD_SEPARATOR)
