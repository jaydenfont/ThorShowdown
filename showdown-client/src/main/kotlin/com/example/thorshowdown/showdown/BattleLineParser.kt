package com.example.thorshowdown.showdown

import java.util.logging.Logger

/** Parses the battle lines the battle log needs (`|move|`, `|switch|`, `|-damage|`, ...) into typed events. */
internal object BattleLineParser {
    private val logger = Logger.getLogger(BattleLineParser::class.java.name)
    private val TAG = Regex("""^\[([a-z-]+)]\s?(.*)$""")
    private const val FROM_TAG = "from"
    private const val OF_TAG = "of"

    /** Whether [type] is a battle line this parser turns into an event. */
    fun handles(type: String): Boolean = type in PARSERS

    /** Null when [type] isn't handled or its fields are malformed (the caller then keeps the line as `Unparsed`). */
    fun parse(
        roomId: String,
        type: String,
        fields: List<String>,
    ): ShowdownEvent? = PARSERS[type]?.invoke(roomId, type, fields)

    private val PARSERS: Map<String, (String, String, List<String>) -> ShowdownEvent?> =
        mapOf(
            Protocol.MessageType.SWITCH to { room, type, fields -> switched(room, fields, dragged = false) },
            Protocol.MessageType.DRAG to { room, type, fields -> switched(room, fields, dragged = true) },
            Protocol.MessageType.MOVE to { room, type, fields -> moveUsed(room, fields) },
            Protocol.MessageType.DAMAGE to
                { room, type, fields -> hpChange(room, fields) { r, p, c, s -> ShowdownEvent.Damaged(r, p, c, s) } },
            Protocol.MessageType.HEAL to {
                room,
                type,
                fields,
                ->
                hpChange(room, fields) { r, p, c, s -> ShowdownEvent.Healed(r, p, c, s) }
            },
            Protocol.MessageType.STATUS to { room, type, fields -> statusInflicted(room, fields) },
            Protocol.MessageType.CURE_STATUS to { room, type, fields -> statusCured(room, fields) },
            Protocol.MessageType.BOOST to { room, type, fields -> statChanged(room, fields, sign = 1) },
            Protocol.MessageType.UNBOOST to { room, type, fields -> statChanged(room, fields, sign = -1) },
            Protocol.MessageType.WEATHER to { room, type, fields -> weatherChanged(room, fields) },
            Protocol.MessageType.CANT to { room, type, fields -> couldntMove(room, fields) },
            Protocol.MessageType.TERASTALLIZE to { room, type, fields -> terastallized(room, fields) },
            // `|-mega|POKEMON|BASE SPECIES|STONE` and `|-burst|POKEMON|BASE SPECIES|ITEM`.
            Protocol.MessageType.MEGA to
                { room, type, fields -> itemField(fields)?.let { ShowdownEvent.MegaEvolved(room, PokemonRef.parse(fields[0]), it) } },
            Protocol.MessageType.BURST to
                { room, type, fields -> itemField(fields)?.let { ShowdownEvent.UltraBurst(room, PokemonRef.parse(fields[0]), it) } },
            Protocol.MessageType.SWAP to { room, type, fields -> swapped(room, fields) },
            Protocol.MessageType.DETAILS_CHANGE to { room, type, fields -> formeChanged(room, fields, permanent = true) },
            Protocol.MessageType.FORME_CHANGE to { room, type, fields -> formeChanged(room, fields, permanent = false) },
            Protocol.MessageType.REPLACE to { room, type, fields -> illusionEnded(room, fields) },
            Protocol.MessageType.ACTIVATE to { room, type, fields -> activated(room, fields) },
            Protocol.MessageType.START to { room, type, fields -> effectStarted(room, fields) },
            Protocol.MessageType.END to { room, type, fields -> effectEnded(room, fields) },
            Protocol.MessageType.TRANSFORM to { room, type, fields -> transformed(room, fields) },
            Protocol.MessageType.FAINT to
                { room, type, fields -> fields.firstOrNull()?.let { ShowdownEvent.Fainted(room, PokemonRef.parse(it)) } },
        )

