/*
 * The target rules are ported from Pokémon Showdown's `sim/battle.ts` (`validTargetLoc`) and
 * `sim/battle-actions.ts` (`targetTypeChoices`), MIT License, Copyright (c) 2011-2026 Guangcong Luo
 * and other contributors. See THIRD_PARTY.md.
 */
package com.example.thorshowdown.showdown

import kotlinx.serialization.KSerializer
import kotlinx.serialization.Serializable
import kotlinx.serialization.descriptors.PrimitiveKind
import kotlinx.serialization.descriptors.PrimitiveSerialDescriptor
import kotlinx.serialization.descriptors.SerialDescriptor
import kotlinx.serialization.encoding.Decoder
import kotlinx.serialization.encoding.Encoder
import java.util.logging.Logger
import kotlin.math.abs

/**
 * Who a move can hit, from the request's `target` field. Only [needsChoice] types take a target,
 * and only when each side has more than one active slot.
 */
@Serializable(with = MoveTargetSerializer::class)
public enum class MoveTarget(
    internal val wireName: String,
    /** Whether the player picks a target for this move in doubles. */
    public val needsChoice: Boolean,
) {
    Normal("normal", needsChoice = true),
    Any("any", needsChoice = true),
    AdjacentAlly("adjacentAlly", needsChoice = true),
    AdjacentAllyOrSelf("adjacentAllyOrSelf", needsChoice = true),
    AdjacentFoe("adjacentFoe", needsChoice = true),
    Self("self", needsChoice = false),
    AllAdjacent("allAdjacent", needsChoice = false),
    AllAdjacentFoes("allAdjacentFoes", needsChoice = false),
    Allies("allies", needsChoice = false),
    AllySide("allySide", needsChoice = false),
    AllyTeam("allyTeam", needsChoice = false),
    FoeSide("foeSide", needsChoice = false),
    All("all", needsChoice = false),
    RandomNormal("randomNormal", needsChoice = false),
    Scripted("scripted", needsChoice = false),

    /** A target type this library doesn't know; no target is sent. */
    Unknown("", needsChoice = false),
    ;

    /**
     * The targets the player may pick for this move from our slot [ourSlot] (1-based, left to right)
     * when each side has [slotsPerSide] active slots: foes first, then our own side, each left to right.
     * Empty when no target is picked: the move needs none, or the battle is singles.
     */
    public fun validTargets(
        ourSlot: Int,
        slotsPerSide: Int,
    ): List<TargetLoc> {
        if (!needsChoice || slotsPerSide < MIN_SLOTS_FOR_TARGETS) return emptyList()
        val slots = 1..slotsPerSide
        val candidates = slots.map(TargetLoc::foe) + slots.map(TargetLoc::ally)
        return candidates.filter { isValid(it, ourSlot, slotsPerSide) }
    }

    /** Showdown's `validTargetLoc`, for two sides facing each other (not free-for-all). */
    private fun isValid(
        target: TargetLoc,
        ourSlot: Int,
        slotsPerSide: Int,
    ): Boolean {
        val sourceLoc = -ourSlot
        val isSelf = target.value == sourceLoc
        val isAdjacent =
            if (target.isFoe) {
                val acrossFromTarget = -(slotsPerSide + 1 - target.value)
                abs(acrossFromTarget - sourceLoc) <= 1
            } else {
                abs(target.value - sourceLoc) == 1
            }
        return when (this) {
            Normal -> isAdjacent
            AdjacentAlly -> isAdjacent && !target.isFoe
            AdjacentAllyOrSelf -> (isAdjacent && !target.isFoe) || isSelf
            AdjacentFoe -> isAdjacent && target.isFoe
            Any -> !isSelf
            else -> false
        }
    }

    public companion object {
        private const val MIN_SLOTS_FOR_TARGETS = 2
        private val logger = Logger.getLogger(MoveTarget::class.java.name)

        /** The target type named [wireName], or [Unknown] (logged) for one this library doesn't know. */
        public fun fromWireName(wireName: String): MoveTarget =
            entries.firstOrNull { it != Unknown && it.wireName == wireName }
                ?: Unknown.also { logger.warning("Unknown move target type '$wireName'") }
    }
}

/**
 * Where a move is aimed, as Showdown counts it: foes are positive and our own side negative, each
 * numbered from 1 by slot (`+1` is the foe on the left, `-2` our right slot).
 */
@JvmInline
public value class TargetLoc(
    public val value: Int,
) {
    /** Whether the target is on the opposing side. */
    public val isFoe: Boolean get() = value > 0

    /** The target's slot on its side, 1-based. */
    public val slot: Int get() = abs(value)

    /** The location as sent in a choice, e.g. `+1` or `-2`. */
    public fun toProtocol(): String = if (isFoe) "$FOE_SIGN$value" else value.toString()

    public companion object {
        private const val FOE_SIGN = "+"

        /** The foe in [slot] (1-based). */
        public fun foe(slot: Int): TargetLoc = TargetLoc(slot)

        /** Our own side's [slot] (1-based), including the user itself. */
        public fun ally(slot: Int): TargetLoc = TargetLoc(-slot)
    }
}

internal object MoveTargetSerializer : KSerializer<MoveTarget> {
    override val descriptor: SerialDescriptor = PrimitiveSerialDescriptor("MoveTarget", PrimitiveKind.STRING)

    override fun deserialize(decoder: Decoder): MoveTarget = MoveTarget.fromWireName(decoder.decodeString())

    override fun serialize(
        encoder: Encoder,
        value: MoveTarget,
    ) {
        encoder.encodeString(value.wireName)
    }
}
