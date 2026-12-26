package com.example.thorshowdown.showdown

/** Room ID used for events that don't belong to a room. */
public const val GLOBAL_ROOM_ID: String = ""

/** A typed message received from the Showdown server. */
public sealed interface ShowdownEvent {
    /** Room the event belongs to, or [GLOBAL_ROOM_ID]. */
    public val roomId: String

    /** The connection to the server is open. */
    public data object Connected : ShowdownEvent {
        override val roomId: String = GLOBAL_ROOM_ID
    }

    /**
     * The connection closed ([reason] if known). [closedByClient] is true when [ShowdownClient.disconnect]
     * closed it, and false when it dropped: the server closed it or the network failed.
     */
    public data class Disconnected(
        val reason: String?,
        val closedByClient: Boolean,
    ) : ShowdownEvent {
        override val roomId: String = GLOBAL_ROOM_ID
    }

    /** Challenge string needed to log in on this connection. */
    public data class ChallStr(
        val challstr: String,
    ) : ShowdownEvent {
        override val roomId: String = GLOBAL_ROOM_ID
    }

    /** The server's view of who this connection is. [named] is true once logged in as [name]. */
    public data class UpdateUser(
        val name: String,
        val named: Boolean,
        val avatar: String,
    ) : ShowdownEvent {
        override val roomId: String = GLOBAL_ROOM_ID
    }

    /** Login was refused because [name] is taken or reserved. */
    public data class NameTaken(
        val name: String,
        val message: String,
    ) : ShowdownEvent {
        override val roomId: String = GLOBAL_ROOM_ID
    }

    /** A message the server wants shown to the user. `||` in [message] marks a line break. */
    public data class Popup(
        val message: String,
    ) : ShowdownEvent {
        override val roomId: String = GLOBAL_ROOM_ID
    }

    /**
     * A private message. The server's replies to global commands, including errors, name [SYSTEM_SENDER] as
     * the sender or, on the current server, as the receiver; [fromServer] covers both.
     */
    public data class PrivateMessage(
        val from: String,
        val to: String,
        val message: String,
    ) : ShowdownEvent {
        override val roomId: String = GLOBAL_ROOM_ID

        /** Whether the server itself sent this, rather than another player. */
        val fromServer: Boolean
            get() = from == SYSTEM_SENDER || to == SYSTEM_SENDER

        public companion object {
            /** The name the server uses for itself. */
            public const val SYSTEM_SENDER: String = "~"
        }
    }

    /**
     * Matchmaking status. [searching] lists format IDs being searched;
     * [games] maps battle room IDs to their titles.
     */
    public data class UpdateSearch(
        val searching: List<String>,
        val games: Map<String, String>,
    ) : ShowdownEvent {
        override val roomId: String = GLOBAL_ROOM_ID
    }

    /** The server's format catalogue, sent on connect, in the server's order. */
    public data class Formats(
        val formats: List<FormatInfo>,
    ) : ShowdownEvent {
        override val roomId: String = GLOBAL_ROOM_ID
    }

    /** This connection joined [roomId]. A battle room means a battle has started. */
    public data class RoomInit(
        override val roomId: String,
        val type: RoomType,
    ) : ShowdownEvent

    /** Display title of [roomId], e.g. "Alice vs. Bob". */
    public data class Title(
        override val roomId: String,
        val title: String,
    ) : ShowdownEvent

    /** This connection left [roomId]. */
    public data class RoomDeinit(
        override val roomId: String,
    ) : ShowdownEvent

    /** Joining [roomId] failed, e.g. the room no longer exists; [message] is the server's text. */
    public data class RoomJoinFailed(
        override val roomId: String,
        val message: String,
    ) : ShowdownEvent

    /**
     * Sent after a rejoin's `|request|` when this player already answered it: [choice] is what was sent,
     * e.g. `move 1 +2, switch 3`. It can still be taken back with an undo.
     */
    public data class SentChoice(
        override val roomId: String,
        val choice: String,
    ) : ShowdownEvent

    /** The server wants a decision in [roomId]. [rawJson] holds fields [request] doesn't model. */
    public data class Request(
        override val roomId: String,
        val request: BattleRequest,
        val rawJson: String,
    ) : ShowdownEvent

