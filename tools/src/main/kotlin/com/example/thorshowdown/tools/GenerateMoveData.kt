package com.example.thorshowdown.tools

import java.io.File
import java.net.URI
import java.net.http.HttpClient
import java.net.http.HttpRequest
import java.net.http.HttpResponse
import java.util.logging.Logger

/** Showdown's move stats (MIT, smogon/pokemon-showdown). */
private const val MOVES_URL = "https://raw.githubusercontent.com/smogon/pokemon-showdown/master/data/moves.ts"

/** Showdown's move descriptions (MIT, smogon/pokemon-showdown). */
private const val MOVES_TEXT_URL = "https://raw.githubusercontent.com/smogon/pokemon-showdown/master/data/text/moves.ts"

/** Showdown's item and ability tables (MIT, smogon/pokemon-showdown); only their display names are used. */
private const val ITEMS_URL = "https://raw.githubusercontent.com/smogon/pokemon-showdown/master/data/items.ts"
private const val ABILITIES_URL = "https://raw.githubusercontent.com/smogon/pokemon-showdown/master/data/abilities.ts"
private const val MOVES_FILE = "moves.json"
private const val ITEMS_FILE = "items.json"
private const val ABILITIES_FILE = "abilities.json"
private const val HTTP_OK = 200

private val logger: Logger = Logger.getLogger("GenerateMoveData")

/** Downloads Showdown's data and writes the app's bundled `moves.json`, `items.json` and `abilities.json` to the directory in [args]. */
fun main(args: Array<String>) {
    val outputDir = File(requireNotNull(args.firstOrNull()) { "Usage: GenerateMoveData <output data directory>" })
    val http = HttpClient.newHttpClient()
    outputDir.mkdirs()
    write(outputDir, MOVES_FILE, MoveDataGenerator.generate(http.download(MOVES_URL), http.download(MOVES_TEXT_URL)))
    write(outputDir, ITEMS_FILE, NameDataGenerator.generate(http.download(ITEMS_URL)))
    write(outputDir, ABILITIES_FILE, NameDataGenerator.generate(http.download(ABILITIES_URL)))
}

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
