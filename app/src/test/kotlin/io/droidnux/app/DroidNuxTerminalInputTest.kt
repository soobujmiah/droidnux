package io.droidnux.app

import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performImeAction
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
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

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

    private fun fakeStateWithHistory() = fakeState().copy(
        terminalSessions = fakeState().terminalSessions.map { it.copy(commandHistory = listOf("echo hi")) },
    )

    private fun promptLines() = listOf(
        TerminalRenderedLine(
            runs = listOf(TerminalStyledRun("$", TerminalCellStyle.DEFAULT)),
            isCursorRow = true,
            cursorCol = 2,
        ),
    )

    @Test
    fun lineMode_keepsTheDraftInOneEditableSurfaceAndSubmitsOnce() {
        val submitted = mutableListOf<String>()
        val rawChunks = mutableListOf<String>()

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

        composeRule.onNodeWithTag("terminal_command_input").performTextInput("pwd")
        composeRule.waitForIdle()

        // 0.5.8-m4: the composer is the *only* editable surface. The draft used to be painted a second
        // time over the viewport cursor row, which is what made recalled commands uneditable and made
        // the same text appear twice; that overlay is gone, so "pwd" exists in exactly one node.
        composeRule.onNodeWithTag("terminal_command_input").assertTextContains("pwd")
        composeRule.onAllNodesWithText("pwd", substring = true).assertCountEquals(1)
        assertTrue(submitted.isEmpty())
        assertTrue(rawChunks.isEmpty())

        composeRule.onNodeWithTag("terminal_command_input").performImeAction()
        composeRule.waitForIdle()
        assertEquals(listOf("pwd"), submitted)
    }

    @Test
    fun lineMode_historyRecallFillsTheComposerAndStaysEditable() {
        val submitted = mutableListOf<String>()
        composeRule.setContent {
            DroidNuxTheme(themeMode = ThemeMode.LIGHT, dynamicColor = false) {
                TerminalScreen(
                    state = fakeStateWithHistory(),
                    renderedLinesProvider = { promptLines() },
                    onStartSession = {},
                    onSelectSession = {},
                    onCloseSession = {},
                    onStopAll = {},
                    onSendCommand = { _, cmd -> submitted.add(cmd) },
                    onSendRaw = { _, _ -> },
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

        composeRule.onNodeWithTag("terminal_history_up").performClick()
        composeRule.waitForIdle()

        // The recalled line lands in the editable composer, not in a read-only viewport copy.
        composeRule.onNodeWithTag("terminal_command_input").assertTextContains("echo hi")
        composeRule.onAllNodesWithText("echo hi", substring = true).assertCountEquals(1)

        // It is editable: appending text edits the recalled command, and Enter submits the edit.
        composeRule.onNodeWithTag("terminal_command_input").performTextInput(" there")
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("terminal_command_input").assertTextContains("echo hi there")
        composeRule.onNodeWithTag("terminal_command_input").performImeAction()
        composeRule.waitForIdle()
        assertEquals(listOf("echo hi there"), submitted)
    }

    @Test
    fun livePtyMode_streamsBytesDirectlyAndSendsOnlyCrOnEnter() {
        val submitted = mutableListOf<String>()
        val rawChunks = mutableListOf<String>()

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

        composeRule.onNodeWithTag("terminal_mode_live").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("terminal_command_input").performTextInput("ls")
        composeRule.waitForIdle()

        assertEquals("ls", rawChunks.joinToString(""))
        assertTrue(submitted.isEmpty())

        composeRule.onNodeWithTag("terminal_command_input").performImeAction()
        composeRule.waitForIdle()
        // Enter must emit single CR only (zero duplicate command submission).
        assertEquals("\r", rawChunks.last())
        assertTrue(submitted.isEmpty())
    }
}
