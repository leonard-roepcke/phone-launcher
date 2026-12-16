package io.github.leonardroepcke.launcher.ui

import android.view.HapticFeedbackConstants
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.ui.unit.Dp
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.AwaitPointerEventScope
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.testTagsAsResourceId
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.leonardroepcke.launcher.core.App
import io.github.leonardroepcke.launcher.core.Event
import io.github.leonardroepcke.launcher.core.Key
import io.github.leonardroepcke.launcher.core.Line
import io.github.leonardroepcke.launcher.core.LineKind
import io.github.leonardroepcke.launcher.core.MediaAction
import io.github.leonardroepcke.launcher.core.State
import io.github.leonardroepcke.launcher.core.keyId
import io.github.leonardroepcke.launcher.core.keyLabel
import io.github.leonardroepcke.launcher.core.keyWidth
import io.github.leonardroepcke.launcher.core.keyboardRows
import io.github.leonardroepcke.launcher.core.longPressHint
import io.github.leonardroepcke.launcher.core.longPressOptions
import io.github.leonardroepcke.launcher.core.optionIndex
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.ui.input.pointer.PointerInputScope
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.window.Popup
import kotlinx.coroutines.withTimeoutOrNull
import io.github.leonardroepcke.launcher.core.prompt
import kotlinx.coroutines.delay

internal val background = Color.Black
internal val promptColor = Color(0xFF4AF626)
internal val outputColor = Color(0xFFD0D0D0)
internal val errorColor = Color(0xFFFF5555)
internal val dimColor = Color(0xFF808080)
internal val keyBorder = Color(0xFF1F5F12)
internal val baseStyle = TextStyle(fontFamily = FontFamily.Monospace, fontSize = 15.sp, color = outputColor)

@OptIn(ExperimentalComposeUiApi::class)
@Composable
fun TerminalScreen(
    state: State,
    bar: TopBarState,
    dock: List<DockIcon>,
    apps: List<App>,
    onEvent: (Event) -> Unit,
    onNoticeTap: () -> Unit,
    onMedia: (MediaAction) -> Unit,
    statusBarHeight: Dp,
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(background)
            .windowInsetsPadding(WindowInsets.safeDrawing.union(WindowInsets(top = statusBarHeight)))
            .padding(horizontal = 8.dp, vertical = 4.dp)
            .semantics { testTagsAsResourceId = true },
    ) {
        TopBar(bar, onNoticeTap, onMedia, onSwipe = { open -> onEvent(Event.PanelShown(open)) })
        if (state.panelOpen) {
            ControlPanel(
                state.controls,
                onControl = { onEvent(Event.ControlTapped(it)) },
                onClose = { onEvent(Event.PanelShown(false)) },
            )
        }
        History(state.history, Modifier.weight(1f))
        Dock(dock) { app -> onEvent(Event.PinTapped(app)) }
        InputLine(prompt(state.cwd), state.input)
        TerminalKeyboard { key -> onEvent(Event.Pressed(key, apps)) }
    }
}

@Composable
private fun History(history: List<Line>, modifier: Modifier) {
    val listState = rememberLazyListState()
    SideEffect {
        if (history.isNotEmpty()) listState.requestScrollToItem(history.lastIndex)
    }
    LazyColumn(state = listState, modifier = modifier.fillMaxWidth()) {
        items(history, contentType = { it.kind }) { line ->
            BasicText(line.text, style = baseStyle.copy(color = colorOf(line.kind)))
        }
    }
}

@Composable
private fun InputLine(promptText: String, input: String) {
    var cursorVisible by remember { mutableStateOf(true) }
    LaunchedEffect(input) {
        cursorVisible = true
        while (true) {
            delay(530)
            cursorVisible = !cursorVisible
        }
    }
    Row(modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp)) {
        BasicText("$promptText ", style = baseStyle.copy(color = promptColor), modifier = Modifier.testTag("prompt"))
        BasicText(input, style = baseStyle, modifier = Modifier.testTag("input"))
        BasicText(
            "█",
            style = baseStyle.copy(color = promptColor),
            modifier = Modifier.graphicsLayer { alpha = if (cursorVisible) 1f else 0f },
        )
    }
}

