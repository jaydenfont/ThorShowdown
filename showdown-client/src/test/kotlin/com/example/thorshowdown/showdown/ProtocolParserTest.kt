package com.example.thorshowdown.showdown

import org.junit.Assert.assertEquals
import org.junit.Test

class ProtocolParserTest {
    @Test
    fun ProtocolParser_ChallstrContainingPipes_KeepsWholeChallstr() {
        val raw = "|challstr|4|abc|def"

        val events = ProtocolParser.parse(raw)

        assertEquals(listOf(ShowdownEvent.ChallStr("4|abc|def")), events)
    }

    @Test
    fun ProtocolParser_LinesAfterRoomMarker_BelongToThatRoom() {
        val raw = ">battle-gen9randombattle-123\n|turn|8"

        val events = ProtocolParser.parse(raw)

        assertEquals(listOf(ShowdownEvent.Turn(BATTLE_ROOM, 8)), events)
    }

    @Test
    fun ProtocolParser_UnknownTypeWithTags_ReturnsUnparsedWithArgsAndTags() {
        val raw = ">$BATTLE_ROOM\n|-fail|p2a: Gengar|50/100|[from] item: Life Orb|[still]"

        val events = ProtocolParser.parse(raw)

        val expected =
            ShowdownEvent.Unparsed(
                roomId = BATTLE_ROOM,
                type = "-fail",
                args = listOf("p2a: Gengar", "50/100"),
                tags = mapOf("from" to "item: Life Orb", "still" to ""),
            )
        assertEquals(listOf(expected), events)
    }

    @Test
    fun ProtocolParser_BracketedTextThatIsNotATag_StaysAnArg() {
        val raw = ">$BATTLE_ROOM\n|tier|[Gen 9] Random Battle"

        val events = ProtocolParser.parse(raw)

        val expected = ShowdownEvent.Unparsed(BATTLE_ROOM, "tier", listOf("[Gen 9] Random Battle"), emptyMap())
        assertEquals(listOf(expected), events)
    }

    @Test
    fun ProtocolParser_CrlfAndEmptyLines_AreIgnored() {
        val raw = ">$BATTLE_ROOM\r\n\r\n|turn|3\r\n\n"

        val events = ProtocolParser.parse(raw)

        assertEquals(listOf(ShowdownEvent.Turn(BATTLE_ROOM, 3)), events)
    }

    @Test
    fun ProtocolParser_MalformedTypedLine_FallsBackToUnparsed() {
        val raw = ">$BATTLE_ROOM\n|turn|abc"

        val events = ProtocolParser.parse(raw)

        assertEquals(listOf(ShowdownEvent.Unparsed(BATTLE_ROOM, "turn", listOf("abc"), emptyMap())), events)
    }

    @Test
    fun ProtocolParser_UpdateUserWithRankAndSettings_ReturnsNamedUser() {
        val raw = "|updateuser| Alice|1|170|{\"blockChallenges\":false,\"note\":\"a|b\"}"

        val events = ProtocolParser.parse(raw)

        assertEquals(listOf(ShowdownEvent.UpdateUser(name = "Alice", named = true, avatar = "170")), events)
    }

    @Test
    fun ProtocolParser_NameTaken_ReturnsNameAndMessage() {
        val raw = "|nametaken|Alice|Someone is already using the name \"Alice\"."

        val events = ProtocolParser.parse(raw)

        assertEquals(listOf(ShowdownEvent.NameTaken("Alice", "Someone is already using the name \"Alice\".")), events)
    }

    @Test
    fun ProtocolParser_PopupContainingPipes_KeepsWholeMessage() {
        val raw = "|popup|Line one||Line two"

        val events = ProtocolParser.parse(raw)

        assertEquals(listOf(ShowdownEvent.Popup("Line one||Line two")), events)
    }

    @Test
    fun ProtocolParser_PrivateMessageWithPipes_KeepsWholeMessage() {
        val raw = "|pm| Alice|+Bob|hi|there"

        val events = ProtocolParser.parse(raw)

        assertEquals(listOf(ShowdownEvent.PrivateMessage(from = "Alice", to = "Bob", message = "hi|there")), events)
    }

    @Test
    fun ProtocolParser_PrivateMessageFromSystem_KeepsSystemSender() {
        val raw = "|pm|~| Alice|/error Unknown command"

        val events = ProtocolParser.parse(raw)

        assertEquals(listOf(ShowdownEvent.PrivateMessage(from = "~", to = "Alice", message = "/error Unknown command")), events)
    }

