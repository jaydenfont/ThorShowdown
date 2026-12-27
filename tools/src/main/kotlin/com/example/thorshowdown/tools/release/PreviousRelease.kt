package com.example.thorshowdown.tools.release

/** Finds the release that a new release's notes start from. */
object PreviousRelease {
    /**
     * The newest of [publishedTags] older than [tag], or null if there is none. For a full release only full
     * releases count, so its notes cover all its pre-releases. Published tags that aren't versions are ignored.
     *
     * @throws IllegalArgumentException if [tag] isn't a version.
     */
    fun find(
        tag: String,
        publishedTags: List<String>,
    ): String? {
        val released = requireNotNull(ReleaseVersion.parse(tag)) { "Not a release tag (vX.Y.Z or vX.Y.Z-alpha|beta|rc.N): '$tag'" }
        return publishedTags
            .mapNotNull { published -> ReleaseVersion.parse(published)?.let { version -> published to version } }
            .filter { (_, version) -> version < released }
            .filter { (_, version) -> released.stage != ReleaseStage.Full || version.stage == ReleaseStage.Full }
            .maxByOrNull { (_, version) -> version }
            ?.first
    }
}
