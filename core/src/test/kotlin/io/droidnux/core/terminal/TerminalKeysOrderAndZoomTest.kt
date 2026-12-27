package io.droidnux.core.terminal

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Owner request (E15): the default key order is ESC -> CTRL -> ALT -> TAB -> arrows/Home/End/PgUp/PgDn/
 * Ins/Del -> the rest, the user can reorder the bar, and a stored copy of the old default is migrated
 * instead of pinning the old order forever.
 */
class TerminalKeysOrderAndZoomTest {

    @Test
    fun defaultRowFollowsOwnerOrder() {
        val defaults = TerminalExtraKeys.DEFAULT_KEY_IDS
        assertTrue(TerminalExtraKeys.startsWithOwnerOrder(defaults))
        assertTrue(TerminalExtraKeys.navBlockAfterModifiers(defaults))
        assertEquals(
            listOf("UP", "DOWN", "LEFT", "RIGHT", "HOME", "END", "PGUP", "PGDN", "INS", "DEL"),
            TerminalExtraKeys.NAV_KEY_IDS,
        )
        // Everything after the nav block is still a real, distinct key.
        assertEquals(defaults.size, defaults.distinct().size)
        assertTrue(defaults.all { TerminalExtraKeys.byId.containsKey(it) })
    }

    @Test
    fun e28TwoRowLayoutPlacesArrowCluster() {
        val defaults = TerminalExtraKeys.DEFAULT_KEY_IDS
        // 37 catalog keys + 3 utility chips (Copy/Paste/Clear, appended by the bar) = 40 chips,
        // chunked 20 per row in the default 2-row bar.
        assertEquals(37, defaults.size)
        // Row 1 starts Esc Ctrl Alt Tab, then cursor-up, Home, End, ^C on the first screen.
        assertEquals(listOf("ESC", "CTRL", "ALT", "TAB", "UP", "HOME", "END", "CTRL_C"), defaults.take(8))
        // Row 2 starts PgUp PgDn Ins, then Left Down Right at positions 4-5-6 of the row.
        assertEquals(listOf("PGUP", "PGDN", "INS"), defaults.subList(20, 23))
        assertEquals(listOf("LEFT", "DOWN", "RIGHT"), defaults.subList(23, 26))
        // Down sits exactly one row (20 chips) below Up: the inverted-T arrow cluster.
        assertEquals(20, defaults.indexOf("DOWN") - defaults.indexOf("UP"))
        assertTrue(TerminalExtraKeys.navBlockAfterModifiers(defaults))
    }

    @Test
    fun e27DefaultRowMigratesToE28Layout() {
        val e27 = "ESC,CTRL,ALT,TAB,UP,DOWN,LEFT,RIGHT,HOME,END,PGUP,PGDN,INS,DEL,CTRL_C,CTRL_D,CTRL_L," +
            "PIPE,AMP,SEMI,SLASH,DASH,TILDE,BACKTICK,QUOTE,APOS,LPAREN,RPAREN,LBRACE,RBRACE," +
            "LT,GT,EQ,DOLLAR,STAR,QUEST,HASH"
        assertEquals(TerminalExtraKeys.DEFAULT_KEY_IDS, TerminalExtraKeys.decodeIds(e27))
    }

    @Test
    fun moveIdReordersAndClamps() {
        val row = listOf("ESC", "CTRL", "ALT", "TAB")
        assertEquals(listOf("TAB", "ESC", "CTRL", "ALT"), TerminalExtraKeys.moveId(row, "TAB", 0))
        assertEquals(listOf("CTRL", "ALT", "TAB", "ESC"), TerminalExtraKeys.moveId(row, "ESC", 99))
        assertEquals(row, TerminalExtraKeys.moveId(row, "ESC", -5))
        assertEquals(row, TerminalExtraKeys.moveId(row, "MISSING", 0))
        // Unknown ids and duplicates never enter a persisted row.
        assertEquals(
            listOf("ESC", "TAB"),
            TerminalExtraKeys.moveId(listOf("ESC", "BOGUS", "TAB", "ESC"), "TAB", 1),
        )
    }

    @Test
    fun legacyDefaultRowMigratesToOwnerOrder() {
        val legacy = "ESC,CTRL,ALT,TAB,LEFT,DOWN,UP,RIGHT,CTRL_C,CTRL_D,CTRL_L,PIPE,AMP,SEMI,SLASH," +
            "DASH,TILDE,BACKTICK,QUOTE,APOS,LPAREN,RPAREN,LBRACE,RBRACE,LT,GT,EQ,DOLLAR,STAR,QUEST,HASH"
        assertEquals(TerminalExtraKeys.DEFAULT_KEY_IDS, TerminalExtraKeys.decodeIds(legacy))
        // A genuine custom order is preserved exactly.
        val custom = "TAB,ESC,CTRL,ALT"
        assertEquals(listOf("TAB", "ESC", "CTRL", "ALT"), TerminalExtraKeys.decodeIds(custom))
    }

    @Test
    fun zoomClampsAndSurvivesCancelledPinches() {
        assertEquals(TerminalZoom.MIN, TerminalZoom.clamp(0.01f))
        assertEquals(TerminalZoom.MAX, TerminalZoom.clamp(99f))
        assertEquals(TerminalZoom.DEFAULT, TerminalZoom.clamp(Float.NaN))
        assertEquals(1.0, TerminalZoom.apply(1f, 0f).toDouble(), 1e-6)
        assertEquals(1.0, TerminalZoom.apply(1f, -3f).toDouble(), 1e-6)
        assertEquals(1.5, TerminalZoom.apply(1f, 1.5f).toDouble(), 1e-6)
        assertEquals(TerminalZoom.MAX, TerminalZoom.apply(TerminalZoom.MAX, 4f))
        assertEquals(18.0, TerminalZoom.fontSizeSp(1.5f).toDouble(), 1e-6)
        assertEquals(24.0, TerminalZoom.lineHeightSp(1.5f).toDouble(), 1e-6)
        assertEquals(1.0, TerminalZoom.apply(1f, Float.NaN).toDouble(), 1e-6)
        assertFalse(TerminalZoom.apply(1f, 2f) == 1f)
    }
}
