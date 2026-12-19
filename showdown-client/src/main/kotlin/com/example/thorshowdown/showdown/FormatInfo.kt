package com.example.thorshowdown.showdown

/**
 * One format from the server's `|formats|` catalogue. [section] is the heading it's listed under
 * (e.g. "S/V Singles"). [presetTeam] formats (random battles) are played without uploading a team;
 * [searchable] formats can be searched on the ladder.
 */
public data class FormatInfo(
    val id: String,
    val name: String,
    val section: String,
    val presetTeam: Boolean,
    val searchable: Boolean,
)
