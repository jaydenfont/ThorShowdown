package com.example.thorshowdown.data.local

import androidx.datastore.core.CorruptionException
import androidx.datastore.core.DataStore
import androidx.datastore.core.handlers.ReplaceFileCorruptionHandler
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.emptyPreferences
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import java.io.File

/**
 * A preferences DataStore in [file] that starts empty again when the file is damaged, instead of failing
 * for good. [onReset] is called just before the damaged file is replaced, which may still fail. Its work
 * runs in [scope]. Only one may be open per file at a time.
 */
fun resettingDataStore(
    file: File,
    onReset: (CorruptionException) -> Unit,
    scope: CoroutineScope = CoroutineScope(Dispatchers.IO + SupervisorJob()),
): DataStore<Preferences> =
    PreferenceDataStoreFactory.create(
        corruptionHandler =
            ReplaceFileCorruptionHandler { cause ->
                onReset(cause)
                emptyPreferences()
            },
        scope = scope,
        produceFile = { file },
    )
