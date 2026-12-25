package io.droidnux.app.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.InputChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SmallFloatingActionButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isCtrlPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.droidnux.app.R
import io.droidnux.app.ui.MainUiState
import io.droidnux.app.ui.components.DroidNuxCard
import io.droidnux.app.ui.components.InfoBanner
import io.droidnux.app.ui.components.KeyValueRow
import io.droidnux.core.execution.EngineAvailability
import io.droidnux.core.execution.ManagedSessionSnapshot
import io.droidnux.core.execution.ProcessSignal
import io.droidnux.core.execution.ProcessState
import io.droidnux.core.execution.PtyDimensions
import io.droidnux.core.terminal.TerminalCellStyle
import io.droidnux.core.terminal.TerminalExtraKeySpec
import io.droidnux.core.terminal.TerminalExtraKeys
import io.droidnux.core.terminal.TerminalInputController
import io.droidnux.core.terminal.TerminalInputMode
import io.droidnux.core.terminal.TerminalKeyKind
import io.droidnux.core.terminal.TerminalRenderedLine
import kotlinx.coroutines.delay

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TerminalScreen(
    state: MainUiState,
    renderedLinesProvider: (String) -> List<TerminalRenderedLine>,
    onStartSession: () -> Unit,
    onSelectSession: (String) -> Unit,
    onCloseSession: (String) -> Unit,
    onStopAll: () -> Unit,
    onSendCommand: (String, String) -> Unit,
    onSendRaw: (String, ByteArray) -> Unit,
    onSendSignal: (String, ProcessSignal) -> Unit,
    onResize: (String, PtyDimensions) -> Unit,
    onClearBuffer: (String) -> Unit,
    onRefreshEnvironments: () -> Unit,
    onVerifyRootfs: (String) -> Unit,
    onRemoveRootfs: (String) -> Unit,
    onCopyText: (String) -> Unit,
    onUpdateKeyLayout: (rowCount: Int, sizeLevel: Int, extraKeys: List<String>) -> Unit = { _, _, _ -> },
    modifier: Modifier = Modifier,
) {
    val activeSession = state.terminalSessions.firstOrNull { it.sessionId == state.activeTerminalSessionId }
        ?: state.terminalSessions.lastOrNull()
    var commandInput by remember(activeSession?.sessionId) { mutableStateOf(TextFieldValue("")) }
    var inputMode by remember { mutableStateOf(TerminalInputMode.LINE_IME_SAFE) }
    var committedLiveText by remember(activeSession?.sessionId, inputMode) { mutableStateOf("") }
    val submitGuard = remember(activeSession?.sessionId) { TerminalInputController.SubmitDedupeGuard() }
    var historyCursor by remember(activeSession?.sessionId) { mutableIntStateOf(-1) }
    var ctrlSticky by remember { mutableStateOf(false) }
    var altSticky by remember { mutableStateOf(false) }
    var showEnvDialog by remember { mutableStateOf(false) }
    var showStopAllConfirm by remember { mutableStateOf(false) }
    var showKeyConfigDialog by remember { mutableStateOf(false) }
    var lastAppliedDims by remember(activeSession?.sessionId) { mutableStateOf<PtyDimensions?>(null) }
    var pendingDims by remember(activeSession?.sessionId) { mutableStateOf<PtyDimensions?>(null) }
    // Touch support: tapping the terminal transcript focuses the composer and raises the IME, so the
    // whole viewport behaves like one input surface instead of a read-only log.
    val commandFocus = remember(activeSession?.sessionId) { FocusRequester() }
    val keyboardController = LocalSoftwareKeyboardController.current
    // requestFocus() throws when the composer is momentarily not attached (mode switch, session
    // teardown). Typing must never crash because of that, so every request goes through this helper.
    val focusComposer: () -> Unit = {
        runCatching { commandFocus.requestFocus() }
        keyboardController?.show()
    }

    // Debounce PTY resize during IME open/close animations to avoid per-frame SIGWINCH & full viewport rebuilds.
    LaunchedEffect(activeSession?.sessionId, pendingDims) {
        val targetId = activeSession?.sessionId ?: return@LaunchedEffect
        val targetDims = pendingDims ?: return@LaunchedEffect
        if (targetDims == lastAppliedDims) return@LaunchedEffect
        if (lastAppliedDims != null) {
            delay(120L)
        }
        lastAppliedDims = targetDims
        onResize(targetId, targetDims)
    }

    val clipboardManager = LocalClipboardManager.current
    val density = LocalDensity.current
    val listState = rememberLazyListState()
    val l0Engine = state.executionEngines.firstOrNull()
    val l0Available = l0Engine?.availability == EngineAvailability.AVAILABLE

    val renderedLines = if (activeSession != null) {
        remember(activeSession.sessionId, activeSession.bufferRevision) {
            renderedLinesProvider(activeSession.sessionId)
        }
    } else {
        emptyList()
    }

    LaunchedEffect(activeSession?.sessionId, activeSession?.bufferRevision) {
        if (renderedLines.isNotEmpty()) {
            listState.scrollToItem(renderedLines.lastIndex)
        }
    }

    val sendInputWithModifiers: (String) -> Unit = { raw ->
        if (activeSession != null && activeSession.state == ProcessState.RUNNING) {
            val payload = when {
                ctrlSticky && raw.length == 1 -> {
                    val ch = raw[0].uppercaseChar()
                    if (ch in '@'..'_') byteArrayOf((ch.code - 64).toByte()) else raw.toByteArray(Charsets.UTF_8)
                }
                altSticky -> byteArrayOf(TerminalInputController.ASCII_ESC) + raw.toByteArray(Charsets.UTF_8)
                else -> raw.toByteArray(Charsets.UTF_8)
            }
            ctrlSticky = false
            altSticky = false
            onSendRaw(activeSession.sessionId, payload)
        }
    }

    val submitCommand: () -> Unit = {
        if (activeSession != null && activeSession.state == ProcessState.RUNNING) {
            val now = android.os.SystemClock.elapsedRealtime()
            val text = commandInput.text
            if (submitGuard.shouldAllow(text, now)) {
                commandInput = TextFieldValue("")
                committedLiveText = ""
                historyCursor = -1
                if (inputMode == TerminalInputMode.LIVE_PTY) {
                    // Characters were already streamed live to PTY; send single CR only (zero duplicate command).
                    onSendRaw(activeSession.sessionId, byteArrayOf(TerminalInputController.ASCII_CR))
                } else if (ctrlSticky && text.length == 1) {
                    sendInputWithModifiers(text)
                } else {
                    onSendCommand(activeSession.sessionId, text)
                }
            }
        }
    }

    /**
     * History recall as a first-class action, so it works on touch as well as on a hardware keyboard.
     *
     * Line mode copies the previous command into the composer and focuses it, which is what makes the
     * recalled line *editable*. Live mode forwards ESC[A / ESC[B to the shell and resets the local
     * mirror, because keeping the old text there made every later keystroke a diff against a stale
     * string (the reported "recalled command cannot be edited" defect).
     */
    val historyUp: () -> Unit = {
        val session = activeSession
        if (session != null && session.state == ProcessState.RUNNING) {
            if (inputMode == TerminalInputMode.LIVE_PTY) {
                commandInput = TextFieldValue("")
                committedLiveText = ""
                onSendRaw(session.sessionId, "\u001B[A".toByteArray())
            } else {
                val hist = session.commandHistory
                if (hist.isNotEmpty()) {
                    val nextIdx = if (historyCursor < 0) hist.lastIndex else (historyCursor - 1).coerceAtLeast(0)
                    historyCursor = nextIdx
                    val picked = hist[nextIdx]
                    commandInput = TextFieldValue(picked, TextRange(picked.length))
                    focusComposer()
                }
            }
        }
    }
    val historyDown: () -> Unit = {
        val session = activeSession
        if (session != null && session.state == ProcessState.RUNNING) {
            if (inputMode == TerminalInputMode.LIVE_PTY) {
                commandInput = TextFieldValue("")
                committedLiveText = ""
                onSendRaw(session.sessionId, "\u001B[B".toByteArray())
            } else {
                val hist = session.commandHistory
                if (historyCursor >= 0) {
                    val nextIdx = historyCursor + 1
                    if (nextIdx >= hist.size) {
                        historyCursor = -1
                        commandInput = TextFieldValue("")
                    } else {
                        historyCursor = nextIdx
                        val picked = hist[nextIdx]
                        commandInput = TextFieldValue(picked, TextRange(picked.length))
                        focusComposer()
                    }
                }
            }
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        // Header row: title + environment info + stop-all
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = stringResource(R.string.terminal_title),
                    style = MaterialTheme.typography.titleLarge,
                )
                Text(
                    text = if (activeSession != null) {
                        "${activeSession.engineId} • ${activeSession.isolationLevel.name} • ${activeSession.rows}×${activeSession.cols}"
                    } else {
                        "L0 Bionic • APP_SANDBOX_ONLY • page ${state.ptyPageSizeBytes} B"
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(
                    onClick = {
                        onRefreshEnvironments()
                        showEnvDialog = true
                    },
                    modifier = Modifier.testTag("terminal_env_button"),
                ) {
                    Icon(Icons.Filled.Info, contentDescription = stringResource(R.string.terminal_env_button))
                }
                if (state.terminalSessions.any { it.state == ProcessState.RUNNING }) {
                    IconButton(onClick = { showStopAllConfirm = true }) {
                        Icon(Icons.Filled.Delete, contentDescription = stringResource(R.string.terminal_stop_all))
                    }
                }
                SmallFloatingActionButton(
                    onClick = onStartSession,
                    modifier = Modifier.testTag("terminal_new_session"),
                ) {
                    Icon(Icons.Filled.Add, contentDescription = stringResource(R.string.terminal_new_session))
                }
            }
        }

        // Session tabs strip
        if (state.terminalSessions.isNotEmpty()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                state.terminalSessions.forEach { session ->
                    InputChip(
                        selected = session.sessionId == activeSession?.sessionId,
                        onClick = { onSelectSession(session.sessionId) },
                        label = {
                            val tag = if (session.state == ProcessState.RUNNING) "●" else "○"
                            Text("$tag ${session.title}", maxLines = 1)
                        },
                        trailingIcon = {
                            IconButton(
                                onClick = { onCloseSession(session.sessionId) },
                                modifier = Modifier
                                    .height(20.dp)
                                    .width(20.dp),
                            ) {
                                Icon(
                                    Icons.Filled.Close,
                                    contentDescription = stringResource(R.string.terminal_close_session),
                                )
                            }
                        },
                    )
                }
            }
        }

        // Terminal viewport or honest empty/unavailable state
        if (activeSession == null) {
            DroidNuxCard(modifier = Modifier.fillMaxWidth()) {
                InfoBanner(
                    title = if (l0Available) {
                        stringResource(R.string.terminal_ready_title)
                    } else {
                        stringResource(R.string.terminal_unavailable_title)
                    },
                    body = l0Engine?.detail ?: stringResource(R.string.terminal_empty_body),
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = stringResource(R.string.terminal_sandbox_notice),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = onStartSession,
                        enabled = l0Available,
                    ) {
                        Icon(Icons.Filled.PlayArrow, contentDescription = null)
                        Spacer(Modifier.width(6.dp))
                        Text(stringResource(R.string.terminal_start_shell))
                    }
                    OutlinedButton(onClick = { showEnvDialog = true }) {
                        Text(stringResource(R.string.terminal_env_button))
                    }
                }
            }
            Spacer(Modifier.weight(1f))
        } else {
            val isRunning = activeSession.state == ProcessState.RUNNING
            var cursorBlinkOn by remember(activeSession.sessionId) { mutableStateOf(true) }
            LaunchedEffect(activeSession.sessionId, isRunning) {
                if (isRunning) {
                    cursorBlinkOn = true
                    while (true) {
                        delay(530L)
                        cursorBlinkOn = !cursorBlinkOn
                    }
                } else {
                    cursorBlinkOn = false
                }
            }
            if (!isRunning) {
                InfoBanner(
                    title = formatSessionStateTitle(activeSession),
                    body = activeSession.errorMessage ?: "cwd=${activeSession.workingDirectory}",
                    containerColor = MaterialTheme.colorScheme.errorContainer,
                    contentColor = MaterialTheme.colorScheme.onErrorContainer,
                    actionLabel = stringResource(R.string.terminal_new_session),
                    onAction = onStartSession,
                )
            }

            // ANSI-rendered dark terminal surface
            val viewportDesc = stringResource(R.string.terminal_viewport_desc)
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .semantics { contentDescription = viewportDesc }
                    .pointerInput(activeSession.sessionId) {
                        detectTapGestures(
                            onTap = { focusComposer() },
                        )
                    }
                    .onSizeChanged { size ->
                        if (size.width > 0 && size.height > 0) {
                            val charWidthPx = with(density) { 7.6.dp.toPx() }
                            val lineHeightPx = with(density) { 16.dp.toPx() }
                            val cols = (size.width / charWidthPx).toInt()
                                .coerceIn(PtyDimensions.MIN_COLS, PtyDimensions.MAX_COLS)
                            val rows = (size.height / lineHeightPx).toInt()
                                .coerceIn(PtyDimensions.MIN_ROWS, PtyDimensions.MAX_ROWS)
                            val nextDims = PtyDimensions(rows = rows, cols = cols)
                            if (nextDims != pendingDims) {
                                pendingDims = nextDims
                            }
                        }
                    },
                color = Color(0xFF0E1418),
                shape = RoundedCornerShape(10.dp),
            ) {
                SelectionContainer {
                    LazyColumn(
                        state = listState,
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(8.dp),
                    ) {
                        itemsIndexed(renderedLines, key = { idx, _ -> idx }) { _, line ->
                            Text(
                                // The draft is no longer painted over the cursor row: the composer is
                                // the single editable surface, so the text appears exactly once.
                                text = line.toAnnotatedString(
                                    draftOverlay = "",
                                    showCursor = cursorBlinkOn,
                                ),
                                fontFamily = FontFamily.Monospace,
                                fontSize = 12.sp,
                                lineHeight = 16.sp,
                                color = Color(0xFFE2E8F0),
                            )
                        }
                    }
                }
            }

            // Customizable extra-keys shortcut bar (persisted in AppSettings)
            val keyRowCount = state.settings.terminalKeyRowCount.coerceIn(1, 2)
            val keySizeLevel = state.settings.terminalKeySize.coerceIn(0, 2)
            val keyHeight = when (keySizeLevel) {
                0 -> 28.dp
                2 -> 42.dp
                else -> 34.dp
            }
            val keyFontSize = when (keySizeLevel) {
                0 -> 11.sp
                2 -> 14.sp
                else -> 12.sp
            }
            val activeExtraKeys = remember(state.settings.terminalExtraKeys) {
                TerminalExtraKeys.resolve(state.settings.terminalExtraKeys)
            }
            val onPressExtraKey: (TerminalExtraKeySpec) -> Unit = { spec ->
                when (spec.kind) {
                    TerminalKeyKind.MODIFIER_CTRL -> ctrlSticky = !ctrlSticky
                    TerminalKeyKind.MODIFIER_ALT -> altSticky = !altSticky
                    TerminalKeyKind.SIGNAL_INT -> {
                        commandInput = TextFieldValue("")
                        committedLiveText = ""
                        onSendSignal(activeSession.sessionId, ProcessSignal.SIGINT)
                    }
                    TerminalKeyKind.RAW_BYTES -> {
                        if (spec.id in CLEAR_DRAFT_KEY_IDS) {
                            commandInput = TextFieldValue("")
                            committedLiveText = ""
                        }
                        onSendRaw(activeSession.sessionId, spec.rawBytes)
                    }
                }
            }
            val splitIndex = if (keyRowCount == 2 && activeExtraKeys.size > 1) {
                (activeExtraKeys.size + 1) / 2
            } else {
                activeExtraKeys.size
            }
            val row1Keys = activeExtraKeys.take(splitIndex)
            val row2Keys = activeExtraKeys.drop(splitIndex)

            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                    verticalArrangement = Arrangement.spacedBy(5.dp),
                ) {
                    ExtraKeyChip(
                        label = stringResource(R.string.terminal_mode_line),
                        selected = inputMode == TerminalInputMode.LINE_IME_SAFE,
                        height = keyHeight,
                        fontSize = keyFontSize,
                        modifier = Modifier.testTag("terminal_mode_line"),
                        onClick = {
                            inputMode = TerminalInputMode.LINE_IME_SAFE
                            commandInput = TextFieldValue("")
                            committedLiveText = ""
                        },
                    )
                    ExtraKeyChip(
                        label = stringResource(R.string.terminal_mode_live),
                        selected = inputMode == TerminalInputMode.LIVE_PTY,
                        height = keyHeight,
                        fontSize = keyFontSize,
                        modifier = Modifier.testTag("terminal_mode_live"),
                        onClick = {
                            inputMode = TerminalInputMode.LIVE_PTY
                            commandInput = TextFieldValue("")
                            committedLiveText = ""
                        },
                    )
                    // Touch-reachable navigation: history recall, Tab and Esc were previously only
                    // available through a hardware keyboard.
                    ExtraKeyChip(
                        label = stringResource(R.string.terminal_key_history_up),
                        selected = false,
                        height = keyHeight,
                        fontSize = keyFontSize,
                        modifier = Modifier.testTag("terminal_history_up"),
                        onClick = { historyUp() },
                    )
                    ExtraKeyChip(
                        label = stringResource(R.string.terminal_key_history_down),
                        selected = false,
                        height = keyHeight,
                        fontSize = keyFontSize,
                        modifier = Modifier.testTag("terminal_history_down"),
                        onClick = { historyDown() },
                    )
                    ExtraKeyChip(
                        label = stringResource(R.string.terminal_key_tab),
                        selected = false,
                        height = keyHeight,
                        fontSize = keyFontSize,
                        modifier = Modifier.testTag("terminal_key_tab"),
                        onClick = { onSendRaw(activeSession.sessionId, byteArrayOf('\t'.code.toByte())) },
                    )
                    ExtraKeyChip(
                        label = stringResource(R.string.terminal_key_escape),
                        selected = false,
                        height = keyHeight,
                        fontSize = keyFontSize,
                        modifier = Modifier.testTag("terminal_key_escape"),
                        onClick = { onSendRaw(activeSession.sessionId, byteArrayOf(0x1B)) },
                    )
                    row1Keys.forEach { spec ->
                        val isModSelected = (spec.kind == TerminalKeyKind.MODIFIER_CTRL && ctrlSticky) ||
                            (spec.kind == TerminalKeyKind.MODIFIER_ALT && altSticky)
                        ExtraKeyChip(
                            label = spec.label,
                            selected = isModSelected,
                            height = keyHeight,
                            fontSize = keyFontSize,
                            onClick = { onPressExtraKey(spec) },
                        )
                    }
                    ExtraKeyChip(
                        label = stringResource(R.string.terminal_copy),
                        selected = false,
                        height = keyHeight,
                        fontSize = keyFontSize,
                        onClick = { onCopyText(activeSession.terminalText) },
                    )
                    ExtraKeyChip(
                        label = stringResource(R.string.terminal_paste),
                        selected = false,
                        height = keyHeight,
                        fontSize = keyFontSize,
                        onClick = {
                            val pasted = clipboardManager.getText()?.text.orEmpty()
                            if (pasted.isNotEmpty()) {
                                if (inputMode == TerminalInputMode.LIVE_PTY) {
                                    onSendRaw(activeSession.sessionId, pasted.toByteArray(Charsets.UTF_8))
                                } else {
                                    val nextText = commandInput.text + pasted.replace("\r\n", " ").replace('\n', ' ')
                                    commandInput = TextFieldValue(
                                        text = nextText,
                                        selection = TextRange(nextText.length),
                                    )
                                }
                            }
                        },
                    )
                    ExtraKeyChip(
                        label = stringResource(R.string.terminal_clear),
                        selected = false,
                        height = keyHeight,
                        fontSize = keyFontSize,
                        onClick = { onClearBuffer(activeSession.sessionId) },
                    )
                    ExtraKeyChip(
                        label = stringResource(R.string.terminal_keys_button),
                        selected = showKeyConfigDialog,
                        height = keyHeight,
                        fontSize = keyFontSize,
                        onClick = { showKeyConfigDialog = true },
                    )
                }

                if (row2Keys.isNotEmpty()) {
                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                        verticalArrangement = Arrangement.spacedBy(5.dp),
                    ) {
                        row2Keys.forEach { spec ->
                            val isModSelected = (spec.kind == TerminalKeyKind.MODIFIER_CTRL && ctrlSticky) ||
                                (spec.kind == TerminalKeyKind.MODIFIER_ALT && altSticky)
                            ExtraKeyChip(
                                label = spec.label,
                                selected = isModSelected,
                                height = keyHeight,
                                fontSize = keyFontSize,
                                onClick = { onPressExtraKey(spec) },
                            )
                        }
                    }
                }
            }

            // Command input with hardware key support & history navigation
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                OutlinedTextField(
                    value = commandInput,
                    onValueChange = { next ->
                        if (inputMode == TerminalInputMode.LIVE_PTY) {
                            val transition = TerminalInputController.computeLivePtyDelta(
                                previousCommitted = committedLiveText,
                                fullText = next.text,
                                compositionStart = next.composition?.start,
                                compositionEnd = next.composition?.end,
                                ctrlActive = ctrlSticky,
                                altActive = altSticky,
                            )
                            committedLiveText = transition.nextCommittedText
                            if (transition.consumedCtrl) ctrlSticky = false
                            if (transition.consumedAlt) altSticky = false
                            if (transition.bytesToSend.isNotEmpty()) {
                                onSendRaw(activeSession.sessionId, transition.bytesToSend)
                            }
                            commandInput = next
                        } else if ((ctrlSticky || altSticky) && next.text.length == commandInput.text.length + 1 && next.text.isNotEmpty()) {
                            val ch = next.text.last()
                            sendInputWithModifiers(ch.toString())
                        } else {
                            commandInput = next
                            // An edited line is no longer "the recalled entry", so the next Up starts
                            // again from the newest history item.
                            if (historyCursor >= 0) historyCursor = -1
                        }
                    },
                    enabled = isRunning,
                    singleLine = true,
                    prefix = {
                        Text(
                            text = "$ ",
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFF7DD3FC),
                        )
                    },
                    placeholder = {
                        Text(
                            stringResource(
                                if (inputMode == TerminalInputMode.LIVE_PTY) {
                                    R.string.terminal_input_hint_live
                                } else {
                                    R.string.terminal_input_hint
                                },
                            ),
                        )
                    },
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                    keyboardActions = KeyboardActions(onSend = { submitCommand() }),
                    modifier = Modifier
                        .weight(1f)
                        .focusRequester(commandFocus)
                        .testTag("terminal_command_input")
                        .onPreviewKeyEvent { event ->
                            if (event.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                            when {
                                event.isCtrlPressed && event.key == Key.C -> {
                                    commandInput = TextFieldValue("")
                                    committedLiveText = ""
                                    onSendSignal(activeSession.sessionId, ProcessSignal.SIGINT)
                                    true
                                }
                                event.isCtrlPressed && event.key == Key.D -> {
                                    commandInput = TextFieldValue("")
                                    committedLiveText = ""
                                    onSendRaw(activeSession.sessionId, byteArrayOf(0x04))
                                    true
                                }
                                event.isCtrlPressed && event.key == Key.L -> {
                                    commandInput = TextFieldValue("")
                                    committedLiveText = ""
                                    onSendRaw(activeSession.sessionId, byteArrayOf(0x0C))
                                    true
                                }
                                event.key == Key.Enter || event.key == Key.NumPadEnter -> {
                                    submitCommand()
                                    true
                                }
                                event.key == Key.Backspace && inputMode == TerminalInputMode.LIVE_PTY && commandInput.text.isEmpty() -> {
                                    onSendRaw(activeSession.sessionId, byteArrayOf(TerminalInputController.ASCII_DEL))
                                    true
                                }
                                event.key == Key.Escape -> {
                                    onSendRaw(activeSession.sessionId, byteArrayOf(0x1B))
                                    true
                                }
                                event.key == Key.Tab -> {
                                    onSendRaw(activeSession.sessionId, byteArrayOf('\t'.code.toByte()))
                                    true
                                }
                                event.key == Key.DirectionUp -> {
                                    historyUp()
                                    true
                                }
                                event.key == Key.DirectionDown -> {
                                    historyDown()
                                    true
                                }
                                else -> false
                            }
                        },
                )
                Button(
                    onClick = submitCommand,
                    enabled = isRunning,
                ) {
                    Text(stringResource(R.string.terminal_send))
                }
            }
        }
    }

    if (showEnvDialog) {
        AlertDialog(
            onDismissRequest = { showEnvDialog = false },
            title = { Text(stringResource(R.string.terminal_env_dialog_title)) },
            text = {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Text(
                        text = stringResource(R.string.terminal_engines_header),
                        style = MaterialTheme.typography.titleSmall,
                    )
                    state.executionEngines.forEach { engine ->
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(
                                    MaterialTheme.colorScheme.surfaceVariant,
                                    RoundedCornerShape(8.dp),
                                )
                                .padding(8.dp),
                            verticalArrangement = Arrangement.spacedBy(2.dp),
                        ) {
                            Text(engine.displayName, fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.bodySmall)
                            KeyValueRow("Status", engine.availability.name)
                            KeyValueRow("Tier / Isolation", "${engine.tier.name} / ${engine.isolationLevel.name}")
                            KeyValueRow("License / Ref", "${engine.license} (${engine.pinnedCommit})")
                            Text(engine.detail, style = MaterialTheme.typography.labelSmall)
                        }
                    }

                    HorizontalDivider()
                    Text(
                        text = "Rootfs Store (files/workspace/runtime/rootfs/)",
                        style = MaterialTheme.typography.titleSmall,
                    )
                    if (state.installedRootfs.isEmpty()) {
                        Text(
                            text = stringResource(R.string.terminal_rootfs_empty),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    } else {
                        state.installedRootfs.forEach { rootfs ->
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(MaterialTheme.colorScheme.surfaceVariant, RoundedCornerShape(8.dp))
                                    .padding(8.dp),
                            ) {
                                Text("${rootfs.name} (${rootfs.version})", fontWeight = FontWeight.SemiBold)
                                KeyValueRow("ABI / Status", "${rootfs.abi} / ${rootfs.status.name}")
                                KeyValueRow("SHA-256", rootfs.archiveSha256.take(16) + "…")
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    TextButton(onClick = { onVerifyRootfs(rootfs.id) }) {
                                        Icon(Icons.Filled.Refresh, contentDescription = null)
                                        Text("Verify")
                                    }
                                    TextButton(onClick = { onRemoveRootfs(rootfs.id) }) {
                                        Icon(Icons.Filled.Delete, contentDescription = null)
                                        Text(stringResource(R.string.action_delete))
                                    }
                                }
                            }
                        }
                    }
                    KeyValueRow("Package Manager", state.packageBackendName, monospaceValue = false)
                    KeyValueRow("Native Page Size", "${state.ptyPageSizeBytes} bytes")
                }
            },
            confirmButton = {
                TextButton(onClick = { showEnvDialog = false }) {
                    Text(stringResource(R.string.action_close))
                }
            },
        )
    }

    if (showStopAllConfirm) {
        AlertDialog(
            onDismissRequest = { showStopAllConfirm = false },
            title = { Text(stringResource(R.string.terminal_stop_all)) },
            text = { Text(stringResource(R.string.terminal_stop_all_body)) },
            confirmButton = {
                Button(
                    onClick = {
                        showStopAllConfirm = false
                        onStopAll()
                    },
                ) {
                    Text(stringResource(R.string.action_confirm))
                }
            },
            dismissButton = {
                TextButton(onClick = { showStopAllConfirm = false }) {
                    Text(stringResource(R.string.action_cancel))
                }
            },
        )
    }

    if (showKeyConfigDialog) {
        var draftRows by remember(state.settings.terminalKeyRowCount) {
            mutableIntStateOf(state.settings.terminalKeyRowCount.coerceIn(1, 2))
        }
        var draftSize by remember(state.settings.terminalKeySize) {
            mutableIntStateOf(state.settings.terminalKeySize.coerceIn(0, 2))
        }
        var draftKeys by remember(state.settings.terminalExtraKeys) {
            mutableStateOf(TerminalExtraKeys.resolve(state.settings.terminalExtraKeys).map { it.id })
        }

        AlertDialog(
            onDismissRequest = { showKeyConfigDialog = false },
            title = { Text(stringResource(R.string.terminal_keys_dialog_title)) },
            text = {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 420.dp)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = stringResource(R.string.terminal_keys_rows_label),
                        style = MaterialTheme.typography.labelLarge,
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(
                            selected = draftRows == 1,
                            onClick = { draftRows = 1 },
                            label = { Text(stringResource(R.string.terminal_keys_rows_1)) },
                        )
                        FilterChip(
                            selected = draftRows == 2,
                            onClick = { draftRows = 2 },
                            label = { Text(stringResource(R.string.terminal_keys_rows_2)) },
                        )
                    }

                    Text(
                        text = stringResource(R.string.terminal_keys_size_label),
                        style = MaterialTheme.typography.labelLarge,
                    )
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        FilterChip(
                            selected = draftSize == 0,
                            onClick = { draftSize = 0 },
                            label = { Text(stringResource(R.string.terminal_keys_size_compact)) },
                        )
                        FilterChip(
                            selected = draftSize == 1,
                            onClick = { draftSize = 1 },
                            label = { Text(stringResource(R.string.terminal_keys_size_medium)) },
                        )
                        FilterChip(
                            selected = draftSize == 2,
                            onClick = { draftSize = 2 },
                            label = { Text(stringResource(R.string.terminal_keys_size_large)) },
                        )
                    }

                    Text(
                        text = stringResource(R.string.terminal_keys_select_label),
                        style = MaterialTheme.typography.labelLarge,
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        TerminalExtraKeys.catalog.forEach { spec ->
                            val isIncluded = spec.id in draftKeys
                            FilterChip(
                                selected = isIncluded,
                                onClick = {
                                    draftKeys = if (isIncluded) {
                                        if (draftKeys.size > 1) draftKeys.filterNot { it == spec.id } else draftKeys
                                    } else {
                                        draftKeys + spec.id
                                    }
                                },
                                label = { Text(spec.label, fontFamily = FontFamily.Monospace) },
                            )
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onUpdateKeyLayout(draftRows, draftSize, draftKeys)
                        showKeyConfigDialog = false
                    },
                ) {
                    Text(stringResource(R.string.terminal_keys_save))
                }
            },
            dismissButton = {
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    TextButton(
                        onClick = {
                            draftRows = 1
                            draftSize = 1
                            draftKeys = TerminalExtraKeys.DEFAULT_KEY_IDS
                        },
                    ) {
                        Text(stringResource(R.string.terminal_keys_reset))
                    }
                    TextButton(onClick = { showKeyConfigDialog = false }) {
                        Text(stringResource(R.string.action_cancel))
                    }
                }
            },
        )
    }
}

