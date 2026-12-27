package com.example.thorshowdown.tools.release

import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import java.io.IOException

class FindReleaseNotesStartTest {
    @get:Rule
    val folder = TemporaryFolder()

    private val envFile by lazy { folder.newFile("env").apply { writeText("EARLIER=kept\n") } }

    @Test
    fun FindReleaseNotesStart_EarlierRelease_AddsItsTagToTheEnvironment() {
        findStart("v0.1.0-alpha.3", publishedTags("v0.1.0-alpha.2\nv0.1.0-alpha.1\n"))

        assertEquals("EARLIER=kept\nNOTES_START_TAG=v0.1.0-alpha.2\n", envFile.readText())
    }

    @Test
    fun FindReleaseNotesStart_NoEarlierRelease_AddsAnEmptyValue() {
        findStart("v0.1.0-alpha.1", publishedTags(""))

        assertEquals("EARLIER=kept\nNOTES_START_TAG=\n", envFile.readText())
    }

    @Test
    fun FindReleaseNotesStart_ReleaseListMissing_FailsAndAddsNothing() {
        assertThrows(IOException::class.java) { findStart("v0.1.0-alpha.3", File(folder.root, "missing")) }

        assertEquals("EARLIER=kept\n", envFile.readText())
    }

    private fun publishedTags(content: String) = folder.newFile("published").apply { writeText(content) }

    private fun findStart(
        tag: String,
        published: File,
    ) = main(arrayOf(tag, published.path, envFile.path))
}
