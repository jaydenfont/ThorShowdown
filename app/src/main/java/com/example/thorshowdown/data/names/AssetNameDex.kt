package com.example.thorshowdown.data.names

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
 * A bundled ID → name file, read once in the background when created. A missing or broken file is
 * logged and leaves the dex empty: the UI then shows raw IDs.
 */
class AssetNameDex(
    private val assets: AssetManager,
    scope: CoroutineScope,
    private val assetPath: String,
) : NameDex {
    private val loaded = MutableStateFlow<Map<String, String>>(emptyMap())
    override val names: StateFlow<Map<String, String>> = loaded.asStateFlow()

    init {
        scope.launch(Dispatchers.IO) { loaded.value = load() }
    }

    private fun load(): Map<String, String> =
        try {
            NameData.parse(assets.open(assetPath).bufferedReader().use { it.readText() }).also {
                logger.info { "Loaded ${it.size} names from $assetPath" }
            }
        } catch (e: IOException) {
            logger.log(Level.WARNING, "Couldn't read $assetPath", e)
            emptyMap()
        } catch (e: SerializationException) {
            logger.log(Level.WARNING, "Couldn't parse $assetPath", e)
            emptyMap()
        }

    private companion object {
        val logger: Logger = Logger.getLogger(AssetNameDex::class.java.name)
    }
}

/** The bundled item names (`assets/data/items.json`). */
class AssetItemDex(
    assets: AssetManager,
    scope: CoroutineScope,
) : ItemDex,
    NameDex by AssetNameDex(assets, scope, ITEMS_ASSET_PATH) {
    private companion object {
        const val ITEMS_ASSET_PATH = "data/items.json"
    }
}

/** The bundled ability names (`assets/data/abilities.json`). */
class AssetAbilityDex(
    assets: AssetManager,
    scope: CoroutineScope,
) : AbilityDex,
    NameDex by AssetNameDex(assets, scope, ABILITIES_ASSET_PATH) {
    private companion object {
        const val ABILITIES_ASSET_PATH = "data/abilities.json"
    }
}
