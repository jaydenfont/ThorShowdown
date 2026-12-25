package com.example.thorshowdown.tools

import java.io.File
import java.net.URI
import java.net.http.HttpClient
import java.net.http.HttpRequest
import java.net.http.HttpResponse
import java.util.logging.Logger

/** Showdown's data tables (MIT, smogon/pokemon-showdown). */
private const val DATA_URL = "https://raw.githubusercontent.com/smogon/pokemon-showdown/master/data"
private const val MOVES_URL = "$DATA_URL/moves.ts"
private const val MOVES_TEXT_URL = "$DATA_URL/text/moves.ts"

/** Only the display names of these two are used. */
private const val ITEMS_URL = "$DATA_URL/items.ts"
private const val ABILITIES_URL = "$DATA_URL/abilities.ts"
private const val POKEDEX_URL = "$DATA_URL/pokedex.ts"
private const val TYPE_CHART_URL = "$DATA_URL/typechart.ts"

/** Older generations' overrides; not every generation has every file. */
private const val POKEDEX_OVERRIDES = "pokedex.ts"
private const val TYPE_CHART_OVERRIDES = "typechart.ts"
private const val MOVES_OVERRIDES = "moves.ts"
private val OLDER_GENERATIONS = 8 downTo 1
private val POKEDEX_GENERATIONS = setOf(8, 7, 6, 5, 4, 2, 1)
private val TYPE_CHART_GENERATIONS = setOf(8, 6, 5, 2, 1)
private const val MOVES_FILE = "moves.json"
private const val ITEMS_FILE = "items.json"
private const val ABILITIES_FILE = "abilities.json"
private const val TYPES_FILE = "types.json"
private const val HTTP_OK = 200

private val logger: Logger = Logger.getLogger("GenerateMoveData")

/**
 * Downloads Showdown's data and writes the app's bundled `moves.json`, `types.json`, `items.json` and
 * `abilities.json` to the directory in [args]. Any failed download stops it.
 */
fun main(args: Array<String>) {
    val outputDir = File(requireNotNull(args.firstOrNull()) { "Usage: GenerateMoveData <output data directory>" })
    val http = HttpClient.newHttpClient()
    outputDir.mkdirs()
    val movesTs = http.download(MOVES_URL)
    write(outputDir, MOVES_FILE, MoveDataGenerator.generate(movesTs, http.download(MOVES_TEXT_URL)))
    write(outputDir, TYPES_FILE, generateTypeData(http, movesTs))
    write(outputDir, ITEMS_FILE, NameDataGenerator.generate(http.download(ITEMS_URL)))
    write(outputDir, ABILITIES_FILE, NameDataGenerator.generate(http.download(ABILITIES_URL)))
}

private fun generateTypeData(
    http: HttpClient,
    movesTs: String,
): String =
    TypeDataGenerator.generate(
        current = ShowdownTypeSources(http.download(POKEDEX_URL), http.download(TYPE_CHART_URL), movesTs),
        older =
            OLDER_GENERATIONS.associateWith { generation ->
                ShowdownTypeSources(
                    pokedexTs = if (generation in POKEDEX_GENERATIONS) http.download(overridesUrl(generation, POKEDEX_OVERRIDES)) else "",
                    typeChartTs =
                        if (generation in TYPE_CHART_GENERATIONS) http.download(overridesUrl(generation, TYPE_CHART_OVERRIDES)) else "",
                    movesTs = http.download(overridesUrl(generation, MOVES_OVERRIDES)),
                )
            },
    )

private fun overridesUrl(
    generation: Int,
    file: String,
): String = "$DATA_URL/mods/gen$generation/$file"

private fun write(
    dir: File,
    name: String,
    content: String,
) {
    val file = File(dir, name)
    file.writeText(content)
    logger.info("Wrote ${file.length()} bytes to $file")
}

private fun HttpClient.download(url: String): String {
    val response = send(HttpRequest.newBuilder(URI(url)).build(), HttpResponse.BodyHandlers.ofString())
    check(response.statusCode() == HTTP_OK) { "GET $url returned ${response.statusCode()}" }
    return response.body()
}
