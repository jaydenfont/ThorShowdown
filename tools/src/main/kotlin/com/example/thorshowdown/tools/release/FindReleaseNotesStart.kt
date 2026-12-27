package com.example.thorshowdown.tools.release

import java.io.File
import java.util.logging.Logger

/** Read by the "Publish the GitHub release" step in .github/workflows/release.yml. */
private const val NOTES_START_VARIABLE = "NOTES_START_TAG"
private const val USAGE = "Usage: FindReleaseNotesStart <tag> <file with one published tag per line> <environment file>"
private const val ARGUMENT_COUNT = 3

private val logger: Logger = Logger.getLogger("FindReleaseNotesStart")

/**
 * Adds the tag that the release notes start from to an environment file (`$GITHUB_ENV`), as an empty value when
 * there is none. Any failure stops it before the file is changed.
 */
fun main(args: Array<String>) {
    require(args.size == ARGUMENT_COUNT) { USAGE }
    val (tag, publishedTagsFile, environmentFile) = args
    val start = PreviousRelease.find(tag, File(publishedTagsFile).readLines())
    logger.info(
        if (start == null) {
            "No earlier release counts for $tag, so its notes should cover the whole history (GitHub decides)"
        } else {
            "The notes of $tag start from $start"
        },
    )
    File(environmentFile).appendText("$NOTES_START_VARIABLE=${start.orEmpty()}\n")
}
