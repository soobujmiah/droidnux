package io.droidnux.core.terminal

import io.droidnux.core.execution.CommandPolicy
import io.droidnux.core.execution.ProcessSpec
import io.droidnux.core.model.AppResult
import io.droidnux.core.settings.DefaultSettingsValidator
import java.nio.file.Files
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class TerminalExtraKeysTest {

    @Test
    fun extraKeysEncodeDecodeAndFallback_workCleanly() {
        val encoded = TerminalExtraKeys.encodeIds(listOf("ESC", "F1", "BOGUS", "ESC", "HOME"))
        assertEquals("ESC,F1,HOME", encoded)
        assertEquals(listOf("ESC", "F1", "HOME"), TerminalExtraKeys.decodeIds(encoded))
        assertEquals(TerminalExtraKeys.DEFAULT_KEY_IDS, TerminalExtraKeys.decodeIds(""))
        assertEquals(TerminalExtraKeys.DEFAULT_KEY_IDS, TerminalExtraKeys.decodeIds("UNKNOWN"))
        assertEquals(TerminalExtraKeys.DEFAULT_KEY_IDS, TerminalExtraKeys.resolve(emptyList()).map { it.id })
        assertTrue(TerminalExtraKeys.byId.containsKey("F12"))
        assertTrue(TerminalExtraKeys.byId.containsKey("PGUP"))
        assertTrue(TerminalExtraKeys.byId.containsKey("DEL"))
    }

    @Test
    fun targetFpsValidation_acceptsAutoAndManualRangeOnly() {
        assertTrue(DefaultSettingsValidator.validateTargetFps(0) is AppResult.Success)
        assertTrue(DefaultSettingsValidator.validateTargetFps(60) is AppResult.Success)
        assertTrue(DefaultSettingsValidator.validateTargetFps(144) is AppResult.Success)
        assertTrue(DefaultSettingsValidator.validateTargetFps(15) is AppResult.Failure)
        assertTrue(DefaultSettingsValidator.validateTargetFps(240) is AppResult.Failure)
    }

    @Test
    fun commandPolicy_allowsCleanPs1Prompt() {
        val root = Files.createTempDirectory("droidnux-policy-test")
        try {
            val spec = ProcessSpec(
                sessionId = "s1",
                label = "Shell 1",
                executable = "/system/bin/sh",
                args = listOf("-i"),
                workingDirectory = root,
                environment = mapOf("PS1" to "$ ", "ENV" to "/data/user/0/io.droidnux.app/.droidnux_mkshrc", "TOKEN_SECRET" to "nope"),
                engineId = ProcessSpec.DEFAULT_L0_ENGINE_ID,
            )
            val res = CommandPolicy.validateAndSanitize(spec, root)
            assertTrue(res is AppResult.Success)
            val sanitized = (res as AppResult.Success).value
            assertEquals("$ ", sanitized.environment["PS1"])
            assertEquals("/data/user/0/io.droidnux.app/.droidnux_mkshrc", sanitized.environment["ENV"])
            assertTrue("TOKEN_SECRET" !in sanitized.environment)
        } finally {
            root.toFile().deleteRecursively()
        }
    }
    /**
     * Owner request after E12: "the shortcut bar has duplicates and the & style symbols are gone".
     * The defaults must be distinct, resolve to real keys, keep their order, and include `&`.
     */
    @Test
    fun defaultKeyRowHasNoDuplicatesAndKeepsShellSymbols() {
        val defaults = TerminalExtraKeys.DEFAULT_KEY_IDS
        assertEquals(defaults.size, defaults.distinct().size)
        assertTrue(defaults.all { TerminalExtraKeys.byId.containsKey(it) })
        assertTrue("AMP" in defaults)
        assertEquals("&", TerminalExtraKeys.byId.getValue("AMP").rawBytes.toString(Charsets.UTF_8))
        listOf("PIPE", "SEMI", "LPAREN", "RPAREN", "LBRACE", "RBRACE", "DOLLAR", "STAR").forEach {
            assertTrue("default row must keep $it", it in defaults)
        }
        // A user-selected order is preserved exactly (this is what "customization" means on the bar).
        val custom = listOf("AMP", "SEMI", "CTRL_C", "ESC")
        assertEquals(custom, TerminalExtraKeys.resolve(custom).map { it.id })
        assertEquals(custom, TerminalExtraKeys.decodeIds(TerminalExtraKeys.encodeIds(custom)))
        // The Esc/Tab chips that used to be duplicated now come from this list only.
        assertTrue("ESC" in defaults && "TAB" in defaults)
    }

    /**
     * E17: user-created buttons. Round-trip through the persisted string form, decode payload
     * escapes (^C, \e, \xNN), and appear after the catalog keys on the bar in creation order.
     */
    @Test
    fun customKeysRoundTripAndDecodePayloads() {
        val customs = listOf(
            TerminalCustomKey("git st", "git status\n"),
            TerminalCustomKey("esc^c", "\\e^C"),
            TerminalCustomKey("path %x", "ls /tmp%1Fdone"),
        )
        val encoded = TerminalExtraKeys.encodeCustomKeys(customs)
        assertEquals(customs, TerminalExtraKeys.decodeCustomKeys(encoded))
        assertEquals(emptyList<TerminalCustomKey>(), TerminalExtraKeys.decodeCustomKeys(null))
        assertEquals(emptyList<TerminalCustomKey>(), TerminalExtraKeys.decodeCustomKeys(""))

        // Payload grammar
        assertEquals(
            byteArrayOf(0x1B, 'O'.code.toByte(), 'A'.code.toByte(), 0x03).toList(),
            TerminalExtraKeys.parseCustomPayload("\\eOA^C").toList(),
        )
        assertEquals("git status\n", TerminalExtraKeys.parseCustomPayload("git status\\n").toString(Charsets.UTF_8))
        assertEquals(byteArrayOf(0x41).toList(), TerminalExtraKeys.parseCustomPayload("\\x41").toList())
        assertEquals(byteArrayOf(0x7F).toList(), TerminalExtraKeys.parseCustomPayload("^?").toList())
        assertEquals("a\\", TerminalExtraKeys.parseCustomPayload("a\\\\").toString(Charsets.UTF_8))
        assertEquals(byteArrayOf('a'.code.toByte(), '\\'.code.toByte()).toList(), TerminalExtraKeys.parseCustomPayload("a\\").toList())

        // Bar composition: catalog order first, customs appended with positional ids.
        val bar = TerminalExtraKeys.resolve(TerminalExtraKeys.DEFAULT_KEY_IDS, customs)
        assertEquals(TerminalExtraKeys.DEFAULT_KEY_IDS, bar.take(TerminalExtraKeys.DEFAULT_KEY_IDS.size).map { it.id })
        assertEquals(listOf("CUSTOM_1", "CUSTOM_2", "CUSTOM_3"), bar.takeLast(3).map { it.id })
        assertEquals("git st", bar.last { it.id == "CUSTOM_1" }.label)
        assertEquals("git status\n", bar.last { it.id == "CUSTOM_1" }.rawBytes.toString(Charsets.UTF_8))

        // Sanitization: blanks dropped, labels trimmed, exact duplicates removed, cap enforced.
        val messy = listOf(
            TerminalCustomKey("", "x"),
            TerminalCustomKey("  ok  ", "y"),
            TerminalCustomKey("ok", "y"),
            TerminalCustomKey("   ", "z"),
        )
        assertEquals(listOf(TerminalCustomKey("ok", "y")), TerminalExtraKeys.sanitizeCustomKeys(messy))
        val many = (1..40).map { TerminalCustomKey("k$it", "v$it") }
        assertEquals(TerminalExtraKeys.MAX_CUSTOM_KEYS, TerminalExtraKeys.sanitizeCustomKeys(many).size)
    }

}
