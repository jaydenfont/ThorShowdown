package com.example.thorshowdown.data.local

import androidx.datastore.core.CorruptionException
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.stringPreferencesKey
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class ResettingDataStoreTest {
    @get:Rule
    val folder = TemporaryFolder()

    private val resets = mutableListOf<CorruptionException>()

    @Test
    fun ResettingDataStore_DamagedFile_LoadsAsEmptyReportsItOnceAndCanBeWrittenAgain() =
        runTest {
            val file = folder.root.resolve("junk.preferences_pb").apply { writeBytes(JUNK) }
            val store = resettingDataStore(file, resets::add, backgroundScope)

            assertEquals(emptyPreferences(), store.data.first())
            store.edit { it[KEY] = VALUE }

            assertEquals(VALUE, store.data.first()[KEY])
            assertEquals(1, resets.size)
        }

    @Test
    fun ResettingDataStore_NoFileYet_LoadsAsEmptyWithoutReportingAReset() =
        runTest {
            val store = resettingDataStore(folder.root.resolve("new.preferences_pb"), resets::add, backgroundScope)

            assertEquals(emptyPreferences(), store.data.first())

            assertEquals(emptyList<CorruptionException>(), resets)
        }

    private companion object {
        /** Not valid Protocol Buffers. Junk that happens to parse reads as other data, which nothing can detect. */
        val JUNK = ByteArray(64) { 0xFF.toByte() }
        val KEY = stringPreferencesKey("key")
        const val VALUE = "value"
    }
}
