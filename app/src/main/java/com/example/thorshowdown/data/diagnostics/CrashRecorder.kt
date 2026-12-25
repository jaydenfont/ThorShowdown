package com.example.thorshowdown.data.diagnostics

import java.lang.Thread.UncaughtExceptionHandler

/** Records a crash in [log], then lets [previous] handle it as if this weren't here. The app still crashes. */
class CrashRecorder(
    private val log: DiagnosticLog,
    private val previous: UncaughtExceptionHandler?,
) : UncaughtExceptionHandler {
    override fun uncaughtException(
        thread: Thread,
        exception: Throwable,
    ) {
        // Whatever goes wrong while recording (even running out of memory), the crash itself must still be handled.
        try {
            log.record(DiagnosticEvent.Crashed(ExceptionTrace.of(exception)))
        } finally {
            previous?.uncaughtException(thread, exception)
        }
    }

    companion object {
        /** Records every crash from now on in [log]. */
        fun install(log: DiagnosticLog) {
            Thread.setDefaultUncaughtExceptionHandler(CrashRecorder(log, Thread.getDefaultUncaughtExceptionHandler()))
        }
    }
}