    @Test
    fun ProtocolParser_RoomLifecycle_ReturnsInitTitleAndDeinit() {
        val raw = ">$BATTLE_ROOM\n|init|battle\n|title|Alice vs. B|ob\n|deinit"

        val events = ProtocolParser.parse(raw)

        val expected =
            listOf(
                ShowdownEvent.RoomInit(BATTLE_ROOM, RoomType.BATTLE),
                ShowdownEvent.Title(BATTLE_ROOM, "Alice vs. B|ob"),
                ShowdownEvent.RoomDeinit(BATTLE_ROOM),
            )
        assertEquals(expected, events)
    }

    @Test
    fun ProtocolParser_BattleEnd_ReturnsWinAndTie() {
        val raw = ">$BATTLE_ROOM\n|win|Alice\n|tie"

        val events = ProtocolParser.parse(raw)

        assertEquals(listOf(ShowdownEvent.Win(BATTLE_ROOM, "Alice"), ShowdownEvent.Tie(BATTLE_ROOM)), events)
    }

    @Test
    fun ProtocolParser_ErrorAndTimer_ReturnsBattleErrorAndInactiveEvents() {
        val raw =
            ">$BATTLE_ROOM\n" +
                "|error|[Invalid choice] Can't move: Gengar's Shadow Ball is disabled\n" +
                "|inactive|Battle timer is ON: inactive players will automatically lose when time's up.\n" +
                "|inactiveoff|Battle timer is now OFF."

        val events = ProtocolParser.parse(raw)

        val expected =
            listOf(
                ShowdownEvent.BattleError(BATTLE_ROOM, "[Invalid choice] Can't move: Gengar's Shadow Ball is disabled"),
                ShowdownEvent.Inactive(BATTLE_ROOM, "Battle timer is ON: inactive players will automatically lose when time's up."),
                ShowdownEvent.InactiveOff(BATTLE_ROOM, "Battle timer is now OFF."),
            )
        assertEquals(expected, events)
    }

    @Test
    fun ProtocolParser_SentChoice_ReturnsTheChoiceAlreadySent() {
        val raw = ">$BATTLE_ROOM\n|request|{\"wait\":false}\n|sentchoice|move 1 +2, switch 3"

        val events = ProtocolParser.parse(raw)

        assertEquals(ShowdownEvent.SentChoice(BATTLE_ROOM, "move 1 +2, switch 3"), events.last())
    }

    @Test
    fun ProtocolParser_NoInitForAMissingRoom_ReturnsRoomJoinFailed() {
        val raw = ">$BATTLE_ROOM\n|noinit|nonexistent|The room \"$BATTLE_ROOM\" does not exist."

        val events = ProtocolParser.parse(raw)

        val expected = ShowdownEvent.RoomJoinFailed(BATTLE_ROOM, "The room \"$BATTLE_ROOM\" does not exist.")
        assertEquals(listOf(expected), events)
    }

    @Test
    fun ProtocolParser_NoInitRefusingTheJoin_ReturnsRoomJoinFailed() {
        val raw = ">$BATTLE_ROOM\n|noinit|joinfailed|You are banned from the room \"$BATTLE_ROOM\"."

        val events = ProtocolParser.parse(raw)

        val expected = ShowdownEvent.RoomJoinFailed(BATTLE_ROOM, "You are banned from the room \"$BATTLE_ROOM\".")
        assertEquals(listOf(expected), events)
    }

    @Test
    fun ProtocolParser_UpdateSearchWithGames_ReturnsSearchingAndGames() {
        val raw = "|updatesearch|{\"searching\":[\"gen9randombattle\"],\"games\":{\"$BATTLE_ROOM\":\"[Gen 9] Random Battle\"}}"

        val events = ProtocolParser.parse(raw)

        val expected =
            ShowdownEvent.UpdateSearch(
                searching = listOf("gen9randombattle"),
                games = mapOf(BATTLE_ROOM to "[Gen 9] Random Battle"),
            )
        assertEquals(listOf(expected), events)
    }

    @Test
    fun ProtocolParser_UpdateSearchWithNullGames_ReturnsEmptyGames() {
        val raw = "|updatesearch|{\"searching\":[],\"games\":null}"

        val events = ProtocolParser.parse(raw)

        assertEquals(listOf(ShowdownEvent.UpdateSearch(searching = emptyList(), games = emptyMap())), events)
    }

