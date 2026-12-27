package com.example.thorshowdown.data.types

/** Works out what type a move is when used: the move's own rule first, then the user's ability. */
internal class AttackingType(
    private val battle: BattleTypes,
) {
    /** Null when the app can't tell, or when the type isn't in the battle's generation. */
    fun of(
        move: UsedMove,
        user: MoveUser,
    ): String? {
        val own = if (move.info.typeVaries) varying(move, user) else battle.moveType(move.id, move.info.type)
        val type = own?.let { withAbility(it, move, user) }
        // The new forme's ability may retype a Normal move or let it hit Ghost types.
        if (type == TypeName.NORMAL && user.changesForme) return null
        return type?.takeIf(battle::isType)
    }

    private fun varying(
        move: UsedMove,
        user: MoveUser,
    ): String? =
        when (move.id) {
            MoveId.TERA_BLAST -> user.teraType ?: TypeName.NORMAL
            MoveId.TERA_STARSTORM -> if (isStellarTerapagos(user)) TypeName.STELLAR else TypeName.NORMAL
            MoveId.IVY_CUDGEL -> IVY_CUDGEL_TYPES[user.species]
            MoveId.RAGING_BULL -> RAGING_BULL_TYPES[user.species]
            MoveId.AURA_WHEEL -> AURA_WHEEL_TYPES[user.species]
            MoveId.REVELATION_DANCE -> user.teraType?.takeIf { it != TypeName.STELLAR } ?: firstType(user)
            MoveId.HIDDEN_POWER -> HIDDEN_POWER_NAME.find(move.name)?.groupValues?.get(1)
            else -> null
        }

    /** Terapagos takes its Stellar form as it Terastallizes, before it moves. */
    private fun isStellarTerapagos(user: MoveUser): Boolean =
        user.species == TERAPAGOS_STELLAR ||
            (user.species == TERAPAGOS_TERASTAL && user.terastallizesNow)

    private fun firstType(user: MoveUser): String? {
        val base = user.typing?.base ?: user.species?.let(BaseTyping::OfSpecies) ?: return null
        val types = battle.base(base).orEmpty()
        return if (types.firstOrNull() == TypeName.NONE) types.getOrNull(1) else types.firstOrNull()
    }

    private fun withAbility(
        type: String,
        move: UsedMove,
        user: MoveUser,
    ): String {
        val keepsItsType = move.id == MoveId.REVELATION_DANCE || (move.id == MoveId.TERA_BLAST && user.teraType != null)
        return when (user.ability) {
            in NORMAL_MOVES_BECOME -> if (type == TypeName.NORMAL && !keepsItsType) NORMAL_MOVES_BECOME.getValue(user.ability) else type
            AbilityId.NORMALIZE -> if (keepsItsType || move.id == MoveId.HIDDEN_POWER) type else TypeName.NORMAL
            AbilityId.LIQUID_VOICE -> if (move.info.sound) TypeName.WATER else type
            else -> type
        }
    }

    private companion object {
        const val TERAPAGOS_STELLAR = "Terapagos-Stellar"
        const val TERAPAGOS_TERASTAL = "Terapagos-Terastal"

        /** The type follows the name: "Hidden Power Fire 60". */
        val HIDDEN_POWER_NAME = Regex("""^Hidden Power (\w+)""")

        val IVY_CUDGEL_TYPES =
            mapOf(
                "Ogerpon" to TypeName.GRASS,
                "Ogerpon-Teal-Tera" to TypeName.GRASS,
                "Ogerpon-Wellspring" to TypeName.WATER,
                "Ogerpon-Wellspring-Tera" to TypeName.WATER,
                "Ogerpon-Hearthflame" to TypeName.FIRE,
                "Ogerpon-Hearthflame-Tera" to TypeName.FIRE,
                "Ogerpon-Cornerstone" to TypeName.ROCK,
                "Ogerpon-Cornerstone-Tera" to TypeName.ROCK,
            )
        val RAGING_BULL_TYPES =
            mapOf(
                "Tauros-Paldea-Combat" to TypeName.FIGHTING,
                "Tauros-Paldea-Blaze" to TypeName.FIRE,
                "Tauros-Paldea-Aqua" to TypeName.WATER,
            )
        val AURA_WHEEL_TYPES = mapOf("Morpeko" to TypeName.ELECTRIC, "Morpeko-Hangry" to TypeName.DARK)

        val NORMAL_MOVES_BECOME =
            mapOf(
                AbilityId.AERILATE to TypeName.FLYING,
                AbilityId.PIXILATE to TypeName.FAIRY,
                AbilityId.REFRIGERATE to TypeName.ICE,
                AbilityId.GALVANIZE to TypeName.ELECTRIC,
                AbilityId.DRAGONIZE to TypeName.DRAGON,
            )
    }
}
