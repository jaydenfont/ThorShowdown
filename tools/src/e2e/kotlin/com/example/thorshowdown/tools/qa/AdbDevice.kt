package com.example.thorshowdown.tools.qa

import java.io.File

/**
 * [Device] through `adb`: logcat, instrumentation and acknowledgements here, the two screens through [screens]
 * ([EmulatorScreens], or [HardwareScreens] for an opted-in real device).
 */
class AdbDevice(
    private val adb: AdbCommands,
    private val instrumentation: String,
    private val screens: Screens,
) : Device {
    override fun prepare() {
        screens.prepare()
        adb.run(SHELL, "rm -rf $ACK_DIR && mkdir -p $ACK_DIR")
        adb.run(LOGCAT, CLEAR)
    }

    override fun startRecording(scenarioDir: File): Recording = screens.startRecording(scenarioDir)

    override fun logcat(): LogStream {
        val process = adb.start(LOGCAT, FORMAT_FLAG, THREADTIME)
        return object : LogStream {
            override val lines: Sequence<String> = process.inputStream.bufferedReader().lineSequence()

            override fun stop() {
                process.destroy()
            }
        }
    }

    override fun instrument(testClass: String): RunningInstrument {
        val process = adb.start(SHELL, "am instrument -w -e class $testClass -e $CAPTURE_ARGUMENT true $instrumentation")
        return RunningInstrument {
            process.inputStream
                .bufferedReader()
                .readText()
                .also { process.waitFor() }
        }
    }

    override fun screenshotTop(to: File) = screens.screenshotTop(to)

    override fun screenshotBottom(to: File) = screens.screenshotBottom(to)

    override fun ack(index: Int) {
        adb.run(SHELL, "touch $ACK_DIR/$ACK_PREFIX$index")
    }

    private companion object {
        const val SHELL = "shell"
        const val LOGCAT = "logcat"
        const val CLEAR = "-c"
        const val FORMAT_FLAG = "-v"
        const val THREADTIME = "threadtime"
        const val ACK_DIR = "/data/local/tmp/qa"
        const val ACK_PREFIX = "ack-"
        const val CAPTURE_ARGUMENT = "qaCapture"
    }
}
