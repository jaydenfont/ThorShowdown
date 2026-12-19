package com.example.thorshowdown.tools.qa

import java.io.File
import java.io.IOException
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import java.util.concurrent.TimeUnit
import java.util.logging.Logger

/**
 * The Android emulator. The bottom screen is its secondary display, which `screencap` can't see, so it is
 * captured through the emulator console (`adb emu screenrecord`), whose console index is 1.
 * The console writes files on the host and can't take paths with spaces, so those land in
 * [staging] first and are moved into the run folder.
 */
class EmulatorScreens(
    private val adb: AdbCommands,
    private val staging: File = File(System.getProperty(TMP_DIR_PROPERTY), STAGING_DIR),
) : Screens {
    init {
        require(SPACE !in staging.absolutePath) { "Emulator console paths can't contain spaces: $staging" }
    }

    override fun prepare() {
        ensureSecondaryDisplay()
        adb.run(SHELL, "input keyevent $WAKEUP_KEY")
        staging.deleteRecursively()
        staging.mkdirs()
    }

    private fun ensureSecondaryDisplay() {
        val displays = DISPLAY_LINE.findAll(adb.run(SHELL, GET_DISPLAYS)).count()
        if (displays >= 2) return
        logger.info("Adding the emulator's secondary display")
        adb.run(EMU, ADD_SECONDARY_DISPLAY)
        TimeUnit.MILLISECONDS.sleep(DISPLAY_SETTLE_MILLIS)
    }

    override fun startRecording(scenarioDir: File): Recording {
        adb.run(SHELL, "rm -f $DEVICE_TOP_VIDEO")
        val top = adb.start(SHELL, "screenrecord --time-limit $RECORD_LIMIT_SECONDS $DEVICE_TOP_VIDEO")
        val stagedBottom = File(staging, BOTTOM_VIDEO)
        adb.run(EMU, "screenrecord start --display $BOTTOM_CONSOLE_DISPLAY --time-limit $RECORD_LIMIT_SECONDS ${stagedBottom.absolutePath}")
        return Recording {
            Videos(top = stopTop(top, File(scenarioDir, TOP_VIDEO)), bottom = stopBottom(stagedBottom, File(scenarioDir, BOTTOM_VIDEO)))
        }
    }

    private fun stopTop(
        recorder: Process,
        to: File,
    ): File? =
        try {
            adb.run(SHELL, "pkill -INT screenrecord")
            recorder.waitFor(STOP_TIMEOUT_SECONDS, TimeUnit.SECONDS)
            adb.run(PULL, DEVICE_TOP_VIDEO, to.absolutePath)
            to
        } catch (e: IOException) {
            logger.warning("Top screen video failed: ${e.message}")
            null
        }

    private fun stopBottom(
        staged: File,
        to: File,
    ): File? =
        try {
            adb.run(EMU, "screenrecord stop")
            awaitFile(staged)
            Files.move(staged.toPath(), to.toPath(), StandardCopyOption.REPLACE_EXISTING)
            to
        } catch (e: IOException) {
            logger.warning("Bottom screen video failed: ${e.message}")
            null
        }

    override fun screenshotTop(to: File) {
        val process = adb.start(EXEC_OUT, SCREENCAP)
        to.outputStream().use { process.inputStream.copyTo(it) }
        if (process.waitFor() != 0 || to.length() == 0L) throw IOException("screencap failed")
    }

    override fun screenshotBottom(to: File) {
        val shots = File(staging, SHOTS_DIR).apply { deleteRecursively() }.apply { mkdirs() }
        adb.run(EMU, "screenrecord screenshot ${shots.absolutePath} --display $BOTTOM_CONSOLE_DISPLAY")
        val shot = awaitAnyFile(shots)
        Files.move(shot.toPath(), to.toPath(), StandardCopyOption.REPLACE_EXISTING)
    }

    /** The emulator writes console captures asynchronously; wait until the file is complete. */
    private fun awaitFile(file: File) {
        poll { file.takeIf { it.exists() && it.length() > 0 && stable(it) } } ?: throw IOException("Never written: $file")
    }

    private fun awaitAnyFile(dir: File): File =
        poll { dir.listFiles()?.firstOrNull { it.length() > 0 && stable(it) } } ?: throw IOException("No screenshot in $dir")

    private fun stable(file: File): Boolean {
        val size = file.length()
        TimeUnit.MILLISECONDS.sleep(STABLE_CHECK_MILLIS)
        return file.length() == size
    }

    private fun <T : Any> poll(check: () -> T?): T? {
        val deadline = System.currentTimeMillis() + FILE_TIMEOUT_MILLIS
        while (System.currentTimeMillis() < deadline) {
            check()?.let { return it }
            TimeUnit.MILLISECONDS.sleep(POLL_MILLIS)
        }
        return null
    }

    private companion object {
        val logger: Logger = Logger.getLogger(EmulatorScreens::class.java.name)
        val DISPLAY_LINE = Regex("""(?m)^\s*Display id \d+""")
        const val TMP_DIR_PROPERTY = "java.io.tmpdir"
        const val STAGING_DIR = "thorshowdown-qa"
        const val SHOTS_DIR = "shots"
        const val SPACE = ' '
        const val EMU = "emu"
        const val WAKEUP_KEY = "KEYCODE_WAKEUP"
        const val ADD_SECONDARY_DISPLAY = "multidisplay add 1 1240 1080 400 0"
        const val DEVICE_TOP_VIDEO = "/sdcard/qa-top.mp4"
        const val BOTTOM_VIDEO = "bottom.webm"
        const val BOTTOM_CONSOLE_DISPLAY = 1
        const val DISPLAY_SETTLE_MILLIS = 2_000L
        const val FILE_TIMEOUT_MILLIS = 10_000L
        const val POLL_MILLIS = 100L
        const val STABLE_CHECK_MILLIS = 200L
    }
}
