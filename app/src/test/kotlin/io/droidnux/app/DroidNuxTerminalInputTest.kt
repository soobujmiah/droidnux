package io.droidnux.app

import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performImeAction
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import io.droidnux.app.ui.MainUiState
import io.droidnux.app.ui.screens.TerminalScreen
import io.droidnux.app.ui.theme.DroidNuxTheme
import io.droidnux.core.execution.EngineAvailability
import io.droidnux.core.execution.EngineTier
import io.droidnux.core.execution.ExecutionEngineDescriptor
import io.droidnux.core.execution.IsolationLevel
import io.droidnux.core.execution.ManagedSessionSnapshot
import io.droidnux.core.execution.ProcessState
import io.droidnux.core.model.ThemeMode
import io.droidnux.core.terminal.TerminalCellStyle
import io.droidnux.core.terminal.TerminalRenderedLine
import io.droidnux.core.terminal.TerminalStyledRun
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * The terminal follows Termux: there is no composer row, every keystroke goes to the PTY and the shell
 * echoes it into the transcript. These tests pin that contract — the 0.5.7-m4 build painted the draft
 * twice (viewport overlay + composer) and a recalled command could not be edited, which is what the
 * owner reported.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w412dp-h915dp", application = DroidNuxApplication::class)
class DroidNuxTerminalInputTest {

    @get:Rule
    val composeRule = createComposeRule()

    private fun fakeState() = MainUiState(
        executionEngines = listOf(
            ExecutionEngineDescriptor(
                id = "l0-bionic-sh",
                displayName = "Android Native Bionic Shell (L0)",
                tier = EngineTier.L0_BIONIC,
                isolationLevel = IsolationLevel.APP_SANDBOX_ONLY,
                availability = EngineAvailability.AVAILABLE,
                license = "Apache-2.0",
                sourceRef = "test",
                pinnedCommit = "builtin-m2x",
                detail = "fake test engine",
                limitations = "test",
            ),
        ),
        terminalSessions = listOf(
            ManagedSessionSnapshot(
                sessionId = "sess-1",
                title = "Shell 1",
                engineId = "l0-bionic-sh",
                isolationLevel = IsolationLevel.APP_SANDBOX_ONLY,
                state = ProcessState.RUNNING,
                pid = 1234,
                rows = 24,
                cols = 80,
                workingDirectory = "/tmp",
                startedAtEpochMillis = 1L,
                terminalText = "$ ",
                bufferRevision = 1L,
            ),
        ),
        activeTerminalSessionId = "sess-1",
    )

    private fun promptLines() = listOf(
        TerminalRenderedLine(
            runs = listOf(TerminalStyledRun("$", TerminalCellStyle.DEFAULT)),
            isCursorRow = true,
            cursorCol = 2,
        ),
    )

    private fun setContent(
        submitted: MutableList<String>,
        rawChunks: MutableList<String>,
    ) {
        composeRule.setContent {
            DroidNuxTheme(themeMode = ThemeMode.LIGHT, dynamicColor = false) {
                TerminalScreen(
                    state = fakeState(),
                    renderedLinesProvider = { promptLines() },
                    onStartSession = {},
                    onSelectSession = {},
                    onCloseSession = {},
                    onStopAll = {},
                    onSendCommand = { _, cmd -> submitted.add(cmd) },
                    onSendRaw = { _, bytes -> rawChunks.add(bytes.toString(Charsets.UTF_8)) },
                    onSendSignal = { _, _ -> },
                    onResize = { _, _ -> },
                    onClearBuffer = {},
                    onRefreshEnvironments = {},
                    onVerifyRootfs = {},
                    onRemoveRootfs = {},
                    onCopyText = {},
                )
            }
        }
    }

    @Test
    fun typingGoesStraightToThePtyAndIsEchoedOnlyOnce() {
        val submitted = mutableListOf<String>()
        val rawChunks = mutableListOf<String>()
        setContent(submitted, rawChunks)

        composeRule.onNodeWithTag("terminal_command_input").performTextInput("pwd")
        composeRule.waitForIdle()

        // Every character reached the shell exactly once …
        assertEquals("pwd", rawChunks.joinToString(""))
        // … and no erase bytes were injected (0.5.9-m4 regression: the second keystroke deleted the first).
        assertFalse("no DEL bytes expected", rawChunks.joinToString("").contains('\u007F'))
        assertTrue(submitted.isEmpty())

        composeRule.onNodeWithTag("terminal_command_input").performImeAction()
        composeRule.waitForIdle()
        // Enter is a single CR on the live PTY, never a second command submission.
        assertEquals("\r", rawChunks.last())
        assertTrue(submitted.isEmpty())
    }

    /**
     * The owner's report: "typing a second character erases the previous one". The hidden sink used to be
     * reset to empty after every keystroke, so the next diff saw a shorter field text than the mirror it
     * compared against and emitted ASCII_DEL. Typing character by character is the exact repro.
     */
    @Test
    fun typingCharacterByCharacterKeepsEverythingAlreadyTyped() {
        val submitted = mutableListOf<String>()
        val rawChunks = mutableListOf<String>()
        setContent(submitted, rawChunks)
        val field = composeRule.onNodeWithTag("terminal_command_input")

        listOf("l", "s", " ", "-", "l", "a").forEach { ch ->
            field.performTextInput(ch)
            composeRule.waitForIdle()
        }

        val stream = rawChunks.joinToString("")
        assertEquals("ls -la", stream)
        assertFalse("no erase bytes may be injected while typing", stream.contains('\u007F'))
        assertTrue(submitted.isEmpty())
    }

    @Test
    fun historyKeysAreReachableOnTouchAndSendEscapeSequences() {
        val submitted = mutableListOf<String>()
        val rawChunks = mutableListOf<String>()
        setContent(submitted, rawChunks)

        // E15: the two non-customizable "history up / history down" chips were removed from the key
        // bar because they led a row the owner could not reorder. Recall now goes through the normal
        // UP/DOWN keys, which send the same escape sequences and *are* user-orderable.
        composeRule.onNodeWithTag("terminal_key_UP").performScrollTo().performClick()
        composeRule.waitForIdle()
        assertEquals("\u001B[A", rawChunks.last())

        composeRule.onNodeWithTag("terminal_key_DOWN").performScrollTo().performClick()
        composeRule.waitForIdle()
        assertEquals("\u001B[B", rawChunks.last())
        assertTrue(submitted.isEmpty())
        assertTrue(
            "the fixed history chips must be gone from the bar",
            composeRule.onAllNodesWithTag("terminal_key_history_up").fetchSemanticsNodes().isEmpty(),
        )
    }

    @Test
    fun tabAndEscapeKeysSendTheirControlBytes() {
        val submitted = mutableListOf<String>()
        val rawChunks = mutableListOf<String>()
        setContent(submitted, rawChunks)

        // Tab/Esc are no longer hard-coded fixed chips (that duplicated the extra-key bar): they come from
        // the extra-key set itself, which is why the tags are the upper-case key ids.
        composeRule.onNodeWithTag("terminal_key_TAB").performScrollTo().performClick()
        composeRule.waitForIdle()
        assertEquals("\t", rawChunks.last())

        composeRule.onNodeWithTag("terminal_key_ESC").performScrollTo().performClick()
        composeRule.waitForIdle()
        assertEquals("\u001B", rawChunks.last())
    }
}
