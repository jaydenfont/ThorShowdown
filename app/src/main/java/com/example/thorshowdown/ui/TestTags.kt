package com.example.thorshowdown.ui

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
    const val MENU_FORMAT = "menu.format"
    const val FORMAT_PICKER = "formatPicker"

    /** One format in the picker; append the format ID, plus [FORMAT_RECENT_SUFFIX] in the Recent list. */
    const val FORMAT_OPTION_PREFIX = "formatPicker.option."
    const val FORMAT_RECENT_SUFFIX = ".recent"
    const val BATTLE_WAITING = "battle.waiting"
    const val BATTLE_UNDO = "battle.undo"
    const val BATTLE_PARTY = "battle.party"
    const val BATTLE_BACK = "battle.back"
    const val BATTLE_LOG = "battle.log"
    const val BATTLE_MENU = "battle.menu"
    const val MENU_ACTIVE_ROOMS = "menu.activeRooms"
    const val MENU_LOGOUT = "menu.logout"
    const val MENU_LOGOUT_CONFIRM = "menu.logoutConfirm"
    const val ACTIVE_ROOMS_ROW = "activeRooms.row"
    const val ACTIVE_ROOMS_EMPTY = "activeRooms.empty"
    const val ACTIVE_ROOMS_LEAVE = "activeRooms.leave"
    const val ACTIVE_ROOMS_LEAVE_CONFIRM = "activeRooms.leaveConfirm"
    const val BATTLE_LOG_PANEL = "battle.logPanel"
    const val BATTLE_FORFEIT = "battle.forfeit"
    const val BATTLE_FORFEIT_CONFIRM = "battle.forfeitConfirm"
    const val BATTLE_MUST_SWITCH = "battle.mustSwitch"
    const val BATTLE_RESULT = "battle.result"
    const val BATTLE_LEAVE = "battle.leave"

    private const val MOVE_PREFIX = "battle.move."
    private const val PARTY_MEMBER_PREFIX = "party.member."
    private const val SWITCH_IN_PREFIX = "party.switchIn."

    /** The move tile for request slot [slot] (1-based). */
    fun move(slot: Int): String = "$MOVE_PREFIX$slot"

    /** The party card for party slot [slot] (1-based, request order). */
    fun partyMember(slot: Int): String = "$PARTY_MEMBER_PREFIX$slot"

    /** The Switch in button on party slot [slot]'s expanded card. */
    fun switchIn(slot: Int): String = "$SWITCH_IN_PREFIX$slot"
}
