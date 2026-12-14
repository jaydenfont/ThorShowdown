package com.example.thorshowdown.tools.qa

import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class PhysicalDisplaysTest {
    @Test
    fun PhysicalDisplays_ThorOutput_TopIsTheDefaultDisplayAndBottomTheOther() {
        val displays = PhysicalDisplays.parse(THOR_OUTPUT)

        assertEquals(PhysicalDisplays(top = "4630946441858561667", bottom = "4630946482288158084"), displays)
    }

    @Test
    fun PhysicalDisplays_OnlyOneDisplay_Fails() {
        assertThrows(IllegalStateException::class.java) { PhysicalDisplays.parse(ONE_DISPLAY) }
    }

    @Test
    fun QaRun_NonEmulatorWithoutOptIn_Refuses() {
        assertThrows(IllegalArgumentException::class.java) { QaRun.requireAllowed("ca99314c", allowDevice = false) }
    }

    @Test
    fun QaRun_NonEmulatorWithOptIn_IsAccepted() {
        QaRun.requireAllowed("ca99314c", allowDevice = true)
    }

    @Test
    fun QaRun_EmulatorWithoutOptIn_IsAccepted() {
        QaRun.requireAllowed("emulator-5554", allowDevice = false)
    }

    private companion object {
        val THOR_OUTPUT =
            """
            Displays:
              Display id 0: DisplayInfo{"Built-in Screen", displayId 0", FLAG_TRUSTED, real 1920 x 1080, type INTERNAL, uniqueId "local:4630946441858561667", app 1920 x 1025}, isValid=true
              Display id 4: DisplayInfo{"Screen-2", displayId 4", FLAG_PRESENTATION, real 1240 x 1080, type INTERNAL, uniqueId "local:4630946482288158084", app 1240 x 1025}, isValid=true
            """.trimIndent()

        val ONE_DISPLAY =
            """
            Displays:
              Display id 0: DisplayInfo{"Built-in Screen", displayId 0", uniqueId "local:4630946441858561667"}, isValid=true
            """.trimIndent()
    }
}
