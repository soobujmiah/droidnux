package io.droidnux.core.terminal

/**
 * Pure-Kotlin VT100/ANSI terminal screen & scrollback buffer.
 * Zero Android dependencies so escape-sequence handling, scrollback limits, resize,
 * alternate screen, and SGR attributes are thoroughly unit-tested on JVM.
 */
data class TerminalCellStyle(
    val fgColor: Int = DEFAULT_COLOR,
    val bgColor: Int = DEFAULT_COLOR,
    val bold: Boolean = false,
    val underline: Boolean = false,
    val reverse: Boolean = false,
) {
    companion object {
        const val DEFAULT_COLOR = -1
        val DEFAULT = TerminalCellStyle()
    }
}

data class TerminalStyledRun(
    val text: String,
    val style: TerminalCellStyle,
)

data class TerminalRenderedLine(
    val runs: List<TerminalStyledRun>,
    val isCursorRow: Boolean,
    val cursorCol: Int,
)

class AnsiTerminalBuffer(
    rows: Int = 24,
    cols: Int = 80,
    private val maxScrollbackLines: Int = 1000,
) {
    var rows: Int = rows.coerceAtLeast(4)
        private set
    var cols: Int = cols.coerceAtLeast(16)
        private set

    var cursorRow: Int = 0
        private set
    var cursorCol: Int = 0
        private set
    var cursorVisible: Boolean = true
        private set
    var bracketedPasteEnabled: Boolean = false
        private set
    var bellCount: Int = 0
        private set

    private var currentStyle: TerminalCellStyle = TerminalCellStyle.DEFAULT
    private var inAltScreen: Boolean = false

    private val scrollback = ArrayDeque<MutableList<StyledChar>>()
    private var screen: MutableList<MutableList<StyledChar>> = createBlankScreen(this.rows, this.cols)
    private var savedMainScreen: MutableList<MutableList<StyledChar>>? = null
    private var savedMainCursor: Pair<Int, Int> = 0 to 0

    // Incremental UTF-8 decoder state for split PTY reads.
    private val pendingUtf8 = ByteArray(4)
    private var pendingUtf8Len = 0

    // Escape / CSI parser state.
    private enum class ParseState { GROUND, ESC, CSI, OSC, OSC_ESC }
    private var parseState = ParseState.GROUND
    private val csiBuffer = StringBuilder()

    private data class StyledChar(
        val ch: Char,
        val style: TerminalCellStyle,
    )

    fun appendBytes(bytes: ByteArray) {
        if (bytes.isEmpty()) return
        val combined = if (pendingUtf8Len > 0) {
            ByteArray(pendingUtf8Len + bytes.size).also {
                System.arraycopy(pendingUtf8, 0, it, 0, pendingUtf8Len)
                System.arraycopy(bytes, 0, it, pendingUtf8Len, bytes.size)
                pendingUtf8Len = 0
            }
        } else {
            bytes
        }
        var trailingIncomplete = 0
        var i = combined.size - 1
        while (i >= 0 && trailingIncomplete < 3) {
            val b = combined[i].toInt() and 0xFF
            if ((b and 0xC0) == 0x80) {
                trailingIncomplete += 1
                i -= 1
            } else {
                val expected = when {
                    b < 0x80 -> 1
                    (b and 0xE0) == 0xC0 -> 2
                    (b and 0xF0) == 0xE0 -> 3
                    (b and 0xF8) == 0xF0 -> 4
                    else -> 1
                }
                val have = combined.size - i
                if (have < expected) {
                    System.arraycopy(combined, i, pendingUtf8, 0, have)
                    pendingUtf8Len = have
                    appendText(String(combined, 0, i, Charsets.UTF_8))
                    return
                }
                break
            }
        }
        appendText(String(combined, Charsets.UTF_8))
    }

    fun appendText(text: String) {
        for (ch in text) {
            when (parseState) {
                ParseState.GROUND -> handleGroundChar(ch)
                ParseState.ESC -> handleEscChar(ch)
                ParseState.CSI -> handleCsiChar(ch)
                ParseState.OSC -> {
                    when (ch) {
                        '\u0007' -> parseState = ParseState.GROUND
                        '\u001B' -> parseState = ParseState.OSC_ESC
                    }
                }
                ParseState.OSC_ESC -> {
                    parseState = if (ch == '\\') ParseState.GROUND else ParseState.OSC
                }
            }
        }
    }

    fun resize(newRows: Int, newCols: Int) {
        val targetRows = newRows.coerceAtLeast(4)
        val targetCols = newCols.coerceAtLeast(16)
        if (targetRows == rows && targetCols == cols) return

        val resized = createBlankScreen(targetRows, targetCols)
        val newCursorRow: Int
        if (targetRows < rows) {
            // Trim unused blank rows below the cursor first so IME open never dumps empty space into scrollback.
            val rowOffset = (cursorRow + 1 - targetRows).coerceAtLeast(0)
            if (!inAltScreen && rowOffset > 0) {
                for (r in 0 until rowOffset) {
                    pushScrollback(screen[r])
                }
            }
            val copyCount = minOf(rows - rowOffset, targetRows)
            for (r in 0 until copyCount) {
                val src = screen[r + rowOffset]
                val dst = resized[r]
                for (c in 0 until minOf(src.size, targetCols)) {
                    dst[c] = src[c]
                }
            }
            newCursorRow = (cursorRow - rowOffset).coerceIn(0, targetRows - 1)
        } else {
            // Pull recently evicted lines back from scrollback when growing (e.g. IME closed) to eliminate blank gaps.
            val pullCount = if (!inAltScreen) minOf(targetRows - rows, scrollback.size) else 0
            for (i in pullCount - 1 downTo 0) {
                val restored = scrollback.removeLast()
                val dst = resized[i]
                for (c in 0 until minOf(restored.size, targetCols)) {
                    dst[c] = restored[c]
                }
            }
            for (r in 0 until rows) {
                val src = screen[r]
                val dst = resized[r + pullCount]
                for (c in 0 until minOf(src.size, targetCols)) {
                    dst[c] = src[c]
                }
            }
            newCursorRow = (cursorRow + pullCount).coerceIn(0, targetRows - 1)
        }
        screen = resized
        rows = targetRows
        cols = targetCols
        cursorRow = newCursorRow
        cursorCol = cursorCol.coerceIn(0, cols - 1)
    }

    fun clearAll() {
        scrollback.clear()
        screen = createBlankScreen(rows, cols)
        cursorRow = 0
        cursorCol = 0
        currentStyle = TerminalCellStyle.DEFAULT
        parseState = ParseState.GROUND
        csiBuffer.clear()
        pendingUtf8Len = 0
    }

    fun scrollbackSize(): Int = scrollback.size

    fun renderedLines(includeScrollback: Boolean = true): List<TerminalRenderedLine> {
        val out = mutableListOf<TerminalRenderedLine>()
        if (includeScrollback && !inAltScreen) {
            for (row in scrollback) {
                out.add(TerminalRenderedLine(rowToRuns(row), isCursorRow = false, cursorCol = 0))
            }
        }
        for (r in 0 until rows) {
            out.add(
                TerminalRenderedLine(
                    runs = rowToRuns(screen[r]),
                    isCursorRow = cursorVisible && r == cursorRow,
                    cursorCol = cursorCol,
                ),
            )
        }
        return out
    }

    fun toPlainText(includeScrollback: Boolean = true): String {
        val lines = mutableListOf<String>()
        if (includeScrollback && !inAltScreen) {
            for (row in scrollback) {
                lines.add(rowToPlainString(row))
            }
        }
        for (row in screen) {
            lines.add(rowToPlainString(row))
        }
        while (lines.isNotEmpty() && lines.last().isEmpty()) {
            lines.removeAt(lines.lastIndex)
        }
        return lines.joinToString("\n")
    }

    private fun handleGroundChar(ch: Char) {
        when (ch) {
            '\u001B' -> parseState = ParseState.ESC
            '\r' -> cursorCol = 0
            '\n' -> lineFeed()
            '\b' -> cursorCol = (cursorCol - 1).coerceAtLeast(0)
            '\t' -> {
                val nextTab = ((cursorCol / 8) + 1) * 8
                cursorCol = nextTab.coerceAtMost(cols - 1)
            }
            '\u0007' -> bellCount += 1
            else -> {
                if (ch.code >= 0x20 || ch == '\u00A0') {
                    if (cursorCol >= cols) {
                        cursorCol = 0
                        lineFeed()
                    }
                    screen[cursorRow][cursorCol] = StyledChar(ch, currentStyle)
                    cursorCol += 1
                }
            }
        }
    }

    private fun handleEscChar(ch: Char) {
        when (ch) {
            '[' -> {
                csiBuffer.clear()
                parseState = ParseState.CSI
            }
            ']' -> parseState = ParseState.OSC
            'c' -> {
                clearAll()
                parseState = ParseState.GROUND
            }
            'M' -> {
                if (cursorRow > 0) cursorRow -= 1
                parseState = ParseState.GROUND
            }
            else -> parseState = ParseState.GROUND
        }
    }

    private fun handleCsiChar(ch: Char) {
        if (ch.code in 0x40..0x7E) {
            dispatchCsi(csiBuffer.toString(), ch)
            csiBuffer.clear()
            parseState = ParseState.GROUND
        } else {
            if (csiBuffer.length < 64) csiBuffer.append(ch)
        }
    }

    private fun dispatchCsi(rawParams: String, finalChar: Char) {
        if (rawParams.startsWith('?')) {
            handlePrivateMode(rawParams.substring(1), finalChar)
            return
        }
        val params = if (rawParams.isEmpty()) {
            emptyList()
        } else {
            rawParams.split(';').map { it.toIntOrNull() ?: 0 }
        }
        val p0 = params.getOrElse(0) { 0 }
        when (finalChar) {
            'A' -> cursorRow = (cursorRow - p0.coerceAtLeast(1)).coerceAtLeast(0)
            'B' -> cursorRow = (cursorRow + p0.coerceAtLeast(1)).coerceAtMost(rows - 1)
            'C' -> cursorCol = (cursorCol + p0.coerceAtLeast(1)).coerceAtMost(cols - 1)
            'D' -> cursorCol = (cursorCol - p0.coerceAtLeast(1)).coerceAtLeast(0)
            'G' -> cursorCol = (p0.coerceAtLeast(1) - 1).coerceIn(0, cols - 1)
            'H', 'f' -> {
                val r = params.getOrElse(0) { 1 }.coerceAtLeast(1) - 1
                val c = params.getOrElse(1) { 1 }.coerceAtLeast(1) - 1
                cursorRow = r.coerceIn(0, rows - 1)
                cursorCol = c.coerceIn(0, cols - 1)
            }
            'J' -> eraseDisplay(p0)
            'K' -> eraseLine(p0)
            'm' -> applySgr(if (params.isEmpty()) listOf(0) else params)
            else -> Unit
        }
    }

    private fun handlePrivateMode(raw: String, finalChar: Char) {
        val enable = finalChar == 'h'
        if (!enable && finalChar != 'l') return
        for (part in raw.split(';')) {
            when (part.toIntOrNull()) {
                25 -> cursorVisible = enable
                2004 -> bracketedPasteEnabled = enable
                1049 -> {
                    if (enable && !inAltScreen) {
                        savedMainScreen = screen
                        savedMainCursor = cursorRow to cursorCol
                        screen = createBlankScreen(rows, cols)
                        cursorRow = 0
                        cursorCol = 0
                        inAltScreen = true
                    } else if (!enable && inAltScreen) {
                        screen = savedMainScreen ?: createBlankScreen(rows, cols)
                        savedMainScreen = null
                        cursorRow = savedMainCursor.first.coerceIn(0, rows - 1)
                        cursorCol = savedMainCursor.second.coerceIn(0, cols - 1)
                        inAltScreen = false
                    }
                }
            }
        }
    }

    private fun eraseDisplay(mode: Int) {
        when (mode) {
            0 -> {
                eraseLine(0)
                for (r in cursorRow + 1 until rows) screen[r] = createBlankRow(cols)
            }
            1 -> {
                eraseLine(1)
                for (r in 0 until cursorRow) screen[r] = createBlankRow(cols)
            }
            2, 3 -> {
                if (mode == 3) scrollback.clear()
                screen = createBlankScreen(rows, cols)
            }
        }
    }

    private fun eraseLine(mode: Int) {
        val row = screen[cursorRow]
        val blank = StyledChar(' ', TerminalCellStyle.DEFAULT)
        when (mode) {
            0 -> for (c in cursorCol.coerceAtMost(cols) until cols) row[c] = blank
            1 -> for (c in 0..cursorCol.coerceAtMost(cols - 1)) row[c] = blank
            2 -> screen[cursorRow] = createBlankRow(cols)
        }
    }

    private fun applySgr(codes: List<Int>) {
        var i = 0
        while (i < codes.size) {
            when (val code = codes[i]) {
                0 -> currentStyle = TerminalCellStyle.DEFAULT
                1 -> currentStyle = currentStyle.copy(bold = true)
                4 -> currentStyle = currentStyle.copy(underline = true)
                7 -> currentStyle = currentStyle.copy(reverse = true)
                22 -> currentStyle = currentStyle.copy(bold = false)
                24 -> currentStyle = currentStyle.copy(underline = false)
                27 -> currentStyle = currentStyle.copy(reverse = false)
                in 30..37 -> currentStyle = currentStyle.copy(fgColor = code - 30)
                39 -> currentStyle = currentStyle.copy(fgColor = TerminalCellStyle.DEFAULT_COLOR)
                in 40..47 -> currentStyle = currentStyle.copy(bgColor = code - 40)
                49 -> currentStyle = currentStyle.copy(bgColor = TerminalCellStyle.DEFAULT_COLOR)
                in 90..97 -> currentStyle = currentStyle.copy(fgColor = (code - 90) + 8)
                in 100..107 -> currentStyle = currentStyle.copy(bgColor = (code - 100) + 8)
                38 -> {
                    if (i + 2 < codes.size && codes[i + 1] == 5) {
                        currentStyle = currentStyle.copy(fgColor = codes[i + 2].coerceIn(0, 255))
                        i += 2
                    }
                }
                48 -> {
                    if (i + 2 < codes.size && codes[i + 1] == 5) {
                        currentStyle = currentStyle.copy(bgColor = codes[i + 2].coerceIn(0, 255))
                        i += 2
                    }
                }
            }
            i += 1
        }
    }

    private fun lineFeed() {
        if (cursorRow < rows - 1) {
            cursorRow += 1
        } else {
            val evicted = screen.removeAt(0)
            if (!inAltScreen) pushScrollback(evicted)
            screen.add(createBlankRow(cols))
        }
    }

    private fun pushScrollback(row: MutableList<StyledChar>) {
        scrollback.addLast(row)
        while (scrollback.size > maxScrollbackLines) {
            scrollback.removeFirst()
        }
    }

    private fun rowToPlainString(row: List<StyledChar>): String {
        var end = row.size
        while (end > 0 && row[end - 1].ch == ' ') end -= 1
        if (end == 0) return ""
        val sb = StringBuilder(end)
        for (i in 0 until end) sb.append(row[i].ch)
        return sb.toString()
    }

    private fun rowToRuns(row: List<StyledChar>): List<TerminalStyledRun> {
        var end = row.size
        while (end > 0 && row[end - 1].ch == ' ' && row[end - 1].style == TerminalCellStyle.DEFAULT) {
            end -= 1
        }
        if (end == 0) return emptyList()
        val runs = mutableListOf<TerminalStyledRun>()
        var runStyle = row[0].style
        val sb = StringBuilder()
        for (i in 0 until end) {
            val cell = row[i]
            if (cell.style != runStyle) {
                runs.add(TerminalStyledRun(sb.toString(), runStyle))
                sb.clear()
                runStyle = cell.style
            }
            sb.append(cell.ch)
        }
        if (sb.isNotEmpty()) runs.add(TerminalStyledRun(sb.toString(), runStyle))
        return runs
    }

    private fun createBlankScreen(r: Int, c: Int): MutableList<MutableList<StyledChar>> =
        MutableList(r) { createBlankRow(c) }

    private fun createBlankRow(c: Int): MutableList<StyledChar> =
        MutableList(c) { StyledChar(' ', TerminalCellStyle.DEFAULT) }
}
