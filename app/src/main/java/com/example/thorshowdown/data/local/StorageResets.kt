package com.example.thorshowdown.data.local

import androidx.datastore.core.CorruptionException
import java.util.concurrent.ConcurrentHashMap

/**
 * Files whose corruption handler ran, until [LocalDataSource] takes them. The handler runs before the
 * damaged file is replaced, so a mark isn't a reset yet: that's known once the operation worked. Thread-safe.
 */
class StorageResets {
    private val marks = ConcurrentHashMap<StoreKind, CorruptionException>()

    /** Records that [store]'s file is damaged and is about to be replaced. */
    fun mark(
        store: StoreKind,
        cause: CorruptionException,
    ) {
        marks[store] = cause
    }

    /** Returns [store]'s mark, if any, and removes it. */
    fun take(store: StoreKind): CorruptionException? = marks.remove(store)
}
