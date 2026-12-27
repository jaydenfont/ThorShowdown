package com.example.thorshowdown.tools.release

import java.math.BigInteger

/** How finished a release is, in semver order. [label] is how a tag names it; a full release has none. */
enum class ReleaseStage(
    val label: String?,
) {
    Alpha("alpha"),
    Beta("beta"),
    Rc("rc"),
    Full(null),
}

/** The version in a release tag, ordered as semver does. [preRelease] is the N of `-alpha.N`, 0 for a full release. */
data class ReleaseVersion(
    val major: BigInteger,
    val minor: BigInteger,
    val patch: BigInteger,
    val stage: ReleaseStage,
    val preRelease: BigInteger,
) : Comparable<ReleaseVersion> {
    override fun compareTo(other: ReleaseVersion): Int = ORDER.compare(this, other)

    companion object {
        private const val NUMBER = "(0|[1-9][0-9]*)"
        private val LABELS = ReleaseStage.entries.mapNotNull { it.label }.joinToString("|")
        private val TAG = Regex("""v$NUMBER\.$NUMBER\.$NUMBER(?:-($LABELS)\.$NUMBER)?""")
        private val ORDER = compareBy(ReleaseVersion::major, { it.minor }, { it.patch }, { it.stage }, { it.preRelease })

        /** The version of a tag in the form context/design/release.md sets, or null for any other tag. */
        fun parse(tag: String): ReleaseVersion? {
            val (major, minor, patch, label, preRelease) = TAG.matchEntire(tag)?.destructured ?: return null
            return ReleaseVersion(
                major.toBigInteger(),
                minor.toBigInteger(),
                patch.toBigInteger(),
                ReleaseStage.entries.first { it.label.orEmpty() == label },
                preRelease.ifEmpty { "0" }.toBigInteger(),
            )
        }
    }
}