    /** The battle in [roomId] ended and [winner] won. */
    public data class Win(
        override val roomId: String,
        val winner: String,
    ) : ShowdownEvent

    /** The battle in [roomId] ended in a tie. */
    public data class Tie(
        override val roomId: String,
    ) : ShowdownEvent

    /** The server rejected something in [roomId], e.g. an invalid choice; [kind] says what. */
    public data class BattleError(
        override val roomId: String,
        val message: String,
    ) : ShowdownEvent {
        /** What was rejected, from the start of [message]. */
        val kind: BattleErrorKind
            get() = BattleErrorKind.of(message)
    }

    /** A prominent warning about the battle in [roomId] (`|bigerror|`), e.g. that it's close to an automatic tie. */
    public data class BigError(
        override val roomId: String,
        val message: String,
    ) : ShowdownEvent

    /** The battle timer is running; [message] says how long is left. */
    public data class Inactive(
        override val roomId: String,
        val message: String,
    ) : ShowdownEvent

    /** The battle timer was turned off. */
    public data class InactiveOff(
        override val roomId: String,
        val message: String,
    ) : ShowdownEvent

    /** Team preview is starting over in [roomId]; forget any previewed Pokémon (`|clearpoke`). */
    public data class ClearPoke(
        override val roomId: String,
    ) : ShowdownEvent

    /**
     * One Pokémon shown at team preview (`|poke|`). [side] is `p1` or `p2`.
     * Some formes are hidden: Urshifu arrives as `Urshifu-*`.
     */
    public data class PreviewPokemon(
        override val roomId: String,
        val side: String,
        val details: PokemonDetails,
    ) : ShowdownEvent

    /**
     * Team preview has started (`|teampreview|`). [count] is how many Pokémon each player brings
     * (3 in Battle Stadium Singles); null when the player only picks a lead (OU).
     */
    public data class TeamPreview(
        override val roomId: String,
        val count: Int?,
    ) : ShowdownEvent

    /** Any message without a typed event. Kept so protocol changes stay visible. */
    public data class Unparsed(
        override val roomId: String,
        val type: String,
        val args: List<String>,
        val tags: Map<String, String>,
    ) : ShowdownEvent

    /** A new battle turn has started. */
    public data class Turn(
        override val roomId: String,
        val number: Int,
    ) : ShowdownEvent

    /** A Pokémon entered the field; [dragged] when the opponent's move forced it (`|drag|`); [teraType] if it had Terastallized. */
    public data class Switched(
        override val roomId: String,
        val pokemon: PokemonRef,
        val details: PokemonDetails,
        val condition: PokemonCondition,
        val dragged: Boolean,
        val teraType: String? = null,
    ) : ShowdownEvent

    /** [pokemon] used [move]; [target] is null for moves without one. */
    public data class MoveUsed(
        override val roomId: String,
        val pokemon: PokemonRef,
        val move: String,
        val target: PokemonRef?,
    ) : ShowdownEvent

    /** [pokemon] lost HP and now has [condition]; [source] is the `[from]` reason (e.g. `Stealth Rock`), if any. */
    public data class Damaged(
        override val roomId: String,
        val pokemon: PokemonRef,
        val condition: PokemonCondition,
        val source: String?,
    ) : ShowdownEvent

    /** [pokemon] recovered HP and now has [condition]; [source] is the `[from]` reason, if any. */
    public data class Healed(
        override val roomId: String,
        val pokemon: PokemonRef,
        val condition: PokemonCondition,
        val source: String?,
    ) : ShowdownEvent

    /** [pokemon] fainted. */
    public data class Fainted(
        override val roomId: String,
        val pokemon: PokemonRef,
    ) : ShowdownEvent

    /** [pokemon] got the non-volatile [status]. */
    public data class StatusInflicted(
        override val roomId: String,
        val pokemon: PokemonRef,
        val status: Status,
    ) : ShowdownEvent

    /** [pokemon] lost its [status] (null if the server didn't say which). */
    public data class StatusCured(
        override val roomId: String,
        val pokemon: PokemonRef,
        val status: Status?,
    ) : ShowdownEvent