    private fun switched(
        roomId: String,
        fields: List<String>,
        dragged: Boolean,
    ): ShowdownEvent.Switched? {
        if (fields.size < SWITCH_FIELDS) return null
        return ShowdownEvent.Switched(
            roomId,
            PokemonRef.parse(fields[0]),
            PokemonDetails.parse(fields[1]),
            PokemonCondition.parse(fields[2]),
            dragged,
            teraTypeIn(fields[1]),
        )
    }

    /** The type in the details' `tera:TYPE`, sent once a Pokémon has Terastallized. */
    private fun teraTypeIn(details: String): String? =
        details
            .split(DETAILS_SEPARATOR)
            .map(String::trim)
            .firstOrNull { it.startsWith(TERA_PREFIX) }
            ?.removePrefix(TERA_PREFIX)
            ?.takeIf { it.isNotBlank() }

    private fun moveUsed(
        roomId: String,
        fields: List<String>,
    ): ShowdownEvent.MoveUsed? {
        if (fields.size < MOVE_FIELDS) return null
        return ShowdownEvent.MoveUsed(
            roomId,
            PokemonRef.parse(fields[0]),
            fields[1],
            fields.getOrNull(2)?.takeIf(::isTarget)?.let(PokemonRef::parse),
        )
    }

    private fun hpChange(
        roomId: String,
        fields: List<String>,
        build: (String, PokemonRef, PokemonCondition, String?) -> ShowdownEvent,
    ): ShowdownEvent? {
        if (fields.size < HP_CHANGE_FIELDS) return null
        return build(roomId, PokemonRef.parse(fields[0]), PokemonCondition.parse(fields[1]), tag(fields, FROM_TAG))
    }

    private fun statusInflicted(
        roomId: String,
        fields: List<String>,
    ): ShowdownEvent.StatusInflicted? {
        if (fields.size < STATUS_FIELDS) return null
        val status = statusOf(fields[1]) ?: return null
        return ShowdownEvent.StatusInflicted(roomId, PokemonRef.parse(fields[0]), status)
    }

    private fun statusCured(
        roomId: String,
        fields: List<String>,
    ): ShowdownEvent.StatusCured? {
        if (fields.size < STATUS_FIELDS) return null
        return ShowdownEvent.StatusCured(roomId, PokemonRef.parse(fields[0]), statusOf(fields[1]))
    }

    private fun statChanged(
        roomId: String,
        fields: List<String>,
        sign: Int,
    ): ShowdownEvent.StatChanged? {
        if (fields.size < STAT_FIELDS) return null
        val stages = fields[2].toIntOrNull() ?: return null
        return ShowdownEvent.StatChanged(roomId, PokemonRef.parse(fields[0]), fields[1], sign * stages)
    }

    private fun weatherChanged(
        roomId: String,
        fields: List<String>,
    ): ShowdownEvent.WeatherChanged? {
        val weather = fields.firstOrNull() ?: return null
        return ShowdownEvent.WeatherChanged(
            roomId,
            weather.takeIf { it != NO_WEATHER },
            upkeep = fields.drop(1).any { TAG.matchEntire(it)?.groupValues?.get(1) == UPKEEP_TAG },
        )
    }

    private fun couldntMove(
        roomId: String,
        fields: List<String>,
    ): ShowdownEvent.CouldntMove? {
        if (fields.size < CANT_FIELDS) return null
        return ShowdownEvent.CouldntMove(roomId, PokemonRef.parse(fields[0]), fields[1], fields.getOrNull(2)?.takeIf(::isTarget))
    }

    /** The item that triggered a Mega Evolution or Ultra Burst, the third field; null when it's missing. */
    private fun itemField(fields: List<String>): String? = fields.getOrNull(ITEM_FIELD)?.takeIf { it.isNotBlank() }

    private fun terastallized(
        roomId: String,
        fields: List<String>,
    ): ShowdownEvent.Terastallized? {
        if (fields.size < TERA_FIELDS) return null
        return ShowdownEvent.Terastallized(roomId, PokemonRef.parse(fields[0]), fields[1])
    }

    private fun swapped(
        roomId: String,
        fields: List<String>,
    ): ShowdownEvent.Swapped? {
        if (fields.size < SWAP_FIELDS) return null
        val position = fields[1].toIntOrNull() ?: return null
        return ShowdownEvent.Swapped(roomId, PokemonRef.parse(fields[0]), position)
    }

