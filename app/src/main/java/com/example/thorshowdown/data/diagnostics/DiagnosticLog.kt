package com.example.thorshowdown.data.diagnostics

import java.io.File

/** The technical events a player can share with the developers. It takes no free text, so nothing private can get in. */
interface DiagnosticLog {
    /** Appends [event]. Never throws; a write that fails is logged to logcat. */
    fun record(event: DiagnosticEvent)

    /** Writes a fresh copy for sharing, or null if that fails. */
    suspend fun export(): File?
}

/** Records nothing and has nothing to share. */
object NoDiagnosticLog : DiagnosticLog {
    override fun record(event: DiagnosticEvent) = Unit

    override suspend fun export(): File? = null
}
