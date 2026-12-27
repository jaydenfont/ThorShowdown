package com.example.thorshowdown.data.types

import android.content.res.AssetManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.serialization.SerializationException
import java.io.IOException
import java.util.logging.Level
import java.util.logging.Logger

/**
 * The bundled type data (`assets/data/types.json`), read once in the background when created. A missing or
 * broken file is logged and leaves the dex empty: moves still work, without effectiveness labels.
 */
class AssetTypeDex(
    private val assets: AssetManager,
    scope: CoroutineScope,
) : TypeDex {
    private val loaded = MutableStateFlow(TypeData.EMPTY)
    override val types: StateFlow<TypeData> = loaded.asStateFlow()

    init {
        scope.launch(Dispatchers.IO) { loaded.value = load() }
    }

    private fun load(): TypeData =
        try {
            TypeData.parse(assets.open(ASSET_PATH).bufferedReader().use { it.readText() }).also {
                logger.info { "Loaded types of ${it.species.size} species" }
            }
        } catch (e: IOException) {
            logger.log(Level.WARNING, "Couldn't read $ASSET_PATH", e)
            TypeData.EMPTY
        } catch (e: SerializationException) {
            logger.log(Level.WARNING, "Couldn't parse $ASSET_PATH", e)
            TypeData.EMPTY
        }

    private companion object {
        val logger: Logger = Logger.getLogger(AssetTypeDex::class.java.name)
        const val ASSET_PATH = "data/types.json"
    }
}