private val CLEAR_DRAFT_KEY_IDS = setOf("CTRL_C", "CTRL_D", "CTRL_L", "CTRL_U", "CTRL_Z")

@Composable
private fun ExtraKeyChip(
    label: String,
    selected: Boolean,
    height: Dp,
    fontSize: TextUnit,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(7.dp),
        color = if (selected) {
            MaterialTheme.colorScheme.primaryContainer
        } else {
            MaterialTheme.colorScheme.surfaceContainerHigh
        },
        contentColor = if (selected) {
            MaterialTheme.colorScheme.onPrimaryContainer
        } else {
            MaterialTheme.colorScheme.onSurface
        },
        border = BorderStroke(
            width = 1.dp,
            color = if (selected) {
                MaterialTheme.colorScheme.primary
            } else {
                MaterialTheme.colorScheme.outlineVariant
            },
        ),
        modifier = modifier.height(height),
    ) {
        Box(
            modifier = Modifier.padding(horizontal = 9.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = label,
                fontSize = fontSize,
                fontFamily = FontFamily.Monospace,
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                maxLines = 1,
            )
        }
    }
}

private fun formatSessionStateTitle(session: ManagedSessionSnapshot): String = when (session.state) {
    ProcessState.EXITED -> "Exited with code ${session.exitCode ?: 0}"
    ProcessState.TERMINATED_BY_SIGNAL -> "Terminated by signal ${session.signal ?: "?"}"
    ProcessState.TIMED_OUT -> "Session timed out"
    ProcessState.TERMINATED_BY_LIFECYCLE -> "Stopped by lifecycle cleanup"
    ProcessState.FAILED -> "Session failed"
    else -> session.state.name
}

