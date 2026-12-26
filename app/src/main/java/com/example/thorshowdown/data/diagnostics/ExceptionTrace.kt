package com.example.thorshowdown.data.diagnostics

/** The class name of an exception, without its message, which may hold anything. */
class ExceptionName private constructor(
    private val className: String,
) {
    override fun toString(): String = className

    companion object {
        fun of(exception: Throwable) = ExceptionName(exception.javaClass.name)
    }
}

/** What crashed and where: an exception and its causes as class names and stack frames, without their messages. */
class ExceptionTrace private constructor(
    internal val exceptions: List<TracedException>,
) {
    /** One exception and its innermost frames, as `class.method:line`. */
    internal class TracedException(
        val name: ExceptionName,
        val frames: List<String>,
    )

    companion object {
        private const val MAX_EXCEPTIONS = 5
        private const val MAX_FRAMES = 30

        /** Traces [exception] and its causes, at most [MAX_EXCEPTIONS] in all with [MAX_FRAMES] frames each. */
        fun of(exception: Throwable) =
            ExceptionTrace(
                generateSequence(exception) { it.cause }
                    .take(MAX_EXCEPTIONS)
                    .map { TracedException(ExceptionName.of(it), it.stackTrace.take(MAX_FRAMES).map(::frameOf)) }
                    .toList(),
            )

        private fun frameOf(frame: StackTraceElement): String = "${frame.className}.${frame.methodName}:${frame.lineNumber}"
    }
}