    /** `|detailschange|` gives full details (`Mimikyu-Busted, L82, M`), `|-formechange|` just the species. */
    private fun formeChanged(
        roomId: String,
        fields: List<String>,
        permanent: Boolean,
    ): ShowdownEvent.FormeChanged? {
        if (fields.size < FORME_FIELDS || fields[1].isBlank()) return null
        val species = PokemonDetails.parse(fields[1]).species
        return ShowdownEvent.FormeChanged(roomId, PokemonRef.parse(fields[0]), species, permanent)
    }

    private fun illusionEnded(
        roomId: String,
        fields: List<String>,
    ): ShowdownEvent.IllusionEnded? {
        if (fields.size < FORME_FIELDS || fields[1].isBlank()) return null
        return ShowdownEvent.IllusionEnded(roomId, PokemonRef.parse(fields[0]), PokemonDetails.parse(fields[1]))
    }

    private fun activated(
        roomId: String,
        fields: List<String>,
    ): ShowdownEvent.Activated? {
        if (fields.size < ACTIVATE_FIELDS || fields[0].isBlank()) return null
        return ShowdownEvent.Activated(roomId, PokemonRef.parse(fields[0]), fields[1], otherPokemon(fields))
    }

    private fun effectStarted(
        roomId: String,
        fields: List<String>,
    ): ShowdownEvent.EffectStarted? {
        if (!hasLeadingFields(fields, EFFECT_FIELDS)) return null
        val detail = fields.getOrNull(2)?.takeIf { it.isNotBlank() && !TAG.matches(it) }
        return ShowdownEvent.EffectStarted(roomId, PokemonRef.parse(fields[0]), fields[1], detail, otherPokemon(fields))
    }

    private fun effectEnded(
        roomId: String,
        fields: List<String>,
    ): ShowdownEvent.EffectEnded? {
        if (!hasLeadingFields(fields, EFFECT_FIELDS)) return null
        return ShowdownEvent.EffectEnded(roomId, PokemonRef.parse(fields[0]), fields[1])
    }

    private fun transformed(
        roomId: String,
        fields: List<String>,
    ): ShowdownEvent.Transformed? {
        if (!hasLeadingFields(fields, TRANSFORM_FIELDS)) return null
        return ShowdownEvent.Transformed(roomId, PokemonRef.parse(fields[0]), PokemonRef.parse(fields[1]))
    }

    /** Whether the first [count] fields are there, with none blank or a tag. */
    private fun hasLeadingFields(
        fields: List<String>,
        count: Int,
    ): Boolean = fields.size >= count && fields.take(count).none { it.isBlank() || TAG.matches(it) }

    /** The Pokémon in the `[of]` tag, if any. */
    private fun otherPokemon(fields: List<String>): PokemonRef? = tag(fields, OF_TAG)?.takeIf { it.isNotBlank() }?.let(PokemonRef::parse)

    private fun statusOf(code: String): Status? = Status.entries.firstOrNull { it.code == code }

    private fun isTarget(field: String): Boolean = field.isNotEmpty() && !TAG.matches(field)

    private fun tag(
        fields: List<String>,
        name: String,
    ): String? =
        fields.firstNotNullOfOrNull { field ->
            TAG
                .matchEntire(field)
                ?.takeIf { it.groupValues[1] == name }
                ?.groupValues
                ?.get(2)
        }

    private const val NO_WEATHER = "none"
    private const val UPKEEP_TAG = "upkeep"
    private const val STATUS_FIELDS = 2
    private const val STAT_FIELDS = 3
    private const val CANT_FIELDS = 2
    private const val TERA_FIELDS = 2

    /** `-mega` and `-burst`: the pokemon, its base species, then the item. */
    private const val ITEM_FIELD = 2
    private const val SWITCH_FIELDS = 3
    private const val MOVE_FIELDS = 2
    private const val HP_CHANGE_FIELDS = 2
    private const val SWAP_FIELDS = 2
    private const val FORME_FIELDS = 2
    private const val ACTIVATE_FIELDS = 2
    private const val EFFECT_FIELDS = 2
    private const val TRANSFORM_FIELDS = 2
    private const val DETAILS_SEPARATOR = ","
    private const val TERA_PREFIX = "tera:"
}
