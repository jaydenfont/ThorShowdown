package com.example.thorshowdown.qa

import androidx.test.platform.app.InstrumentationRegistry
import com.example.thorshowdown.showdown.fakes.FakeShowdownServer

/** Room init, shared by the fixtures that start a battle. */
private const val INIT_FILE = "battle-init.txt"

/** The turn-1 request and events, shared by the fixtures that reach turn 1. */
private const val TURN_ONE_FILE = "battle-turn-one.txt"

/**
 * Recorded server messages in `e2e/assets/qa/`, cut from a real battle with the players
 * renamed. Each file holds one or more WebSocket messages separated by `---` lines; a fixture pushes
 * its files in order.
 */
enum class Fixture(
    private vararg val files: String,
) {
    /**
     * The format catalogue the server sends on connect: the Featured Tiers, S/V Singles and
     * S/V Doubles sections of the live server's list (December 2026).
     */
    Formats("formats.txt"),

    /** Room init, the turn-1 request (Gengar active, rqid 2) and the turn-1 events. */
    BattleStart(INIT_FILE, TURN_ONE_FILE),

    /**
     * Room init, then lead-only team preview: `|clearpoke`, both sides' six `|poke|` lines, a bare
     * `|teampreview` and the preview request (rqid 1) for the same six as [BattleStart]. The preview
     * lines follow the real capture in `app/src/test/resources/battles/gen9-singles.txt`.
     */
    TeamPreview(INIT_FILE, "battle-team-preview.txt"),

    /** After the team is chosen: the turn-1 request (Gengar leads, rqid 2) and the turn-1 events. */
    TurnOne(TURN_ONE_FILE),

    /**
     * The server refuses Focus Blast on turn 1 (#11): the `|error|[Unavailable choice]` line, then the turn-1
     * request again with `"update":true`, rqid 3 and Focus Blast disabled.
     */
    MoveRefused("battle-move-refused.txt"),

    /** After switching to Lucario: it faints and a forced-switch request follows (rqid 3). */
    LucarioFaints("battle-lucario-faints.txt"),

    /** Landorus-Therian sent in; the turn-2 request (rqid 4). */
    TurnTwo("battle-turn-two.txt"),

    /**
     * The server's answer to rejoining the room after a reconnect (#12), built from the files above: the
     * room init and every battle line up to turn 2 in one message (the replay), then the turn-2 request
     * (rqid 4) with `|sentchoice|move 1`, since Earthquake was chosen before the drop.
     */
    Rejoin("battle-rejoin.txt"),

    /**
     * The server's answer to `/join` for a room that's gone: the battle timed out and ended while we were
     * disconnected (the text follows the server's `users.ts`).
     */
    Expired("battle-expired.txt"),

    /** The server's answer to a forfeit: qa-opponent wins. */
    Forfeited("battle-forfeited.txt"),

    /** The room closing after Leave. */
    Deinit("battle-deinit.txt"),

    /**
     * A VGC doubles battle, hand-written (#28): room init (`|gametype|doubles`), then team preview with
     * both sides' six and `|teampreview|4`, and the preview request (rqid 1, `maxChosenTeamSize` 4).
     * Room [DOUBLES_ROOM_ID].
     */
    DoublesTeamPreview("doubles-init.txt", "doubles-team-preview.txt"),

    /**
     * After bringing Gholdengo, Amoonguss, Rillaboom and Incineroar: the turn-1 request (rqid 2; both
     * slots, moves with their targets, Tera for both) and the four switch-ins (Garchomp in p2a,
     * Farigiraf in p2b).
     */
    DoublesTurnOne("doubles-turn-one.txt"),

    /**
     * A later turn (the turns between are skipped, so our Incineroar has already fainted): Gholdengo
     * and Amoonguss faint and both slots must switch (rqid 3) with only Rillaboom left.
     */
    DoublesBothFaint("doubles-both-faint.txt"),

    /**
     * After Rillaboom replaces Gholdengo (#37): the request for Rillaboom alone (rqid 4; Amoonguss's slot
     * fainted), Rillaboom's switch-in, then a turn where Farigiraf uses Ally Switch (`|swap|`), so
     * Garchomp ends up in p2b and Farigiraf in p2a. The turn-2 choice is skipped.
     */
    DoublesAllySwitch("doubles-ally-switch.txt"),

    /**
     * The next turn (#37): Tatsugiri and Dondozo switch in for the opponent and Commander activates
     * (`|-activate|…|ability: Commander|[of] p2b: Dondozo`); the request for Rillaboom (rqid 5).
     */
    DoublesCommander("doubles-commander.txt"),

    /**
     * A Gen 9 National Dex Doubles battle (#29), straight to turn 1 (team preview is skipped): room
     * init, the turn-1 request (rqid 2) where Charizard (Charizardite Y) and Metagross (Metagrossite)
     * may each Mega Evolve or Terastallize, and the four switch-ins. Room [MEGA_ROOM_ID].
     */
    MegaStart("mega-init.txt", "mega-turn-one.txt"),

    /**
     * Turn 1 played: Charizard Mega Evolves (`|detailschange|` then `|-mega|`), Metagross
     * Terastallizes and Protects; the turn-2 request (rqid 3) offers no gimmick.
     */
    MegaEvolved("mega-evolved.txt"),
    ;

    /** Pushes every message in this fixture to the app, in order. */
    fun pushTo(server: FakeShowdownServer) {
        files.flatMap(::messagesIn).forEach(server::push)
    }

    /** This fixture's one message; throws if it holds several. */
    fun message(): String = files.flatMap(::messagesIn).single()

    private fun messagesIn(file: String): List<String> {
        val assets = InstrumentationRegistry.getInstrumentation().context.assets
        val text = assets.open("$ASSET_DIR/$file").bufferedReader().use { it.readText() }
        return text.replace(WINDOWS_NEWLINE, NEWLINE).split(MESSAGE_SEPARATOR).map { it.trim(NEWLINE_CHAR) }
    }

    companion object {
        /** The fixtures' room ID. */
        const val ROOM_ID = "battle-gen9randombattle-qa1"

        /** The doubles fixtures' room ID. */
        const val DOUBLES_ROOM_ID = "battle-gen9vgc2026regi-qa2"

        /** The Mega Evolution fixtures' room ID. */
        const val MEGA_ROOM_ID = "battle-gen9nationaldexdoubles-qa3"
        private const val ASSET_DIR = "qa"
        private const val MESSAGE_SEPARATOR = "\n---\n"
        private const val WINDOWS_NEWLINE = "\r\n"
        private const val NEWLINE = "\n"
        private const val NEWLINE_CHAR = '\n'
    }
}
