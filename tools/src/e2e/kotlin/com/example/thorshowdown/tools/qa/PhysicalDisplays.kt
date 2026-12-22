package com.example.thorshowdown.tools.qa

/**
 * The physical display IDs `screencap -d` and `screenrecord --display-id` take, for a real two-screen
 * device: [top] is the default display, [bottom] the other one (the Thor's touch screen).
 */
data class PhysicalDisplays(
    val top: String,
    val bottom: String,
) {
    companion object {
        private val DISPLAY_LINE = Regex("""Display id (\d+):.*uniqueId "local:(\d+)"""")
        private const val DEFAULT_DISPLAY = "0"

        /** Reads the output of `adb shell cmd display get-displays`. */
        fun parse(output: String): PhysicalDisplays {
            val ids = DISPLAY_LINE.findAll(output).associate { it.groupValues[1] to it.groupValues[2] }
            val top = checkNotNull(ids[DEFAULT_DISPLAY]) { "No default display in: $output" }
            val bottom = checkNotNull(ids.filterKeys { it != DEFAULT_DISPLAY }.values.firstOrNull()) { "No second display in: $output" }
            return PhysicalDisplays(top, bottom)
        }
    }
}