@Composable
private fun TerminalKeyboard(onKey: (Key) -> Unit) {
    val view = LocalView.current
    val press: (Key) -> Unit = { key ->
        onKey(key)
        view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
    }
    Column(
        modifier = Modifier.fillMaxWidth().padding(top = 8.dp, bottom = 4.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        keyboardRows.forEach { row ->
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                row.forEach { key -> KeyButton(key, Modifier.weight(keyWidth(key)), press) }
            }
        }
    }
}

private val optionWidth = 40.dp

@Composable
private fun KeyButton(key: Key, modifier: Modifier, onPress: (Key) -> Unit) {
    val options = longPressOptions(key)
    val hint = longPressHint(key)
    var chosen by remember { mutableStateOf<Int?>(null) }
    var keyHeight by remember { mutableIntStateOf(0) }
    val currentOnPress by rememberUpdatedState(onPress)
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .height(52.dp)
            .border(1.dp, keyBorder)
            .onSizeChanged { keyHeight = it.height }
            .pointerInput(key) { keyGestures(key, options, { currentOnPress(it) }) { chosen = it } }
            .testTag(keyId(key)),
    ) {
        BasicText(keyLabel(key), style = baseStyle.copy(color = promptColor, fontSize = 18.sp))
        if (hint.isNotEmpty()) {
            BasicText(
                hint,
                style = baseStyle.copy(color = dimColor, fontSize = 10.sp),
                modifier = Modifier.align(Alignment.TopEnd).padding(top = 2.dp, end = 4.dp),
            )
        }
        chosen?.let { OptionPopup(options, it, keyHeight) }
    }
}

private suspend fun PointerInputScope.keyGestures(
    key: Key,
    options: List<Key>,
    onPress: (Key) -> Unit,
    onChoosing: (Int?) -> Unit,
) = awaitEachGesture {
    awaitFirstDown()
    val typedOnDown = key != Key.Backspace
    if (typedOnDown) onPress(key)
    val released = withTimeoutOrNull(viewConfiguration.longPressTimeoutMillis) { waitForUpOrCancellation() }
    if (released != null) {
        if (!typedOnDown) onPress(key)
        return@awaitEachGesture
    }
    if (currentEvent.changes.none { it.pressed }) return@awaitEachGesture
    val replace = { option: Key ->
        if (typedOnDown) onPress(Key.Backspace)
        onPress(option)
    }
    if (options.size <= 1) {
        options.firstOrNull()?.let(replace)
        do { val event = awaitPointerEvent() } while (event.changes.any { it.pressed })
        return@awaitEachGesture
    }
    replace(options[chooseOption(options, onChoosing)])
}

private suspend fun AwaitPointerEventScope.chooseOption(options: List<Key>, onChoosing: (Int?) -> Unit): Int {
    var index = 0
    onChoosing(index)
    while (true) {
        val change = awaitPointerEvent().changes.first()
        index = optionIndex(change.position.x, optionWidth.toPx(), options.size)
        onChoosing(index)
        if (!change.pressed) break
    }
    onChoosing(null)
    return index
}

@Composable
private fun OptionPopup(options: List<Key>, chosen: Int, keyHeight: Int) {
    Popup(alignment = Alignment.TopStart, offset = IntOffset(0, -keyHeight - 16)) {
        Row(modifier = Modifier.background(background).border(1.dp, promptColor)) {
            options.forEachIndexed { index, option ->
                val selected = index == chosen
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(width = optionWidth, height = 52.dp)
                        .background(if (selected) promptColor else background)
                        .testTag("option-${keyLabel(option)}"),
                ) {
                    BasicText(
                        keyLabel(option),
                        style = baseStyle.copy(color = if (selected) background else promptColor, fontSize = 20.sp),
                    )
                }
            }
        }
    }
}

private fun colorOf(kind: LineKind): Color = when (kind) {
    LineKind.Prompt -> promptColor
    LineKind.Output -> outputColor
    LineKind.Error -> errorColor
}
