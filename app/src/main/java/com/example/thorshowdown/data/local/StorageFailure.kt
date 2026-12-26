package com.example.thorshowdown.data.local

import java.io.IOException

/** What the app keeps on the device, one file each. */
enum class StoreKind { Login, Formats, Teams }

/** What was being done to a store. [Reset] is DataStore replacing a damaged file with an empty one. */
enum class StorageOperation { Read, Save, Delete, Reset }

/** An [operation] on [store] that failed, or a [StorageOperation.Reset] that lost what was saved, because of [cause]. */
class StorageFailure(
    val store: StoreKind,
    val operation: StorageOperation,
    val cause: IOException,
)
