package io.droidnux.core.terminal

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AnsiTerminalBufferTest {

    @Test
    fun textCrlfBackspaceTabAndSgrColors_renderCorrectly() {
        val buf = AnsiTerminalBuffer(rows = 10, cols = 40)
        buf.appendText("Hello\u001B[1;32m World\u001B[0m\r\n")
        buf.appendText("ab\bc\t!\r\n")
        buf.appendText("\u001B[38;5;196mRED256\u001B[0m")

        val plain = buf.toPlainText()
        assertTrue(plain.startsWith("Hello World\nac"))
        assertTrue(plain.contains("RED256"))

        val lines = buf.renderedLines()
        val greenRun = lines[0].runs.first { it.text.contains("World") }
        assertTrue(greenRun.style.bold)
        assertEquals(2, greenRun.style.fgColor)

        val red256Run = lines[2].runs.first { it.text.contains("RED256") }
        assertEquals(196, red256Run.style.fgColor)
    }

    @Test
    fun scrollbackCapAltScreenResizeAndSplitUtf8_workCleanly() {
        val buf = AnsiTerminalBuffer(rows = 4, cols = 20, maxScrollbackLines = 3)
        repeat(10) { idx -> buf.appendText("line-$idx\r\n") }
        assertEquals(3, buf.scrollbackSize())
        assertFalse(buf.toPlainText().contains("line-0"))
        assertTrue(buf.toPlainText().contains("line-9"))

        // Split multi-byte Bangla UTF-8 character across two PTY chunks.
        val bangla = "ক".toByteArray(Charsets.UTF_8)
        buf.appendBytes(bangla.copyOfRange(0, 1))
        buf.appendBytes(bangla.copyOfRange(1, bangla.size))
        assertTrue(buf.toPlainText().contains("ক"))

        // Alternate screen restores main screen cleanly.
        val beforeAlt = buf.toPlainText(includeScrollback = false)
        buf.appendText("\u001B[?1049hALT-SCREEN")
        assertTrue(buf.toPlainText(includeScrollback = false).contains("ALT-SCREEN"))
        buf.appendText("\u001B[?1049l")
        assertEquals(beforeAlt, buf.toPlainText(includeScrollback = false))

        buf.resize(newRows = 6, newCols = 32)
        assertEquals(6, buf.rows)
        assertEquals(32, buf.cols)
    }

    @Test
    fun resizeShrinkAndGrow_restoresScrollbackAndPreventsBlankGaps() {
        // Case 1: mostly empty screen (cursor near top) — shrinking must drop trailing blank rows, not real lines.
        val sparse = AnsiTerminalBuffer(rows = 12, cols = 40, maxScrollbackLines = 50)
        sparse.appendText("$ echo ok\r\nok\r\n$ ")
        sparse.resize(newRows = 6, newCols = 40)
        assertEquals(0, sparse.scrollbackSize())
        assertEquals(2, sparse.cursorRow)
        sparse.resize(newRows = 12, newCols = 40)
        assertEquals(2, sparse.cursorRow)
        assertTrue(sparse.toPlainText(includeScrollback = false).startsWith("$ echo ok\nok\n$"))

        // Case 2: full screen — shrink pushes top rows to scrollback; grow pulls them exact-order back down.
        val full = AnsiTerminalBuffer(rows = 10, cols = 40, maxScrollbackLines = 50)
        repeat(10) { i ->
            full.appendText("L$i")
            if (i < 9) full.appendText("\r\n")
        }
        assertEquals(9, full.cursorRow)
        full.resize(newRows = 6, newCols = 40)
        assertEquals(4, full.scrollbackSize())
        assertEquals(5, full.cursorRow)
        full.resize(newRows = 10, newCols = 40)
        assertEquals(0, full.scrollbackSize())
        assertEquals(9, full.cursorRow)
        assertEquals((0..9).joinToString("\n") { "L$it" }, full.toPlainText(includeScrollback = false))
    }
}