    /** [pokemon]'s [stat] (`atk`, `spa`, ...) rose by [stages], or fell if negative. */
    public data class StatChanged(
        override val roomId: String,
        val pokemon: PokemonRef,
        val stat: String,
        val stages: Int,
    ) : ShowdownEvent

    /** The field's [weather] changed; null when it ended. [upkeep] marks the per-turn reminder of a running weather. */
    public data class WeatherChanged(
        override val roomId: String,
        val weather: String?,
        val upkeep: Boolean,
    ) : ShowdownEvent

    /** [pokemon] couldn't move because of [reason] (a status code or effect name), optionally when using [move]. */
    public data class CouldntMove(
        override val roomId: String,
        val pokemon: PokemonRef,
        val reason: String,
        val move: String?,
    ) : ShowdownEvent

    /** [pokemon] Terastallized into [type]. */
    public data class Terastallized(
        override val roomId: String,
        val pokemon: PokemonRef,
        val type: String,
    ) : ShowdownEvent

    /**
     * [pokemon] Mega Evolved with [stone] (`|-mega|`). The new species came just before, in a
     * [FormeChanged] (`|detailschange|`).
     */
    public data class MegaEvolved(
        override val roomId: String,
        val pokemon: PokemonRef,
        val stone: String,
    ) : ShowdownEvent

    /**
     * [pokemon] Ultra Burst with [item] (`|-burst|`). The new species came just before, in a
     * [FormeChanged] (`|detailschange|`).
     */
    public data class UltraBurst(
        override val roomId: String,
        val pokemon: PokemonRef,
        val item: String,
    ) : ShowdownEvent

    /**
     * [pokemon] (named by the position it left) moved to active [position] on its side, 0 being the
     * leftmost; the Pokémon there takes its old place (`|swap|`, e.g. Ally Switch).
     */
    public data class Swapped(
        override val roomId: String,
        val pokemon: PokemonRef,
        val position: Int,
    ) : ShowdownEvent

    /**
     * [pokemon] changed forme to [species]: [permanent] for `|detailschange|` (e.g. Mimikyu-Busted),
     * false for `|-formechange|` (e.g. Aegislash-Blade, reverted on switching out).
     */
    public data class FormeChanged(
        override val roomId: String,
        val pokemon: PokemonRef,
        val species: String,
        val permanent: Boolean,
    ) : ShowdownEvent

    /** [pokemon]'s Illusion ended (`|replace|`): it was really [details]; [pokemon] carries the real name. */
    public data class IllusionEnded(
        override val roomId: String,
        val pokemon: PokemonRef,
        val details: PokemonDetails,
    ) : ShowdownEvent

    /**
     * An [effect] (e.g. `ability: Commander`, `move: Protect`) activated on [pokemon] (`|-activate|`);
     * [of] is the other Pokémon involved, if any.
     */
    public data class Activated(
        override val roomId: String,
        val pokemon: PokemonRef,
        val effect: String,
        val of: PokemonRef?,
    ) : ShowdownEvent

    /** The battle in [roomId] uses the rules of generation [number]. */
    public data class Generation(
        override val roomId: String,
        val number: Int,
    ) : ShowdownEvent

    /** The battle in [roomId] uses [rule], e.g. `Species Clause: Limit one of each Pokémon`. */
    public data class RuleAnnounced(
        override val roomId: String,
        val rule: String,
    ) : ShowdownEvent

    /**
     * A lasting [effect] (e.g. `Substitute`, `typechange`) started on [pokemon] (`|-start|`). [detail] is its
     * third field, e.g. the new types `Water/Dark`, if any; [of] is the other Pokémon involved, if any.
     */
    public data class EffectStarted(
        override val roomId: String,
        val pokemon: PokemonRef,
        val effect: String,
        val detail: String?,
        val of: PokemonRef?,
    ) : ShowdownEvent

    /** [effect] ended on [pokemon] (`|-end|`). */
    public data class EffectEnded(
        override val roomId: String,
        val pokemon: PokemonRef,
        val effect: String,
    ) : ShowdownEvent

    /** [pokemon] transformed into the active Pokémon [into] (`|-transform|`). */
    public data class Transformed(
        override val roomId: String,
        val pokemon: PokemonRef,
        val into: PokemonRef,
    ) : ShowdownEvent
}
