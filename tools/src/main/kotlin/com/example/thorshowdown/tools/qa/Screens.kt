package com.example.thorshowdown.tools.qa

import java.io.File
import java.io.IOException
import java.util.concurrent.TimeUnit
import java.util.logging.Logger

/** How the two screens are captured: through the emulator console, or over plain `adb` on a real device. */
interface Screens {
    /** Gets the screens ready: the secondary display present, the device awake. */
    fun prepare()

    fun startRecording(scenarioDir: File): Recording

    fun screenshotTop(to: File)

    fun screenshotBottom(to: File)
}

internal const val SHELL = "shell"
private const val WAKEUP = "input keyevent KEYCODE_WAKEUP"
internal const val GET_DISPLAYS = "cmd display get-displays"
internal const val RECORD_LIMIT_SECONDS = 180
internal const val STOP_TIMEOUT_SECONDS = 10L
internal const val SCREENCAP = "screencap -p"
internal const val EXEC_OUT = "exec-out"
internal const val PULL = "pull"
internal const val TOP_VIDEO = "top.mp4"

/**
 * A real two-screen device (the Thor), opted in with `-PallowDevice=true`. Both screens are captured with
 * `screencap -d` and `screenrecord --display-id`, by physical display ID. Wakes the device first; it must not
 * be behind a PIN.
 */
class HardwareScreens(
    private val adb: AdbCommands,
) : Screens {
    private lateinit var displays: PhysicalDisplays

    override fun prepare() {
        adb.run(SHELL, WAKEUP)
        adb.run(SHELL, "wm dismiss-keyguard")
        displays = PhysicalDisplays.parse(adb.run(SHELL, GET_DISPLAYS))
    }

    override fun startRecording(scenarioDir: File): Recording {
        val top = record(displays.top, DEVICE_TOP_VIDEO)
        val bottom = record(displays.bottom, DEVICE_BOTTOM_VIDEO)
        return Recording {
            adb.run(SHELL, "pkill -INT screenrecord")
            listOf(top, bottom).forEach { it.waitFor(STOP_TIMEOUT_SECONDS, TimeUnit.SECONDS) }
            Videos(
                top = pull(DEVICE_TOP_VIDEO, File(scenarioDir, TOP_VIDEO)),
                bottom = pull(DEVICE_BOTTOM_VIDEO, File(scenarioDir, BOTTOM_VIDEO)),
            )
        }
    }

    private fun record(
        displayId: String,
        deviceFile: String,
    ): Process {
        adb.run(SHELL, "rm -f $deviceFile")
        return adb.start(SHELL, "screenrecord --display-id $displayId --time-limit $RECORD_LIMIT_SECONDS $deviceFile")
    }

    private fun pull(
        deviceFile: String,
        to: File,
    ): File? =
        try {
            adb.run(PULL, deviceFile, to.absolutePath)
            to
        } catch (e: IOException) {
            logger.warning("Video $deviceFile failed: ${e.message}")
            null
        }

    override fun screenshotTop(to: File) = screenshot(displays.top, to)

    override fun screenshotBottom(to: File) = screenshot(displays.bottom, to)

    private fun screenshot(
        displayId: String,
        to: File,
    ) {
        val process = adb.start(EXEC_OUT, "$SCREENCAP -d $displayId")
        to.outputStream().use { process.inputStream.copyTo(it) }
        if (process.waitFor() != 0 || to.length() == 0L) throw IOException("screencap of display $displayId failed")
    }

    private companion object {
        val logger: Logger = Logger.getLogger(HardwareScreens::class.java.name)
        const val DEVICE_TOP_VIDEO = "/sdcard/qa-top.mp4"
        const val DEVICE_BOTTOM_VIDEO = "/sdcard/qa-bottom.mp4"
        const val BOTTOM_VIDEO = "bottom.mp4"
    }
}