private fun TerminalRenderedLine.toAnnotatedString(
    draftOverlay: String = "",
    showCursor: Boolean = true,
): AnnotatedString = buildAnnotatedString {
    var renderedLen = 0
    runs.forEach { run ->
        val fg = resolveAnsiColor(run.style.fgColor, defaultColor = Color(0xFFE2E8F0))
        val bg = resolveAnsiColor(run.style.bgColor, defaultColor = Color.Transparent)
        val effFg = if (run.style.reverse) Color(0xFF0E1418) else fg
        val effBg = if (run.style.reverse) fg else bg
        pushStyle(
            SpanStyle(
                color = effFg,
                background = effBg,
                fontWeight = if (run.style.bold) FontWeight.Bold else FontWeight.Normal,
                textDecoration = if (run.style.underline) TextDecoration.Underline else TextDecoration.None,
            ),
        )
        append(run.text)
        renderedLen += run.text.length
        pop()
    }
    if (isCursorRow) {
        if (draftOverlay.isNotEmpty()) {
            val spacer = TerminalInputController.cursorSpacer(renderedLen, cursorCol)
            if (spacer.isNotEmpty()) {
                append(spacer)
            }
            // Live inline draft shown right at the shell cursor (TERM-01).
            // Cleared atomically when Enter submits to PTY so zero double echo occurs.
            pushStyle(
                SpanStyle(
                    color = Color(0xFF7DD3FC),
                    textDecoration = TextDecoration.Underline,
                ),
            )
            append(draftOverlay)
            pop()
        }
        pushStyle(
            if (showCursor) {
                SpanStyle(color = Color(0xFF0E1418), background = Color(0xFF7DD3FC))
            } else {
                SpanStyle(color = Color.Transparent, background = Color.Transparent)
            },
        )
        append(" ")
        pop()
    }
}

private val ANSI_16_COLORS = listOf(
    Color(0xFF1E293B), Color(0xFFEF4444), Color(0xFF22C55E), Color(0xFFEAB308),
    Color(0xFF3B82F6), Color(0xFFA855F7), Color(0xFF06B6D4), Color(0xFFCBD5E1),
    Color(0xFF64748B), Color(0xFFF87171), Color(0xFF4ADE80), Color(0xFFFDE047),
    Color(0xFF60A5FA), Color(0xFFC084FC), Color(0xFF22D3EE), Color(0xFFF8FAFC),
)

private fun resolveAnsiColor(code: Int, defaultColor: Color): Color {
    if (code == TerminalCellStyle.DEFAULT_COLOR || code < 0) return defaultColor
    if (code in 0..15) return ANSI_16_COLORS[code]
    if (code in 16..231) {
        val idx = code - 16
        val r = (idx / 36) * 51
        val g = ((idx / 6) % 6) * 51
        val b = (idx % 6) * 51
        return Color(r, g, b)
    }
    if (code in 232..255) {
        val gray = 8 + (code - 232) * 10
        return Color(gray, gray, gray)
    }
    return defaultColor
}
