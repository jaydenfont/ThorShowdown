package com.example.thorshowdown.data.diagnostics

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class DiagnosticsPrivacyTest {
    @get:Rule
    val folder = TemporaryFolder()

    @Test
    fun DiagnosticLog_SessionFullOfPrivateValues_HoldsNoneOfThem() {
        val exported = DiagnosticSession(folder.root).runAndExport()

        assertTrue(exported.contains("Crashed"))
        assertEquals(emptyList<String>(), DiagnosticSession.SECRETS.filter { exported.contains(it, ignoreCase = true) })
    }
}
