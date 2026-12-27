package io.droidnux.core.terminal

import kotlinx.serialization.Serializable

enum class TerminalKeyKind {
    MODIFIER_CTRL,
    MODIFIER_ALT,
    SIGNAL_INT,
    RAW_BYTES,
}

/** Palette sections for the Keys dialog (E19). Order here is the order rows are shown. */
enum class TerminalKeyGroup {
    CONTROL,
    FUNCTION,
    NAVIGATION,
    NUMPAD,
    ALT_COMBOS,
    SYMBOLS,
    MODIFIERS,
}

data class TerminalExtraKeySpec(
    val id: String,
    val label: String,
    val kind: TerminalKeyKind = TerminalKeyKind.RAW_BYTES,
    val rawBytes: ByteArray = ByteArray(0),
)

/**
 * A user-created shortcut button (E17): a short [label] shown on the bar and the exact [payload]
 * text sent to the PTY when tapped. The payload is stored as typed; escape sequences (`\e`, `\n`,
 * `\t`, `\\`, `\xNN`) and control notation (`^C`) are decoded by
 * [TerminalExtraKeys.parseCustomPayload] at press time, so what the user sees in settings is what
 * they wrote.
 */
@Serializable
data class TerminalCustomKey(
    val label: String,
    val payload: String,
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
        // ---- E19: the rest of a PC keyboard, so the bar can be built by picking keys instead of
        // hand-typing payloads. Sequences are the standard xterm/VT ones a shell or readline
        // already understands; keys with no byte sequence in a terminal (Menu, ScrollLock,
        // PrintScreen, Super) are deliberately absent rather than faked.
        ctrlKey("BACKSPACE", "⌫", 0x7F),
        key("ENTER", "↵", "\r"),
        key("BACKTAB", "⇧Tab", "\u001B[Z"),
        ctrlKey("CTRL_B", "^B", 0x02),
        ctrlKey("CTRL_F", "^F", 0x06),
        ctrlKey("CTRL_G", "^G", 0x07),
        ctrlKey("CTRL_H", "^H", 0x08),
        ctrlKey("CTRL_J", "^J", 0x0A),
        ctrlKey("CTRL_N", "^N", 0x0E),
        ctrlKey("CTRL_O", "^O", 0x0F),
        ctrlKey("CTRL_P", "^P", 0x10),
        ctrlKey("CTRL_S", "^S", 0x13),
        ctrlKey("CTRL_T", "^T", 0x14),
        ctrlKey("CTRL_X", "^X", 0x18),
        ctrlKey("CTRL_Y", "^Y", 0x19),
        ctrlKey("CTRL_BACKSLASH", "^\\", 0x1C),
        ctrlKey("CTRL_RIGHT_BRACKET", "^]", 0x1D),
        ctrlKey("CTRL_CARET", "^^", 0x1E),
        ctrlKey("CTRL_SLASH", "^/", 0x1F),
        key("ALT_B", "Alt+B", "\u001Bb"),
        key("ALT_F", "Alt+F", "\u001Bf"),
        key("ALT_D", "Alt+D", "\u001Bd"),
        key("ALT_T", "Alt+T", "\u001Bt"),
        key("ALT_Y", "Alt+Y", "\u001By"),
        key("ALT_L", "Alt+L", "\u001Bl"),
        key("ALT_U", "Alt+U", "\u001Bu"),
        key("ALT_C", "Alt+C", "\u001Bc"),
        key("ALT_BACKSPACE", "Alt+⌫", "\u001B\u007F"),
        key("ALT_ENTER", "Alt+↵", "\u001B\r"),
        key("ALT_LEFT", "Alt+←", "\u001B[1;3D"),
        key("ALT_RIGHT", "Alt+→", "\u001B[1;3C"),
        key("SHIFT_LEFT", "⇧←", "\u001B[1;2D"),
        key("SHIFT_RIGHT", "⇧→", "\u001B[1;2C"),
        key("SHIFT_UP", "⇧↑", "\u001B[1;2A"),
        key("SHIFT_DOWN", "⇧↓", "\u001B[1;2B"),
        key("KP_0", "KP0", "0"),
        key("KP_1", "KP1", "1"),
        key("KP_2", "KP2", "2"),
        key("KP_3", "KP3", "3"),
        key("KP_4", "KP4", "4"),
        key("KP_5", "KP5", "5"),
        key("KP_6", "KP6", "6"),
        key("KP_7", "KP7", "7"),
        key("KP_8", "KP8", "8"),
        key("KP_9", "KP9", "9"),
        key("KP_DOT", "KP.", "."),
        key("KP_MINUS", "KP-", "-"),
        key("KP_PLUS", "KP+", "+"),
        key("KP_ASTERISK", "KP*", "*"),
        key("KP_SLASH", "KP/", "/"),
        key("KP_EQUALS", "KP=", "="),
        key("KP_ENTER", "KP↵", "\r"),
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
    ///
    /// Owner-defined default order (E15): `ESC -> CTRL -> ALT -> TAB -> nav keys -> everything else`.
    /// The nav block is the full `↑ ↓ ← → Home End PgUp PgDn Ins Del` row the owner listed, not the
    /// four bare arrows this bar used to show.
    val NAV_KEY_IDS: List<String> = listOf("UP", "DOWN", "LEFT", "RIGHT", "HOME", "END", "PGUP", "PGDN", "INS", "DEL")

    /**
     * E28 owner layout for the default 2-row bar (37 catalog keys + the 3 utility chips = 40 chips,
     * 20 per row, each row keeping the one-line chip size and scrolling sideways):
     *  * Row 1: Esc Ctrl Alt Tab, then the cursor-up arrow directly above Down, Home and End in the
     *    same top line, then ^C ^D ^L on the right of the first screen, then shell symbols.
     *  * Row 2: PgUp PgDn Ins, then the arrow cluster Left Down Right at positions 4-5-6 (Down sits
     *    exactly under Up from row 1, forming the inverted-T the owner asked for), Del, symbols,
     *    and finally the Copy/Paste/Clear utility chips the bar appends.
     */
    val DEFAULT_KEY_IDS: List<String> = listOf(
        // Row 1 (positions 1-20)
        "ESC", "CTRL", "ALT", "TAB", "UP", "HOME", "END", "CTRL_C", "CTRL_D", "CTRL_L",
        "PIPE", "AMP", "SEMI", "SLASH", "DASH", "TILDE", "BACKTICK", "QUOTE", "APOS", "LPAREN",
        // Row 2 (positions 21-37; the 3 utility chips complete the row)
        "PGUP", "PGDN", "INS", "LEFT", "DOWN", "RIGHT", "DEL", "RPAREN", "LBRACE", "RBRACE",
        "LT", "GT", "EQ", "DOLLAR", "STAR", "QUEST", "HASH",
    )

    /** The E27 default order, kept only so a persisted copy migrates to the E28 owner layout. */
    private val PREVIOUS_DEFAULT_KEY_IDS: List<String> = listOf(
        "ESC", "CTRL", "ALT", "TAB",
    ) + NAV_KEY_IDS + listOf(
        "CTRL_C", "CTRL_D", "CTRL_L",
        "PIPE", "AMP", "SEMI", "SLASH", "DASH", "TILDE", "BACKTICK",
        "QUOTE", "APOS", "LPAREN", "RPAREN", "LBRACE", "RBRACE",
        "LT", "GT", "EQ", "DOLLAR", "STAR", "QUEST", "HASH",
    )

    fun resolve(ids: List<String>): List<TerminalExtraKeySpec> = resolve(ids, emptyList())

    /**
     * Catalog keys in the persisted [ids] order, followed by the user's own custom buttons in
     * creation order. Custom buttons are always shown while they exist (delete one in the Keys
     * dialog to remove it); ids are positional (`CUSTOM_1`, `CUSTOM_2`, ...) and only used for
     * test tags / dedup, never persisted.
     */
    fun resolve(ids: List<String>, customKeys: List<TerminalCustomKey>): List<TerminalExtraKeySpec> {
        val valid = ids.mapNotNull { byId[it] }.distinctBy { it.id }
        val base = if (valid.isEmpty()) DEFAULT_KEY_IDS.mapNotNull { byId[it] } else valid
        return base + customSpecs(customKeys)
    }

    /** Specs for user-created buttons, in creation order. Empty payloads are dropped. */
    fun customSpecs(customKeys: List<TerminalCustomKey>): List<TerminalExtraKeySpec> =
        sanitizeCustomKeys(customKeys).mapIndexed { index, custom ->
            TerminalExtraKeySpec(
                id = "CUSTOM_${index + 1}",
                label = custom.label,
                kind = TerminalKeyKind.RAW_BYTES,
                rawBytes = parseCustomPayload(custom.payload),
            )
        }

    /**
     * Decodes a custom-button payload into the bytes sent to the PTY.
     *
     * Supported escapes (single left-to-right pass): `\e`/`\E` = ESC, `\n` = LF, `\r` = CR,
     * `\t` = TAB, `\\` = backslash, `\xNN` = one hex byte. Control notation: `^X` where X is a
     * printable ASCII letter/symbol maps to `X.code and 0x1F` (so `^C` sends SIGINT byte 0x03,
     * `^?` sends DEL 0x7F). A trailing lone `\` or unknown escape is kept literally.
     */
    fun parseCustomPayload(text: String): ByteArray {
        val out = mutableListOf<Byte>()
        var i = 0
        while (i < text.length) {
            val ch = text[i]
            when {
                ch == '\\' && i + 1 < text.length -> {
                    when (val esc = text[i + 1]) {
                        'e', 'E' -> { out += 0x1B.toByte(); i += 2 }
                        'n' -> { out += 0x0A.toByte(); i += 2 }
                        'r' -> { out += 0x0D.toByte(); i += 2 }
                        't' -> { out += 0x09.toByte(); i += 2 }
                        '\\' -> { out += '\\'.code.toByte(); i += 2 }
                        'x' -> {
                            val hex = text.substring(i + 2, minOf(text.length, i + 4))
                            val value = hex.toIntOrNull(16)
                            if (value != null && hex.length == 2) {
                                out += value.toByte(); i += 4
                            } else {
                                out += ch.code.toByte(); i += 1
                            }
                        }
                        else -> { out += esc.code.toByte(); i += 2 }
                    }
                }
                ch == '^' && i + 1 < text.length -> {
                    val next = text[i + 1]
                    when {
                        next == '?' -> { out += 0x7F.toByte(); i += 2 }
                        next.code in 0x40..0x5F -> {
                            out += (next.code and 0x1F).toByte(); i += 2
                        }
                        next in 'a'..'z' -> {
                            out += (next.uppercaseChar().code and 0x1F).toByte(); i += 2
                        }
                        else -> { out += ch.code.toByte(); i += 1 }
                    }
                }
                else -> {
                    // Append the full UTF-8 encoding of this code point (surrogate-safe).
                    val cp = text.codePointAt(i)
                    out += String(Character.toChars(cp)).toByteArray(Charsets.UTF_8).toList()
                    i += Character.charCount(cp)
                }
            }
        }
        return out.toByteArray()
    }

    const val MAX_CUSTOM_KEYS = 24
    const val MAX_CUSTOM_LABEL_CHARS = 16
    const val MAX_CUSTOM_PAYLOAD_CHARS = 128

    /** Trims, bounds and de-duplicates user custom keys (exact label+payload pairs). */
    fun sanitizeCustomKeys(customKeys: List<TerminalCustomKey>): List<TerminalCustomKey> =
        customKeys
            .map { TerminalCustomKey(it.label.trim().take(MAX_CUSTOM_LABEL_CHARS), it.payload.take(MAX_CUSTOM_PAYLOAD_CHARS)) }
            .filter { it.label.isNotEmpty() && it.payload.isNotEmpty() }
            .distinct()
            .take(MAX_CUSTOM_KEYS)

    /** E19 palette grouping: derived from the id so catalog entries need no extra field. */
    fun groupOf(spec: TerminalExtraKeySpec): TerminalKeyGroup = when {
        spec.id in NAV_KEY_IDS || spec.id.startsWith("SHIFT_") -> TerminalKeyGroup.NAVIGATION
        spec.id.startsWith("F") && spec.id.removePrefix("F").toIntOrNull() != null ->
            TerminalKeyGroup.FUNCTION
        spec.id.startsWith("CTRL_") || spec.id == "ENTER" || spec.id == "BACKSPACE" ||
            spec.id == "BACKTAB" -> TerminalKeyGroup.CONTROL
        spec.id.startsWith("KP_") -> TerminalKeyGroup.NUMPAD
        spec.id.startsWith("ALT_") -> TerminalKeyGroup.ALT_COMBOS
        spec.id in MODIFIER_IDS -> TerminalKeyGroup.MODIFIERS
        else -> TerminalKeyGroup.SYMBOLS
    }

    private val MODIFIER_IDS = setOf("ESC", "CTRL", "ALT", "TAB")

    /** Known catalog ids from [ids], de-duplicated, order preserved (no default fallback). */
    fun cleanIds(ids: List<String>): List<String> = ids.filter { it in byId }.distinct()

    /** Appends [id] when it is a real catalog key that is not already on the bar. */
    fun addId(ids: List<String>, id: String): List<String> {
        val clean = cleanIds(ids)
        return if (id in byId && id !in clean) clean + id else clean
    }

    /** Removes [id]; the bar is never emptied (removing the last key is a no-op). */
    fun removeId(ids: List<String>, id: String): List<String> {
        val clean = cleanIds(ids)
        val out = clean.filterNot { it == id }
        return out.ifEmpty { clean }
    }

    /**
     * Catalog keys that can still be added to a bar showing [currentIds]. Keys already on the
     * bar are excluded (E19: the add palette shows only what is missing, so a key can never be
     * added twice).
     */
    fun availableToAdd(currentIds: List<String>): List<TerminalExtraKeySpec> {
        val onBar = cleanIds(currentIds).toSet()
        return catalog.filter { it.id !in onBar }
    }

    /** [availableToAdd] grouped for the palette dialog, in [TerminalKeyGroup] order. */
    fun paletteGroups(currentIds: List<String>): List<Pair<TerminalKeyGroup, List<TerminalExtraKeySpec>>> =
        availableToAdd(currentIds)
            .groupBy { groupOf(it) }
            .entries
            .sortedBy { it.key.ordinal }
            .map { it.key to it.value }

    /**
     * Reorder helper for the Keys dialog and the drag gesture: moves [id] to [targetIndex] and drops
     * unknown/duplicate ids. Pure function so it can be unit-tested and re-used by the self-test.
     */
    fun moveId(ids: List<String>, id: String, targetIndex: Int): List<String> {
        val clean = ids.filter { it in byId }.distinct()
        val from = clean.indexOf(id)
        if (from < 0) return clean
        val to = targetIndex.coerceIn(0, clean.lastIndex)
        if (to == from) return clean
        val out = clean.toMutableList()
        out.removeAt(from)
        out.add(to, id)
        return out
    }

    /** True when the first `ESC, CTRL, ALT, TAB` block is in the owner-specified order. */
    fun startsWithOwnerOrder(ids: List<String>): Boolean =
        ids.take(4) == listOf("ESC", "CTRL", "ALT", "TAB")

    /**
     * True when [ids] carries the E28 owner layout: modifiers first, cursor-up at position 5 with
     * Home/End and ^C following in the top line, and the Left-Down-Right cluster consecutive
     * (Down lands under Up once the bar chunks 40 chips into 2 rows of 20).
     */
    fun navBlockAfterModifiers(ids: List<String>): Boolean {
        val head = listOf("ESC", "CTRL", "ALT", "TAB", "UP", "HOME", "END", "CTRL_C")
        if (ids.size < head.size) return false
        if (ids.take(head.size) != head) return false
        val cluster = ids.indexOf("LEFT")
        return cluster > 0 &&
            ids.getOrNull(cluster + 1) == "DOWN" &&
            ids.getOrNull(cluster + 2) == "RIGHT"
    }

    /**
     * The E14 default row, kept only to detect a persisted copy of it. Anyone who never customised the
     * bar gets the new owner order (with the full nav block) instead of a stale stored list.
     */
    private val LEGACY_DEFAULT_KEY_IDS: List<String> = listOf(
        "ESC", "CTRL", "ALT", "TAB", "LEFT", "DOWN", "UP", "RIGHT",
        "CTRL_C", "CTRL_D", "CTRL_L",
        "PIPE", "AMP", "SEMI", "SLASH", "DASH", "TILDE", "BACKTICK",
        "QUOTE", "APOS", "LPAREN", "RPAREN", "LBRACE", "RBRACE",
        "LT", "GT", "EQ", "DOLLAR", "STAR", "QUEST", "HASH",
    )

    fun encodeIds(ids: List<String>): String =
        ids.filter { it in byId }.distinct().joinToString(",")

    fun decodeIds(raw: String?): List<String> {
        if (raw.isNullOrBlank()) return DEFAULT_KEY_IDS
        val parsed = raw.split(',').map { it.trim() }.filter { it in byId }.distinct()
        if (parsed.isEmpty()) return DEFAULT_KEY_IDS
        // A stored copy of an old default is not a user choice; migrate it to the owner order.
        return if (parsed == LEGACY_DEFAULT_KEY_IDS || parsed == PREVIOUS_DEFAULT_KEY_IDS) {
            DEFAULT_KEY_IDS
        } else {
            parsed
        }
    }

    // Custom keys persist as one string: records joined by \u001E, label/payload by \u001F,
    // with %, \u001E and \u001F percent-escaped inside user text so any payload round-trips.
    private const val CUSTOM_FIELD_SEPARATOR = "\u001F"
    private const val CUSTOM_RECORD_SEPARATOR = "\u001E"

    fun encodeCustomKeys(customKeys: List<TerminalCustomKey>): String =
        sanitizeCustomKeys(customKeys).joinToString(CUSTOM_RECORD_SEPARATOR) { custom ->
            escapeCustomComponent(custom.label) + CUSTOM_FIELD_SEPARATOR + escapeCustomComponent(custom.payload)
        }

    fun decodeCustomKeys(raw: String?): List<TerminalCustomKey> {
        if (raw.isNullOrBlank()) return emptyList()
        val parsed = raw.split(CUSTOM_RECORD_SEPARATOR).mapNotNull { record ->
            val parts = record.split(CUSTOM_FIELD_SEPARATOR)
            if (parts.size != 2) {
                null
            } else {
                TerminalCustomKey(unescapeCustomComponent(parts[0]), unescapeCustomComponent(parts[1]))
            }
        }
        return sanitizeCustomKeys(parsed)
    }

    private fun escapeCustomComponent(value: String): String =
        value.replace("%", "%25")
            .replace(CUSTOM_FIELD_SEPARATOR, "%1F")
            .replace(CUSTOM_RECORD_SEPARATOR, "%1E")

    private fun unescapeCustomComponent(value: String): String =
        value.replace("%1F", CUSTOM_FIELD_SEPARATOR)
            .replace("%1E", CUSTOM_RECORD_SEPARATOR)
            .replace("%25", "%")
}
