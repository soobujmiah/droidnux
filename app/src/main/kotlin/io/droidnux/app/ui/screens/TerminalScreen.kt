package io.droidnux.app.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.gestures.scrollBy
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
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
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
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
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
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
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
import androidx.compose.ui.zIndex
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.droidnux.app.R
import io.droidnux.app.ui.MainUiState
import io.droidnux.app.ui.components.DroidNuxCard
import io.droidnux.app.ui.components.InfoBanner
import io.droidnux.app.ui.components.KeyValueRow
import io.droidnux.app.ui.components.ResponsiveActionRow
import io.droidnux.app.ui.components.SubsystemHeader
import io.droidnux.app.ui.components.XenoOperationRibbon
import io.droidnux.app.ui.theme.DroidNuxDesignTokens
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
import io.droidnux.core.terminal.TerminalZoom
import kotlinx.coroutines.delay
import kotlin.math.abs
import kotlin.math.roundToInt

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
    onUpdateKeyLayout: (rowCount: Int, sizeLevel: Int, extraKeys: List<String>, customKeys: List<io.droidnux.core.terminal.TerminalCustomKey>) -> Unit = { _, _, _, _ -> },
    onRenameSession: (String, String) -> Unit = { _, _ -> },
    onMoveSession: (String, Int) -> Unit = { _, _ -> },
    onReorderSession: (String, Int) -> Unit = { _, _ -> },
    onToggleSessionLock: (String) -> Unit = { _ -> },
    modifier: Modifier = Modifier,
) {
    val activeSession = state.terminalSessions.firstOrNull { it.sessionId == state.activeTerminalSessionId }
        ?: state.terminalSessions.lastOrNull()
    var commandInput by remember(activeSession?.sessionId) { mutableStateOf(TextFieldValue("")) }
    // Termux semantics (owner request 0.5.9-m4): every keystroke goes straight to the shell, which echoes
    // it into the transcript. The old "Line (IME-safe)" mode buffered the line in a composer row that
    // no longer exists, so it is gone rather than left reachable.
    val inputMode = TerminalInputMode.LIVE_PTY
    var committedLiveText by remember(activeSession?.sessionId, inputMode) { mutableStateOf("") }
    var ctrlSticky by remember { mutableStateOf(false) }
    var altSticky by remember { mutableStateOf(false) }
    var showEnvDialog by remember { mutableStateOf(false) }
    var showStopAllConfirm by remember { mutableStateOf(false) }
    var showKeyConfigDialog by remember { mutableStateOf(false) }
    // Tabs are renamable and reorderable (owner request): "Shell 3" says nothing once four shells are open.
    var renameTarget by remember { mutableStateOf<ManagedSessionSnapshot?>(null) }
    var renameDraft by remember { mutableStateOf("") }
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
            // Same pin-to-bottom rule as the chat transcript: putting the last line at the *top* of the
            // viewport hid the live prompt/output under the key bar and the keyboard.
            listState.scrollBy(1_000_000f)
        }
    }

    /**
     * History recall, Termux-style: the arrow keys are forwarded to the shell, which owns the history and
     * echoes the recalled line into the transcript where it can be edited character by character.
     * (The 0.5.7-m4 build copied the entry into an app-side buffer instead, and every later keystroke
     * became a diff against that stale string — the "cannot edit the recalled command" defect.)
     */
    val historyUp: () -> Unit = {
        val session = activeSession
        if (session != null && session.state == ProcessState.RUNNING) {
            commandInput = TextFieldValue("")
            committedLiveText = ""
            onSendRaw(session.sessionId, "\u001B[A".toByteArray())
        }
    }
    val historyDown: () -> Unit = {
        val session = activeSession
        if (session != null && session.state == ProcessState.RUNNING) {
            commandInput = TextFieldValue("")
            committedLiveText = ""
            onSendRaw(session.sessionId, "\u001B[B".toByteArray())
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .imePadding()
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        SubsystemHeader(
            title = stringResource(R.string.terminal_title),
            subtitle = if (activeSession != null) {
                stringResource(
                    R.string.terminal_subtitle_active,
                    activeSession.engineId,
                    activeSession.isolationLevel.name,
                    activeSession.rows,
                    activeSession.cols,
                )
            } else {
                stringResource(R.string.terminal_subtitle_idle, state.ptyPageSizeBytes)
            },
        )
        XenoOperationRibbon(state = state)
        ResponsiveActionRow(
            modifier = Modifier.fillMaxWidth(),
            spacing = 4.dp,
        ) {
            IconButton(
                onClick = { showKeyConfigDialog = true },
                modifier = Modifier.testTag("terminal_keys_button"),
            ) {
                Icon(Icons.Filled.Settings, contentDescription = stringResource(R.string.terminal_keys_button))
            }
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

        // Session tabs strip.
        //
        // Owner's E15 rules for this row:
        //  * no `⋮` button anywhere - the options appear on a long press (hold, then release);
        //  * press-and-hold and *drag* reorders the tab left/right;
        //  * the slot the `⋮` used to occupy is now the lock button, and a locked tab survives Close All.
        // One pointer handler serves both gestures: a long press that ends without movement opens the
        // options, a long press that moves becomes a drag, and a plain tap selects the tab.
        if (state.terminalSessions.isNotEmpty()) {
            // E27: chips are 156dp unlocked / 132dp locked (name+lock) + 6dp spacing; the drag
            // pitch stays a nominal 162dp — single-step reorders stay accurate either way.
            val tabSlotPx = with(density) { 162.dp.toPx() }
            val lastIndex = state.terminalSessions.lastIndex
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                state.terminalSessions.forEachIndexed { index, session ->
                    var menuOpen by remember(session.sessionId, session.title) { mutableStateOf(false) }
                    var dragOffsetPx by remember(session.sessionId) { mutableStateOf(0f) }
                    Box {
                        Surface(
                            color = if (session.sessionId == activeSession?.sessionId) {
                                MaterialTheme.colorScheme.secondaryContainer
                            } else {
                                MaterialTheme.colorScheme.surfaceVariant
                            },
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier
                                .testTag("terminal_tab_${session.sessionId}")
                                .graphicsLayer { translationX = dragOffsetPx }
                                .pointerInput(session.sessionId) {
                                    detectTapGestures(onTap = { onSelectSession(session.sessionId) })
                                }
                                .pointerInput(session.sessionId, index, lastIndex) {
                                    var dragged = false
                                    detectDragGesturesAfterLongPress(
                                        onDragStart = {
                                            dragged = false
                                            dragOffsetPx = 0f
                                        },
                                        onDrag = { change, amount ->
                                            change.consume()
                                            dragOffsetPx += amount.x
                                            if (abs(dragOffsetPx) > 16f) dragged = true
                                        },
                                        onDragEnd = {
                                            val shift = (dragOffsetPx / tabSlotPx).roundToInt()
                                            dragOffsetPx = 0f
                                            if (dragged && shift != 0) {
                                                onReorderSession(
                                                    session.sessionId,
                                                    (index + shift).coerceIn(0, lastIndex),
                                                )
                                            } else if (!dragged) {
                                                // Long press, then release: show the tab options.
                                                menuOpen = true
                                            }
                                        },
                                        onDragCancel = { dragOffsetPx = 0f },
                                    )
                                },
                        ) {
                            Row(
                                modifier = Modifier.padding(start = 10.dp, top = 2.dp, bottom = 2.dp, end = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                val tag = if (session.state == ProcessState.RUNNING) "●" else "○"
                                Text(
                                    text = "$tag ${session.title}",
                                    maxLines = 1,
                                    style = MaterialTheme.typography.labelLarge,
                                    // E23: the name owns a FIXED 96dp slot (ellipsized when long).
                                    // Before, it sized intrinsically up to 120dp, so locking a tab
                                    // (close button leaves) let the name stretch the chip and the
                                    // lock state visibly reshaped the tab. Name first, lock button
                                    // right after it, same geometry in both states.
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.width(96.dp),
                                )
                                // E17: ONE lock button that visibly transforms in place. Locked =
                                // filled primary disc with a white lock; unlocked = dim lock on a
                                // transparent disc. (material-icons-core has no LockOpen, and the old
                                // tint-only change plus a second 🔒 in the title read as a new button.)
                                IconButton(
                                    onClick = { onToggleSessionLock(session.sessionId) },
                                    modifier = Modifier
                                        .height(24.dp)
                                        .width(24.dp)
                                        .testTag("terminal_tab_lock_${session.sessionId}")
                                        .background(
                                            color = if (session.locked) {
                                                MaterialTheme.colorScheme.primary
                                            } else {
                                                Color.Transparent
                                            },
                                            shape = CircleShape,
                                        ),
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Lock,
                                        contentDescription = if (session.locked) {
                                            stringResource(R.string.terminal_tab_unlock)
                                        } else {
                                            stringResource(R.string.terminal_tab_lock)
                                        },
                                        tint = if (session.locked) {
                                            MaterialTheme.colorScheme.onPrimary
                                        } else {
                                            MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f)
                                        },
                                        modifier = Modifier.height(16.dp).width(16.dp),
                                    )
                                }
                                // E17: a locked tab has no close button at all — closing is only
                                // possible after unlocking (the ViewModel refuses too).
                                // E27 (owner): the locked chip ENDS at the filled lock disc — no
                                // reserved empty slot trailing it. Unlocked chips carry close
                                // right after the lock, so both states end cleanly at an edge.
                                if (!session.locked) {
                                    IconButton(
                                        onClick = { onCloseSession(session.sessionId) },
                                        modifier = Modifier
                                            .height(24.dp)
                                            .width(24.dp)
                                            .testTag("terminal_tab_close_${session.sessionId}"),
                                    ) {
                                        Icon(
                                            Icons.Filled.Close,
                                            contentDescription = stringResource(R.string.terminal_close_session),
                                            modifier = Modifier.height(16.dp).width(16.dp),
                                        )
                                    }
                                }
                            }
                        }
                        DropdownMenu(
                            expanded = menuOpen,
                            onDismissRequest = { menuOpen = false },
                        ) {
                            DropdownMenuItem(
                                text = { Text(stringResource(R.string.terminal_tab_rename)) },
                                onClick = {
                                    menuOpen = false
                                    renameTarget = session
                                    renameDraft = session.title
                                },
                            )
                            DropdownMenuItem(
                                text = { Text(stringResource(R.string.terminal_tab_move_left)) },
                                enabled = index > 0,
                                onClick = {
                                    menuOpen = false
                                    onMoveSession(session.sessionId, -1)
                                },
                            )
                            DropdownMenuItem(
                                text = { Text(stringResource(R.string.terminal_tab_move_right)) },
                                enabled = index < lastIndex,
                                onClick = {
                                    menuOpen = false
                                    onMoveSession(session.sessionId, 1)
                                },
                            )
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        if (session.locked) {
                                            stringResource(R.string.terminal_tab_unlock)
                                        } else {
                                            stringResource(R.string.terminal_tab_lock)
                                        },
                                    )
                                },
                                onClick = {
                                    menuOpen = false
                                    onToggleSessionLock(session.sessionId)
                                },
                            )
                            if (!session.locked) {
                                DropdownMenuItem(
                                    text = { Text(stringResource(R.string.terminal_close_session)) },
                                    onClick = {
                                        menuOpen = false
                                        onCloseSession(session.sessionId)
                                    },
                                )
                            }
                        }
                    }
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

            // ANSI-rendered dark terminal surface.
            //
            // Owner request (E15): pinch to zoom the log. The zoom scales the text *and* the column/row
            // maths, so the PTY is resized to what is actually visible instead of the glyphs overflowing
            // a grid that pretends nothing changed. Double-tap resets to 100%.
            var viewportZoom by remember(activeSession.sessionId) { mutableStateOf(TerminalZoom.DEFAULT) }
            var viewportSize by remember(activeSession.sessionId) { mutableStateOf(IntSize.Zero) }
            LaunchedEffect(viewportZoom, viewportSize, activeSession.sessionId) {
                if (viewportSize.width > 0 && viewportSize.height > 0) {
                    val charWidthPx = with(density) { (7.6.dp * viewportZoom).toPx() }
                    val lineHeightPx = with(density) { (16.dp * viewportZoom).toPx() }
                    val cols = (viewportSize.width / charWidthPx).toInt()
                        .coerceIn(PtyDimensions.MIN_COLS, PtyDimensions.MAX_COLS)
                    val rows = (viewportSize.height / lineHeightPx).toInt()
                        .coerceIn(PtyDimensions.MIN_ROWS, PtyDimensions.MAX_ROWS)
                    val nextDims = PtyDimensions(rows = rows, cols = cols)
                    if (nextDims != pendingDims) {
                        pendingDims = nextDims
                    }
                }
            }
            val viewportDesc = stringResource(R.string.terminal_viewport_desc)
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .semantics { contentDescription = viewportDesc }
                    .pointerInput(activeSession.sessionId) {
                        detectTapGestures(
                            onTap = { focusComposer() },
                            onDoubleTap = { viewportZoom = TerminalZoom.DEFAULT },
                        )
                    }
                    .pointerInput(activeSession.sessionId, viewportZoom) {
                        detectTransformGestures { _, _, zoomChange, _ ->
                            viewportZoom = TerminalZoom.apply(viewportZoom, zoomChange)
                        }
                    }
                    .onSizeChanged { size -> viewportSize = size }
                    .testTag("terminal_execution_chamber"),
                color = DroidNuxDesignTokens.Obsidian,
                shape = RoundedCornerShape(
                    topStart = 20.dp,
                    topEnd = 6.dp,
                    bottomStart = 6.dp,
                    bottomEnd = 20.dp,
                ),
                border = BorderStroke(
                    DroidNuxDesignTokens.Xeno.TraceWidth,
                    MaterialTheme.colorScheme.primary.copy(alpha = 0.35f),
                ),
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
                                fontSize = (12f * viewportZoom).sp,
                                lineHeight = (16f * viewportZoom).sp,
                                color = Color(0xFFE2E8F0),
                            )
                        }
                    }
                }
            }

            // Customizable extra-keys shortcut bar (persisted in AppSettings)
            val keyRowCount = state.settings.terminalKeyRowCount.coerceIn(1, 3)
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
            val activeExtraKeys = remember(state.settings.terminalExtraKeys, state.settings.terminalCustomKeys) {
                TerminalExtraKeys.resolve(state.settings.terminalExtraKeys, state.settings.terminalCustomKeys)
            }
            // E28: the last tapped key stays lit briefly (plus its live pressed state inside
            // the chip), so the user can SEe which button was pressed — owner E27 report said
            // the armed-modifier fill alone was not enough feedback for momentary keys.
            var pressedChipId by remember { mutableStateOf<String?>(null) }
            LaunchedEffect(pressedChipId) {
                if (pressedChipId != null) {
                    kotlinx.coroutines.delay(700L)
                    pressedChipId = null
                }
            }
            val onPressExtraKey: (TerminalExtraKeySpec) -> Unit = { spec ->
                pressedChipId = spec.id
                when (spec.kind) {
                    TerminalKeyKind.MODIFIER_CTRL -> ctrlSticky = !ctrlSticky
                    TerminalKeyKind.MODIFIER_ALT -> altSticky = !altSticky
                    TerminalKeyKind.SIGNAL_INT -> {
                        commandInput = TextFieldValue("")
                        committedLiveText = ""
                        onSendSignal(activeSession.sessionId, ProcessSignal.SIGINT)
                    }
                    TerminalKeyKind.RAW_BYTES -> {
                        // Custom buttons also clear the uncommitted draft: their payload usually
                        // includes its own newline/controls, and appending it to half-typed text
                        // would garble the command line.
                        if (spec.id in CLEAR_DRAFT_KEY_IDS || spec.id.startsWith("CUSTOM_")) {
                            commandInput = TextFieldValue("")
                            committedLiveText = ""
                        }
                        onSendRaw(activeSession.sessionId, spec.rawBytes)
                    }
                }
            }
            // Key rows: TWO lines by default (E28 owner layout), 1 or 3 from the Keys dialog.
            // Rows keep the one-line chip size and scroll sideways, so the first screen of each
            // row shows the owner's arrangement (see TerminalExtraKeys.DEFAULT_KEY_IDS).
            data class TerminalChip(val id: String, val label: String, val action: () -> Unit)

            // E15 bar composition, per the owner's list:
            //  * the user's own keys come FIRST, in the order they set in the Keys dialog
            //    (default ESC, CTRL, ALT, TAB, arrows + Home/End/PgUp/PgDn/Ins/Del, then the rest);
            //  * the buttons the owner cannot reorder are NOT allowed to lead the row any more - the
            //    "history up / history down" chips that used to sit at the head are gone (the ↑ and ↓
            //    keys do the same thing and they *are* editable);
            //  * Copy / Paste / Clear stay, but at the tail, because making them customizable is still
            //    an open decision with the owner.
            val utilityChips = listOf(
                TerminalChip("copy", stringResource(R.string.terminal_copy)) {
                    pressedChipId = "copy"
                    onCopyText(activeSession.terminalText)
                },
                TerminalChip("paste", stringResource(R.string.terminal_paste)) {
                    pressedChipId = "paste"
                    val pasted = clipboardManager.getText()?.text.orEmpty()
                    if (pasted.isNotEmpty()) {
                        onSendRaw(activeSession.sessionId, pasted.toByteArray(Charsets.UTF_8))
                    }
                },
                TerminalChip("clear", stringResource(R.string.terminal_clear)) {
                    pressedChipId = "clear"
                    onClearBuffer(activeSession.sessionId)
                },
            )
            val chips = activeExtraKeys.map { spec ->
                TerminalChip(spec.id, spec.label) { onPressExtraKey(spec) }
            } + utilityChips
            val rowsToDraw = keyRowCount.coerceIn(1, 3)

            Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                if (rowsToDraw <= 1) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        chips.forEach { chip ->
                            ExtraKeyChip(
                                label = chip.label,
                                // E19/E24/E28: sticky Ctrl/Alt look held (solid primary fill),
                                // and the just-pressed key flashes the same fill for ~0.7s so
                                // momentary keys (arrows, ^C, symbols) visibly register too.
                                selected = (chip.id == "CTRL" && ctrlSticky) ||
                                    (chip.id == "ALT" && altSticky) ||
                                    chip.id == pressedChipId,
                                height = keyHeight,
                                fontSize = keyFontSize,
                                modifier = Modifier
                                    .widthIn(min = 40.dp)
                                    .testTag("terminal_key_${chip.id}"),
                                onClick = chip.action,
                            )
                        }
                    }
                } else {
                    // E27 (owner): every row keeps the ONE-line chip size (min 40dp wide,
                    // horizontally scrollable) instead of weight-squeezing all keys onto
                    // the screen. Each line therefore shows the same comfortable ~10
                    // buttons as the single-line bar; longer rows scroll sideways.
                    val perRow = (chips.size + rowsToDraw - 1) / rowsToDraw
                    chips.chunked(perRow).forEach { rowChips ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            rowChips.forEach { chip ->
                                ExtraKeyChip(
                                    label = chip.label,
                                    selected = (chip.id == "CTRL" && ctrlSticky) ||
                                        (chip.id == "ALT" && altSticky) ||
                                        chip.id == pressedChipId,
                                    height = keyHeight,
                                    fontSize = keyFontSize,
                                    modifier = Modifier
                                        .widthIn(min = 40.dp)
                                        .testTag("terminal_key_${chip.id}"),
                                    onClick = chip.action,
                                )
                            }
                        }
                    }
                }
            }

            // Termux-style input: there is no composer row. A zero-height text field stays focused and
            // forwards every keystroke to the PTY, so the shell echoes the characters inside the
            // transcript — the user types where the log is, not in a separate box.
            BasicTextField(
                value = commandInput,
                onValueChange = { next ->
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
                    // The mirror must stay in sync with what the field believes it holds: clearing it
                    // here made the *next* keystroke look like a deletion, so every second character
                    // wiped the first one (0.5.9-m4 regression). The field is invisible, so the only
                    // cost of keeping the mirror is a bounded string.
                    commandInput = next
                },
                enabled = isRunning,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                keyboardActions = KeyboardActions(
                    onSend = {
                        onSendRaw(activeSession.sessionId, byteArrayOf(0x0D))
                        commandInput = TextFieldValue("")
                        committedLiveText = ""
                    },
                ),
                cursorBrush = SolidColor(Color.Transparent),
                textStyle = MaterialTheme.typography.bodySmall.copy(color = Color.Transparent),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(1.dp)
                    .alpha(0.01f)
                    .focusRequester(commandFocus)
                    .testTag("terminal_command_input")
                    .onPreviewKeyEvent { event ->
                        if (event.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                        when {
                            event.isCtrlPressed && event.key == Key.C -> {
                                ctrlSticky = false
                                commandInput = TextFieldValue("")
                                committedLiveText = ""
                                onSendSignal(activeSession.sessionId, ProcessSignal.SIGINT)
                                true
                            }
                            event.isCtrlPressed && event.key == Key.D -> {
                                ctrlSticky = false
                                commandInput = TextFieldValue("")
                                committedLiveText = ""
                                onSendRaw(activeSession.sessionId, byteArrayOf(0x04))
                                true
                            }
                            event.isCtrlPressed && event.key == Key.L -> {
                                ctrlSticky = false
                                commandInput = TextFieldValue("")
                                committedLiveText = ""
                                onSendRaw(activeSession.sessionId, byteArrayOf(0x0C))
                                true
                            }
                            event.key == Key.Enter || event.key == Key.NumPadEnter -> {
                                onSendRaw(activeSession.sessionId, byteArrayOf(0x0D))
                                commandInput = TextFieldValue("")
                                committedLiveText = ""
                                true
                            }
                            event.key == Key.Backspace -> {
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

    renameTarget?.let { target ->
        AlertDialog(
            onDismissRequest = { renameTarget = null },
            title = { Text(stringResource(R.string.terminal_tab_rename)) },
            text = {
                OutlinedTextField(
                    value = renameDraft,
                    onValueChange = { renameDraft = it.take(40) },
                    singleLine = true,
                    label = { Text(stringResource(R.string.terminal_tab_name_label)) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("terminal_tab_rename_field"),
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        onRenameSession(target.sessionId, renameDraft)
                        renameTarget = null
                    },
                    enabled = renameDraft.isNotBlank(),
                ) {
                    Text(stringResource(R.string.terminal_keys_save))
                }
            },
            dismissButton = {
                TextButton(onClick = { renameTarget = null }) {
                    Text(stringResource(R.string.action_cancel))
                }
            },
        )
    }

    if (showKeyConfigDialog) {
        var draftRows by remember(state.settings.terminalKeyRowCount) {
            mutableIntStateOf(state.settings.terminalKeyRowCount.coerceIn(1, 3))
        }
        var draftSize by remember(state.settings.terminalKeySize) {
            mutableIntStateOf(state.settings.terminalKeySize.coerceIn(0, 2))
        }
        var draftKeys by remember(state.settings.terminalExtraKeys) {
            // E19: this dialog edits catalog ids only; custom buttons stay in their own section
            // below and always trail the catalog keys on the bar.
            mutableStateOf(
                TerminalExtraKeys.cleanIds(state.settings.terminalExtraKeys)
                    .ifEmpty { TerminalExtraKeys.DEFAULT_KEY_IDS },
            )
        }
        var draftCustoms by remember(state.settings.terminalCustomKeys) {
            mutableStateOf(state.settings.terminalCustomKeys)
        }
        var customLabelDraft by remember { mutableStateOf("") }
        var customPayloadDraft by remember { mutableStateOf("") }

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
                        FilterChip(
                            selected = draftRows == 3,
                            onClick = { draftRows = 3 },
                            label = { Text(stringResource(R.string.terminal_keys_rows_3)) },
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

                    // E19 Keys dialog, rebuilt around the owner's three rules: (1) what is on the
                    // bar is listed here and can be removed/reordered in place, (2) the add
                    // palette contains only preconfigured keys that are NOT on the bar yet,
                    // (3) reordering is press-and-hold + drag (the same gesture as the tab strip),
                    // not per-key arrow buttons. Custom payload buttons remain as an advanced extra.
                    Text(
                        text = stringResource(R.string.terminal_keys_onbar_label, draftKeys.size),
                        style = MaterialTheme.typography.labelLarge,
                    )
                    Text(
                        text = stringResource(R.string.terminal_keys_drag_hint),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    val currentDraftKeys by rememberUpdatedState(draftKeys)
                    var draggingKeyId by remember { mutableStateOf<String?>(null) }
                    var dragKeyOffsetY by remember { mutableStateOf(0f) }
                    var dragKeyStartIndex by remember { mutableIntStateOf(0) }
                    val keyRowPitchPx = with(LocalDensity.current) { 52.dp.toPx() }
                    draftKeys.forEach { keyId ->
                        val spec = TerminalExtraKeys.byId[keyId]
                        if (spec != null) {
                            key(keyId) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(44.dp)
                                        .testTag("terminal_key_onbar_$keyId")
                                        .graphicsLayer { translationY = if (draggingKeyId == keyId) dragKeyOffsetY else 0f }
                                        .zIndex(if (draggingKeyId == keyId) 1f else 0f)
                                        .pointerInput(Unit) {
                                            detectDragGesturesAfterLongPress(
                                                onDragStart = {
                                                    dragKeyStartIndex = currentDraftKeys.indexOf(keyId).coerceAtLeast(0)
                                                    draggingKeyId = keyId
                                                    dragKeyOffsetY = 0f
                                                },
                                                onDragEnd = {
                                                    draggingKeyId = null
                                                    dragKeyOffsetY = 0f
                                                },
                                                onDragCancel = {
                                                    draggingKeyId = null
                                                    dragKeyOffsetY = 0f
                                                },
                                                onDrag = { change, amount ->
                                                    change.consume()
                                                    dragKeyOffsetY += amount.y
                                                    val idsNow = currentDraftKeys
                                                    val currentIndex = idsNow.indexOf(keyId)
                                                    if (currentIndex >= 0) {
                                                        val target = (dragKeyStartIndex +
                                                            (dragKeyOffsetY / keyRowPitchPx).roundToInt())
                                                            .coerceIn(0, idsNow.lastIndex)
                                                        if (target != currentIndex) {
                                                            draftKeys = TerminalExtraKeys.moveId(idsNow, keyId, target)
                                                            dragKeyOffsetY -= (target - currentIndex) * keyRowPitchPx
                                                            dragKeyStartIndex = target
                                                        }
                                                    }
                                                },
                                            )
                                        },
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Menu,
                                        contentDescription = stringResource(R.string.terminal_keys_drag_hint),
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.height(18.dp).width(18.dp),
                                    )
                                    Text(
                                        text = spec.label,
                                        fontFamily = FontFamily.Monospace,
                                        style = MaterialTheme.typography.bodyMedium,
                                        modifier = Modifier.weight(1f),
                                    )
                                    IconButton(
                                        onClick = { draftKeys = TerminalExtraKeys.removeId(draftKeys, keyId) },
                                        modifier = Modifier.testTag("terminal_key_remove_$keyId"),
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.Close,
                                            contentDescription = stringResource(R.string.terminal_keys_remove),
                                            modifier = Modifier.height(18.dp).width(18.dp),
                                        )
                                    }
                                }
                            }
                        }
                    }

                    Text(
                        text = stringResource(R.string.terminal_keys_add_label),
                        style = MaterialTheme.typography.labelLarge,
                    )
                    val palette = TerminalExtraKeys.paletteGroups(draftKeys)
                    if (palette.isEmpty()) {
                        Text(
                            text = stringResource(R.string.terminal_keys_all_added),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    palette.forEach { (group, specs) ->
                        Text(
                            text = terminalKeyGroupLabel(group),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            specs.forEach { spec ->
                                FilterChip(
                                    selected = false,
                                    onClick = { draftKeys = TerminalExtraKeys.addId(draftKeys, spec.id) },
                                    label = { Text(spec.label, fontFamily = FontFamily.Monospace) },
                                    modifier = Modifier.testTag("terminal_key_add_${spec.id}"),
                                )
                            }
                        }
                    }
                    Text(
                        text = stringResource(R.string.terminal_keys_custom_label),
                        style = MaterialTheme.typography.labelLarge,
                    )
                    Text(
                        text = stringResource(R.string.terminal_keys_custom_helper),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    draftCustoms.forEachIndexed { customIndex, custom ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("terminal_key_custom_row_$customIndex"),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Text(
                                text = "${custom.label}  →  ${custom.payload}",
                                fontFamily = FontFamily.Monospace,
                                style = MaterialTheme.typography.bodySmall,
                                maxLines = 1,
                                modifier = Modifier.weight(1f),
                            )
                            IconButton(
                                onClick = { draftCustoms = draftCustoms.filterIndexed { i, _ -> i != customIndex } },
                                modifier = Modifier.testTag("terminal_key_custom_delete_$customIndex"),
                            ) {
                                Icon(
                                    Icons.Filled.Close,
                                    contentDescription = stringResource(R.string.terminal_keys_custom_delete),
                                    modifier = Modifier.height(18.dp).width(18.dp),
                                )
                            }
                        }
                    }
                    OutlinedTextField(
                        value = customLabelDraft,
                        onValueChange = { customLabelDraft = it.take(TerminalExtraKeys.MAX_CUSTOM_LABEL_CHARS) },
                        label = { Text(stringResource(R.string.terminal_keys_custom_button_label)) },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("terminal_key_custom_label"),
                    )
                    OutlinedTextField(
                        value = customPayloadDraft,
                        onValueChange = { customPayloadDraft = it.take(TerminalExtraKeys.MAX_CUSTOM_PAYLOAD_CHARS) },
                        label = { Text(stringResource(R.string.terminal_keys_custom_payload_label)) },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("terminal_key_custom_payload"),
                    )
                    OutlinedButton(
                        onClick = {
                            val candidate = io.droidnux.core.terminal.TerminalCustomKey(
                                label = customLabelDraft.trim(),
                                payload = customPayloadDraft,
                            )
                            if (candidate.label.isNotEmpty() && candidate.payload.isNotEmpty()) {
                                draftCustoms = TerminalExtraKeys.sanitizeCustomKeys(draftCustoms + candidate)
                                customLabelDraft = ""
                                customPayloadDraft = ""
                            }
                        },
                        enabled = customLabelDraft.isNotBlank() && customPayloadDraft.isNotBlank() &&
                            draftCustoms.size < TerminalExtraKeys.MAX_CUSTOM_KEYS,
                        modifier = Modifier.testTag("terminal_key_custom_add"),
                    ) {
                        Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.height(16.dp).width(16.dp))
                        Text(
                            stringResource(R.string.terminal_keys_custom_add),
                            modifier = Modifier.padding(start = 6.dp),
                        )
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onUpdateKeyLayout(draftRows, draftSize, draftKeys, draftCustoms)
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
                            draftCustoms = emptyList()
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
private fun terminalKeyGroupLabel(group: io.droidnux.core.terminal.TerminalKeyGroup): String =
    stringResource(
        when (group) {
            io.droidnux.core.terminal.TerminalKeyGroup.CONTROL -> R.string.terminal_keys_group_control
            io.droidnux.core.terminal.TerminalKeyGroup.FUNCTION -> R.string.terminal_keys_group_function
            io.droidnux.core.terminal.TerminalKeyGroup.NAVIGATION -> R.string.terminal_keys_group_navigation
            io.droidnux.core.terminal.TerminalKeyGroup.NUMPAD -> R.string.terminal_keys_group_numpad
            io.droidnux.core.terminal.TerminalKeyGroup.ALT_COMBOS -> R.string.terminal_keys_group_alt
            io.droidnux.core.terminal.TerminalKeyGroup.SYMBOLS -> R.string.terminal_keys_group_symbols
            io.droidnux.core.terminal.TerminalKeyGroup.MODIFIERS -> R.string.terminal_keys_group_modifiers
        },
    )

@Composable
private fun ExtraKeyChip(
    label: String,
    selected: Boolean,
    height: Dp,
    fontSize: TextUnit,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val active = selected || isPressed
    Surface(
        onClick = onClick,
        interactionSource = interactionSource,
        shape = RoundedCornerShape(7.dp),
        // E24/E28: an armed or pressed key must be unmistakable at a glance — solid primary
        // fill with on-primary text while held/sticky/just-tapped, never a resting tint.
        color = if (active) {
            MaterialTheme.colorScheme.primary
        } else {
            MaterialTheme.colorScheme.surfaceContainerHigh
        },
        contentColor = if (active) {
            MaterialTheme.colorScheme.onPrimary
        } else {
            MaterialTheme.colorScheme.onSurface
        },
        border = BorderStroke(
            width = 1.dp,
            color = if (active) {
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
                fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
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
