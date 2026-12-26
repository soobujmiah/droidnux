package io.droidnux.core.terminal

enum class TerminalKeyKind {
    MODIFIER_CTRL,
    MODIFIER_ALT,
    SIGNAL_INT,
    RAW_BYTES,
}

data class TerminalExtraKeySpec(
    val id: String,
    val label: String,
    val kind: TerminalKeyKind = TerminalKeyKind.RAW_BYTES,
    val rawBytes: ByteArray = ByteArray(0),
)

/**
 * Pure-Kotlin catalog of customizable PC / shell shortcut keys for the terminal toolbar.
 * Zero Android dependencies; persisted as a list of key IDs inside AppSettings.
 */
object TerminalExtraKeys {

    private fun key(id: String, label: String, seq: String) =
        TerminalExtraKeySpec(id = id, label = label, rawBytes = seq.toByteArray(Charsets.UTF_8))

    private fun ctrlKey(id: String, label: String, byteVal: Int) =
        TerminalExtraKeySpec(id = id, label = label, rawBytes = byteArrayOf(byteVal.toByte()))

    val catalog: List<TerminalExtraKeySpec> = listOf(
        ctrlKey("ESC", "Esc", 0x1B),
        TerminalExtraKeySpec("CTRL", "Ctrl", TerminalKeyKind.MODIFIER_CTRL),
        TerminalExtraKeySpec("ALT", "Alt", TerminalKeyKind.MODIFIER_ALT),
        ctrlKey("TAB", "Tab", '\t'.code),
        key("LEFT", "←", "\u001B[D"),
        key("DOWN", "↓", "\u001B[B"),
        key("UP", "↑", "\u001B[A"),
        key("RIGHT", "→", "\u001B[C"),
        TerminalExtraKeySpec("CTRL_C", "^C", TerminalKeyKind.SIGNAL_INT),
        ctrlKey("CTRL_D", "^D", 0x04),
        ctrlKey("CTRL_L", "^L", 0x0C),
        ctrlKey("CTRL_A", "^A", 0x01),
        ctrlKey("CTRL_E", "^E", 0x05),
        ctrlKey("CTRL_R", "^R", 0x12),
        ctrlKey("CTRL_W", "^W", 0x17),
        ctrlKey("CTRL_U", "^U", 0x15),
        ctrlKey("CTRL_K", "^K", 0x0B),
        ctrlKey("CTRL_Z", "^Z", 0x1A),
        key("HOME", "Home", "\u001B[H"),
        key("END", "End", "\u001B[F"),
        key("PGUP", "PgUp", "\u001B[5~"),
        key("PGDN", "PgDn", "\u001B[6~"),
        key("INS", "Ins", "\u001B[2~"),
        key("DEL", "Del", "\u001B[3~"),
        key("PIPE", "|", "|"),
        key("SLASH", "/", "/"),
        key("BACKSLASH", "\\", "\\"),
        key("DASH", "-", "-"),
        key("UNDERSCORE", "_", "_"),
        key("TILDE", "~", "~"),
        key("BACKTICK", "`", "`"),
        key("AMP", "&", "&"),
        key("SEMI", ";", ";"),
        key("COLON", ":", ":"),
        key("QUOTE", "\"", "\""),
        key("APOS", "'", "'"),
        key("LPAREN", "(", "("),
        key("RPAREN", ")", ")"),
        key("LBRACK", "[", "["),
        key("RBRACK", "]", "]"),
        key("LBRACE", "{", "{"),
        key("RBRACE", "}", "}"),
        key("LT", "<", "<"),
        key("GT", ">", ">"),
        key("EQ", "=", "="),
        key("PLUS", "+", "+"),
        key("STAR", "*", "*"),
        key("QUEST", "?", "?"),
        key("DOLLAR", "$", "$"),
        key("HASH", "#", "#"),
        key("PCT", "%", "%"),
        key("CARET", "^", "^"),
        key("BANG", "!", "!"),
        key("AT", "@", "@"),
        key("F1", "F1", "\u001BOP"),
        key("F2", "F2", "\u001BOQ"),
        key("F3", "F3", "\u001BOR"),
        key("F4", "F4", "\u001BOS"),
        key("F5", "F5", "\u001B[15~"),
        key("F6", "F6", "\u001B[17~"),
        key("F7", "F7", "\u001B[18~"),
        key("F8", "F8", "\u001B[19~"),
        key("F9", "F9", "\u001B[20~"),
        key("F10", "F10", "\u001B[21~"),
        key("F11", "F11", "\u001B[23~"),
        key("F12", "F12", "\u001B[24~"),
    )

    val byId: Map<String, TerminalExtraKeySpec> = catalog.associateBy { it.id }

    /**
     * Default bar contents.
     *
     * Two defects are pinned here: the bar used to render `Esc`/`Tab` twice (once as a fixed chip and
     * once as an extra key), and the shell symbols the owner needs — `&` above all — were only reachable
     * through the Keys dialog, which read as "my symbol keys disappeared". Every entry resolves to a real
     * key in [catalog] and the list is distinct.
     */
    val DEFAULT_KEY_IDS: List<String> = listOf(
        "ESC", "CTRL", "ALT", "TAB", "LEFT", "DOWN", "UP", "RIGHT",
        "CTRL_C", "CTRL_D", "CTRL_L",
        "PIPE", "AMP", "SEMI", "SLASH", "DASH", "TILDE", "BACKTICK",
        "QUOTE", "APOS", "LPAREN", "RPAREN", "LBRACE", "RBRACE",
        "LT", "GT", "EQ", "DOLLAR", "STAR", "QUEST", "HASH",
    )

    fun resolve(ids: List<String>): List<TerminalExtraKeySpec> {
        val valid = ids.mapNotNull { byId[it] }.distinctBy { it.id }
        return if (valid.isEmpty()) DEFAULT_KEY_IDS.mapNotNull { byId[it] } else valid
    }

    fun encodeIds(ids: List<String>): String =
        ids.filter { it in byId }.distinct().joinToString(",")

    fun decodeIds(raw: String?): List<String> {
        if (raw.isNullOrBlank()) return DEFAULT_KEY_IDS
        val parsed = raw.split(',').map { it.trim() }.filter { it in byId }.distinct()
        return if (parsed.isEmpty()) DEFAULT_KEY_IDS else parsed
    }
}