    @Test
    fun ProtocolParser_FormatsFromLiveServer_ReturnsEachFormatWithItsSectionAndFlags() {
        val raw =
            "|formats|,1|Featured Tiers|[Gen 9] Random Battle,4f|[Gen 9 Champions] VGC 2026 Reg M-D,5e" +
                "|,1|S/V Singles|[Gen 9] Unrated Random Battle,b|[Gen 9] CAP,c"

        val events = ProtocolParser.parse(raw)

        val expected =
            ShowdownEvent.Formats(
                listOf(
                    FormatInfo("gen9randombattle", "[Gen 9] Random Battle", FEATURED, presetTeam = true, searchable = true),
                    FormatInfo(
                        "gen9championsvgc2026regmd",
                        "[Gen 9 Champions] VGC 2026 Reg M-D",
                        FEATURED,
                        presetTeam = false,
                        searchable = true,
                    ),
                    FormatInfo(
                        "gen9unratedrandombattle",
                        "[Gen 9] Unrated Random Battle",
                        SV_SINGLES,
                        presetTeam = true,
                        searchable = true,
                    ),
                    FormatInfo("gen9cap", "[Gen 9] CAP", SV_SINGLES, presetTeam = false, searchable = false),
                ),
            )
        assertEquals(listOf(expected), events)
    }

    @Test
    fun ProtocolParser_FormatsWithLocalLadderMarker_SkipsTheMarker() {
        val raw = "|formats|,1|$FEATURED|,LL|[Gen 9] Random Battle,4f"

        val events = ProtocolParser.parse(raw)

        val expected = FormatInfo("gen9randombattle", "[Gen 9] Random Battle", FEATURED, presetTeam = true, searchable = true)
        assertEquals(listOf(ShowdownEvent.Formats(listOf(expected))), events)
    }

    @Test
    fun ProtocolParser_FormatWithoutHexFlags_SkipsOnlyThatFormat() {
        val raw = "|formats|,1|$FEATURED|[Gen 9] Odd Format|[Gen 9] OU,e"

        val events = ProtocolParser.parse(raw)

        val expected = FormatInfo("gen9ou", "[Gen 9] OU", FEATURED, presetTeam = false, searchable = true)
        assertEquals(listOf(ShowdownEvent.Formats(listOf(expected))), events)
    }

    @Test
    fun ProtocolParser_ClearPoke_ReturnsClearPoke() {
        val raw = ">$BATTLE_ROOM\n|clearpoke"

        val events = ProtocolParser.parse(raw)

        assertEquals(listOf(ShowdownEvent.ClearPoke(BATTLE_ROOM)), events)
    }

    @Test
    fun ProtocolParser_PokeWithItemFlag_ReturnsPreviewPokemonForThatSide() {
        val raw = ">$BATTLE_ROOM\n|poke|p2|Garchomp, L50, F|item"

        val events = ProtocolParser.parse(raw)

        val expected = ShowdownEvent.PreviewPokemon(BATTLE_ROOM, "p2", PokemonDetails("Garchomp", 50, Gender.Female))
        assertEquals(listOf(expected), events)
    }

    @Test
    fun ProtocolParser_PokeWithHiddenForme_KeepsTheWildcardSpecies() {
        val raw = ">$BATTLE_ROOM\n|poke|p1|Urshifu-*, L50, M|"

        val events = ProtocolParser.parse(raw)

        val expected = ShowdownEvent.PreviewPokemon(BATTLE_ROOM, "p1", PokemonDetails("Urshifu-*", 50, Gender.Male))
        assertEquals(listOf(expected), events)
    }

    @Test
    fun ProtocolParser_PokeWithoutDetails_IsKeptUnparsed() {
        val raw = ">$BATTLE_ROOM\n|poke|p1"

        val events = ProtocolParser.parse(raw)

        assertEquals(listOf(ShowdownEvent.Unparsed(BATTLE_ROOM, "poke", listOf("p1"), emptyMap())), events)
    }

    @Test
    fun ProtocolParser_TeamPreviewWithCount_ReturnsTeamPreviewWithThatCount() {
        val raw = ">$BATTLE_ROOM\n|teampreview|3"

        val events = ProtocolParser.parse(raw)

        assertEquals(listOf(ShowdownEvent.TeamPreview(BATTLE_ROOM, 3)), events)
    }

