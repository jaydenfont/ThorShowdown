package com.example.thorshowdown.tools.qa

import java.io.File
import java.io.IOException

/** Runs `adb -s <serial> <args>` for one device. */
class AdbCommands(
    private val adb: File,
    private val serial: String,
) {
    /** Runs the command and returns its output; throws if it fails or reports `KO`. */
    fun run(vararg args: String): String {
        val process = start(*args)
        val output = process.inputStream.bufferedReader().readText()
        if (process.waitFor() != 0 || output.startsWith(CONSOLE_ERROR)) throw IOException("adb ${args.joinToString(" ")}: $output")
        return output
    }

    fun start(vararg args: String): Process =
        ProcessBuilder(listOf(adb.absolutePath, SERIAL_FLAG, serial) + args)
            .redirectErrorStream(true)
            .start()

    private companion object {
        const val SERIAL_FLAG = "-s"
        const val CONSOLE_ERROR = "KO"
    }
}
