package io.droidnux.core.terminal

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TerminalInputControllerTest {

    @Test
    fun livePty_appendsCharactersOnceWithNoDuplicateOnRepeatedEvent() {
        val step1 = TerminalInputController.computeLivePtyDelta("", "e", null, null, false, false)
        assertArrayEquals("e".toByteArray(), step1.bytesToSend)
        assertEquals("e", step1.nextCommittedText)

        // Duplicate event must emit zero bytes (no double echo).
        val dup = TerminalInputController.computeLivePtyDelta("e", "e", null, null, false, false)
        assertEquals(0, dup.bytesToSend.size)

        val step2 = TerminalInputController.computeLivePtyDelta("e", "echo hi", null, null, false, false)
        assertArrayEquals("cho hi".toByteArray(), step2.bytesToSend)
        assertEquals("echo hi", step2.nextCommittedText)
    }

    /**
     * Regression for the owner's "a second character erases the first" report on 0.5.9-m4. The controller
     * is only correct when the caller feeds it the *whole* field text and keeps the returned mirror; a
     * caller that resets the field after every keystroke makes each diff look like a deletion.
     */
    @Test
    fun livePty_sequentialKeystrokesWithMirrorKeptEmitNoDeletes() {
        var mirror = ""
        val sent = StringBuilder()
        listOf("l", "s", " ", "-", "l", "a").forEach { ch ->
            val next = mirror + ch
            val step = TerminalInputController.computeLivePtyDelta(mirror, next, null, null, false, false)
            sent.append(step.bytesToSend.toString(Charsets.UTF_8))
            mirror = step.nextCommittedText
        }
        assertEquals("ls -la", sent.toString())
        assertFalse("no ASCII_DEL while appending", sent.contains("\u007F"))
    }

    @Test
    fun livePty_resettingTheFieldAfterEachKeystrokeReproducesTheReportedBug() {
        // Documents *why* the Compose sink must keep its text: with a mirror that is cleared while the
        // field text stays behind, every new keystroke computes a delete for the characters it "lost".
        val step = TerminalInputController.computeLivePtyDelta("p", "pw", null, null, false, false)
        assertEquals("w", step.bytesToSend.toString(Charsets.UTF_8))
        val broken = TerminalInputController.computeLivePtyDelta("", "pw", null, null, false, false)
        // The whole word is re-sent against an empty mirror — which is what duplicated/erased characters.
        assertEquals("pw", broken.bytesToSend.toString(Charsets.UTF_8))
    }

    @Test
    fun livePty_mapsBackspaceAndUnicodeDeleteToSingleDelPerCodePoint() {
        val delAscii = TerminalInputController.computeLivePtyDelta("abc", "ab", null, null, false, false)
        assertArrayEquals(byteArrayOf(0x7F), delAscii.bytesToSend)
        assertEquals("ab", delAscii.nextCommittedText)

        // Replace trailing word with shorter word: deletes 2 code points, adds 1.
        val replace = TerminalInputController.computeLivePtyDelta("ls -la", "ls -h", null, null, false, false)
        assertArrayEquals(byteArrayOf(0x7F, 0x7F, 'h'.code.toByte()), replace.bytesToSend)
        assertEquals("ls -h", replace.nextCommittedText)

        // Bangla multi-byte code point deletion emits one DEL per code point.
        val delBn = TerminalInputController.computeLivePtyDelta("হলো", "হল", null, null, false, false)
        assertArrayEquals(byteArrayOf(0x7F), delBn.bytesToSend)

        // Emoji surrogate pair deletion emits one DEL (not two broken UTF-16 halves).
        val delEmoji = TerminalInputController.computeLivePtyDelta("a😀", "a", null, null, false, false)
        assertArrayEquals(byteArrayOf(0x7F), delEmoji.bytesToSend)
    }

    @Test
    fun livePty_defersBanglaImeCompositionUntilCommitted() {
        // User typing "ক" inside active composition span [5, 6): emit ZERO bytes yet.
        val composing = TerminalInputController.computeLivePtyDelta(
            previousCommitted = "echo ",
            fullText = "echo ক",
            compositionStart = 5,
            compositionEnd = 6,
            ctrlActive = false,
            altActive = false,
        )
        assertEquals(0, composing.bytesToSend.size)
        assertEquals("echo ", composing.nextCommittedText)
        assertEquals(
            "ক",
            TerminalInputController.viewportDraftOverlay(TerminalInputMode.LIVE_PTY, "echo ক", 5, 6),
        )

        // Once IME commits "কাজ", emit exact UTF-8 bytes once and clear overlay.
        val committed = TerminalInputController.computeLivePtyDelta(
            previousCommitted = composing.nextCommittedText,
            fullText = "echo কাজ",
            compositionStart = null,
            compositionEnd = null,
            ctrlActive = false,
            altActive = false,
        )
        assertArrayEquals("কাজ".toByteArray(Charsets.UTF_8), committed.bytesToSend)
        assertEquals("echo কাজ", committed.nextCommittedText)
        assertEquals(
            "",
            TerminalInputController.viewportDraftOverlay(TerminalInputMode.LIVE_PTY, "echo কাজ", null, null),
        )
    }

    @Test
    fun livePty_appliesAndConsumesStickyCtrlAndAltModifiers() {
        val ctrlC = TerminalInputController.computeLivePtyDelta("", "c", null, null, ctrlActive = true, altActive = false)
        assertArrayEquals(byteArrayOf(0x03), ctrlC.bytesToSend)
        assertTrue(ctrlC.consumedCtrl)
        assertFalse(ctrlC.consumedAlt)

        val altB = TerminalInputController.computeLivePtyDelta("", "b", null, null, ctrlActive = false, altActive = true)
        assertArrayEquals(byteArrayOf(0x1B, 'b'.code.toByte()), altB.bytesToSend)
        assertFalse(altB.consumedCtrl)
        assertTrue(altB.consumedAlt)
    }

    @Test
    fun lineMode_displaysFullDraftAndGuardsDuplicateEnterSubmit() {
        assertEquals(
            "echo কাজ",
            TerminalInputController.viewportDraftOverlay(TerminalInputMode.LINE_IME_SAFE, "echo কাজ", 5, 8),
        )
        assertEquals(" ", TerminalInputController.cursorSpacer(renderedLength = 10, cursorCol = 11))
        assertEquals("", TerminalInputController.cursorSpacer(renderedLength = 10, cursorCol = 10))

        val guard = TerminalInputController.SubmitDedupeGuard(minWindowMillis = 120L)
        assertTrue(guard.shouldAllow("ls", nowMillis = 1000L))
        assertFalse(guard.shouldAllow("ls", nowMillis = 1050L))
        assertFalse(guard.shouldAllow("", nowMillis = 1060L))
        assertTrue(guard.shouldAllow("ls", nowMillis = 1200L))
        assertTrue(guard.shouldAllow("pwd", nowMillis = 1210L))
    }
}