    @Test
    fun ProtocolParser_TeamPreviewWithoutCount_ReturnsTeamPreviewWithNoCount() {
        val raw = ">$BATTLE_ROOM\n|teampreview"

        val events = ProtocolParser.parse(raw)

        assertEquals(listOf(ShowdownEvent.TeamPreview(BATTLE_ROOM, null)), events)
    }

    @Test
    fun ProtocolParser_GenLine_ReturnsGeneration() {
        val events = ProtocolParser.parse(">$BATTLE_ROOM\n|gen|9")

        assertEquals(listOf(ShowdownEvent.Generation(BATTLE_ROOM, 9)), events)
    }

    @Test
    fun ProtocolParser_GenLineWithoutANumber_StaysUnparsed() {
        val events = ProtocolParser.parse(">$BATTLE_ROOM\n|gen|nine")

        assertEquals(listOf(ShowdownEvent.Unparsed(BATTLE_ROOM, "gen", listOf("nine"), emptyMap())), events)
    }

    @Test
    fun ProtocolParser_RuleContainingTheSeparator_KeepsTheWholeRule() {
        val events = ProtocolParser.parse(">$BATTLE_ROOM\n|rule|Inverse Mod: Weaknesses become resistances|and back")

        assertEquals(
            listOf(ShowdownEvent.RuleAnnounced(BATTLE_ROOM, "Inverse Mod: Weaknesses become resistances|and back")),
            events,
        )
    }

    @Test
    fun ProtocolParser_BlankRule_StaysUnparsed() {
        val events = ProtocolParser.parse(">$BATTLE_ROOM\n|rule|")

        assertEquals(listOf(ShowdownEvent.Unparsed(BATTLE_ROOM, "rule", listOf(""), emptyMap())), events)
    }

    @Test
    fun ProtocolParser_MessageNamingTheServerOnEitherSide_IsFromTheServer() {
        val raw = "|pm|~| Alice|/error A\n|pm| Alice|~|/error B\n|pm| Bob| Alice|/error C"

        val events = ProtocolParser.parse(raw)

        assertEquals(listOf(true, true, false), events.map { (it as ShowdownEvent.PrivateMessage).fromServer })
    }

    @Test
    fun ProtocolParser_BattleErrors_HaveTheirKind() {
        val kinds =
            mapOf(
                "[Invalid choice] Can't undo: A trapping/disabling effect would cause undo to leak information" to
                    BattleErrorKind.UndoRefused,
                "[Invalid choice] Sorry, too late to cancel; the next turn has already started" to BattleErrorKind.UndoRefused,
                "[Invalid choice] Sorry, too late to make a different move; the next turn has already started" to
                    BattleErrorKind.InvalidChoice,
                "[Invalid choice] Can't move: Gengar's Shadow Ball is disabled" to BattleErrorKind.InvalidChoice,
                "[Unavailable choice] Can't switch: The active Pokémon is trapped" to BattleErrorKind.UnavailableChoice,
                "You can't chat here [Invalid choice]" to BattleErrorKind.Other,
                "" to BattleErrorKind.Other,
            )

        val events = ProtocolParser.parse(">$BATTLE_ROOM\n" + kinds.keys.joinToString("\n") { "|error|$it" })

        assertEquals(kinds.values.toList(), events.map { (it as ShowdownEvent.BattleError).kind })
    }

    @Test
    fun ProtocolParser_BigErrorWithPipes_KeepsTheWholeMessage() {
        val raw = ">$BATTLE_ROOM\n|bigerror|You will auto-tie|if you don't end the game in 10 turns."

        val events = ProtocolParser.parse(raw)

        assertEquals(listOf(ShowdownEvent.BigError(BATTLE_ROOM, "You will auto-tie|if you don't end the game in 10 turns.")), events)
    }

    @Test
    fun ProtocolParser_Request_KnowsWhetherItCorrectsTheCurrentOne() {
        val raw = ">$BATTLE_ROOM\n|request|{\"rqid\":3,\"update\":true}\n|request|{\"rqid\":5}"

        val events = ProtocolParser.parse(raw)

        assertEquals(listOf(true, false), events.map { (it as ShowdownEvent.Request).request.update })
    }

    private companion object {
        const val BATTLE_ROOM = "battle-gen9randombattle-123"
        const val FEATURED = "Featured Tiers"
        const val SV_SINGLES = "S/V Singles"
    }
}
