package com.example.thorshowdown.ui

import com.example.thorshowdown.showdown.Gimmick
import com.example.thorshowdown.showdown.TargetLoc

/**
 * Semantics tags that workflow tests find elements by. Kept in one place so a redesign
 * only has to keep these on the right elements (and the tests' robots in step).
 */
object TestTags {
    const val LOGIN_USERNAME = "login.username"
    const val LOGIN_PASSWORD = "login.password"
    const val LOGIN_SUBMIT = "login.submit"
    const val MENU_USERNAME = "menu.username"
    const val MENU_FIND_BATTLE = "menu.findBattle"
    const val MENU_SEARCHING = "menu.searching"
    const val MENU_CANCEL_SEARCH = "menu.cancelSearch"
    const val MENU_SEARCH_ERROR = "menu.searchError"
    const val MENU_FORMAT = "menu.format"
    const val FORMAT_PICKER = "formatPicker"

    /** One format in the picker; append the format ID, plus [FORMAT_RECENT_SUFFIX] in the Recent list. */
    const val FORMAT_OPTION_PREFIX = "formatPicker.option."
    const val FORMAT_RECENT_SUFFIX = ".recent"
    const val MENU_TEAM = "menu.team"
    const val MENU_TEAMS = "menu.teams"
    const val TEAM_PICKER = "teamPicker"
    const val TEAM_PICKER_MANAGE = "teamPicker.manage"

    /** One team in the menu's team picker or the Teams list; append the team ID. */
    const val TEAM_OPTION_PREFIX = "teamPicker.option."
    const val TEAMS_ROW_PREFIX = "teams.row."
    const val TEAMS_EMPTY = "teams.empty"
    const val TEAMS_IMPORT = "teams.import"
    const val TEAMS_BACK = "teams.back"
    const val TEAM_IMPORT_INPUT = "teamImport.input"
    const val TEAM_IMPORT_FORMAT = "teamImport.format"
    const val TEAM_IMPORT_SUBMIT = "teamImport.submit"
    const val TEAM_IMPORT_ERROR = "teamImport.error"
    const val TEAM_VIEW_TEXT = "teamView.text"
    const val TEAM_VIEW_CLOSE = "teamView.close"
    const val TEAM_VIEW_DELETE = "teamView.delete"
    const val TEAM_DELETE_CONFIRM = "teamView.deleteConfirm"
    const val BATTLE_ERROR = "battle.error"

    /** The part of the battle menu that scrolls when it doesn't fit, between the header and the footer. */
    const val BATTLE_SCROLL_AREA = "battle.scrollArea"
    const val BATTLE_WAITING = "battle.waiting"
    const val BATTLE_UNDO = "battle.undo"
    const val BATTLE_PARTY = "battle.party"
    const val BATTLE_BACK = "battle.back"
    const val BATTLE_LOG = "battle.log"
    const val BATTLE_MENU = "battle.menu"
    const val MENU_ACTIVE_ROOMS = "menu.activeRooms"
    const val MENU_LOGOUT = "menu.logout"
    const val MENU_LOGOUT_CONFIRM = "menu.logoutConfirm"
    const val RECONNECT_BANNER = "reconnect.banner"
    const val RECONNECT_LOG_OUT = "reconnect.logOut"
    const val RECONNECT_SCRIM = "reconnect.scrim"
    const val SHARE_LOG = "shareLog"
    const val SHARE_LOG_CONFIRM = "shareLog.confirm"
    const val SHARE_LOG_DISMISS = "shareLog.dismiss"
    const val NOTICE_BANNER = "notice.banner"
    const val NOTICE_TEXT = "notice.text"
    const val NOTICE_DISMISS = "notice.dismiss"
    const val TOP_RECONNECTING = "top.reconnecting"
    const val ACTIVE_ROOMS_ROW = "activeRooms.row"
    const val ACTIVE_ROOMS_EMPTY = "activeRooms.empty"
    const val ACTIVE_ROOMS_LEAVE = "activeRooms.leave"
    const val ACTIVE_ROOMS_LEAVE_CONFIRM = "activeRooms.leaveConfirm"
    const val BATTLE_LOG_PANEL = "battle.logPanel"
    const val BATTLE_FORFEIT = "battle.forfeit"
    const val BATTLE_FORFEIT_CONFIRM = "battle.forfeitConfirm"
    const val BATTLE_FORFEIT_DISMISS = "battle.forfeitDismiss"
    const val BATTLE_MUST_SWITCH = "battle.mustSwitch"
    const val BATTLE_SLOT_PROMPT = "battle.slotPrompt"
    const val BATTLE_SLOT_BACK = "battle.slotBack"
    const val BATTLE_PASS = "battle.pass"

    /** The note that our Tatsugiri is commanding the Pokémon whose move is being chosen. */
    const val BATTLE_COMMANDING = "battle.commanding"
    const val BATTLE_PARTY_REPLACING = "battle.partyReplacing"
    const val BATTLE_TARGET_PICKER = "battle.targetPicker"
    const val BATTLE_TARGET_CANCEL = "battle.targetCancel"
    const val BATTLE_RESULT = "battle.result"
    const val BATTLE_LEAVE = "battle.leave"
    const val PREVIEW_CONFIRM = "preview.confirm"
    const val PREVIEW_OPPONENT = "preview.opponent"

    private const val MOVE_PREFIX = "battle.move."
    private const val TARGET_PREFIX = "battle.target."
    private const val GIMMICK_PREFIX = "battle.gimmick."
    private const val PARTY_MEMBER_PREFIX = "party.member."
    private const val SWITCH_IN_PREFIX = "party.switchIn."
    private const val PREVIEW_MEMBER_PREFIX = "preview.member."

    /** The move tile for request slot [slot] (1-based). */
    fun move(slot: Int): String = "$MOVE_PREFIX$slot"

    /** The target picker's button for [target], e.g. `battle.target.+1`. */
    fun target(target: TargetLoc): String = "$TARGET_PREFIX${target.toProtocol()}"

    /** The chip for [gimmick] above the moves, e.g. `battle.gimmick.MegaEvolve`. */
    fun gimmick(gimmick: Gimmick): String = "$GIMMICK_PREFIX${gimmick.name}"

    /** The party card for party slot [slot] (1-based, request order). */
    fun partyMember(slot: Int): String = "$PARTY_MEMBER_PREFIX$slot"

    /** The Switch in button on party slot [slot]'s expanded card. */
    fun switchIn(slot: Int): String = "$SWITCH_IN_PREFIX$slot"

    /** Our Pokémon's card at team preview, for party slot [slot] (1-based, request order); selected once picked. */
    fun previewMember(slot: Int): String = "$PREVIEW_MEMBER_PREFIX$slot"
}
