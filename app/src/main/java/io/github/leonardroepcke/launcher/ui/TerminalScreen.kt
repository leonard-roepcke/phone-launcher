package io.github.leonardroepcke.launcher.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.leonardroepcke.launcher.core.App
import io.github.leonardroepcke.launcher.core.Event
import io.github.leonardroepcke.launcher.core.Line
import io.github.leonardroepcke.launcher.core.LineKind
import io.github.leonardroepcke.launcher.core.State
import kotlinx.coroutines.delay

private val background = Color.Black
private val promptColor = Color(0xFF4AF626)
private val outputColor = Color(0xFFD0D0D0)
private val errorColor = Color(0xFFFF5555)
private val dimColor = Color(0xFF808080)
private val baseStyle = TextStyle(fontFamily = FontFamily.Monospace, fontSize = 15.sp, color = outputColor)

@Composable
fun TerminalScreen(state: State, status: String, focusRequests: Int, onEvent: (Event) -> Unit, apps: List<App>) {
    val focusRequester = remember { FocusRequester() }
    val keyboard = LocalSoftwareKeyboardController.current
    var inputFocused by remember { mutableStateOf(false) }
    val focusInput = {
        if (!inputFocused) focusRequester.requestFocus()
        keyboard?.show()
    }
    LaunchedEffect(focusRequests) {
        delay(150)
        focusInput()
    }
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(background)
            .safeDrawingPadding()
            .padding(horizontal = 8.dp, vertical = 4.dp)
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { focusInput() },
    ) {
        BasicText(status, style = baseStyle.copy(color = dimColor), modifier = Modifier.testTag("status"))
        Box(Modifier.padding(vertical = 4.dp).fillMaxWidth().height(1.dp).background(dimColor))
        History(state.history, Modifier.weight(1f))
        InputLine(state.input, focusRequester, { inputFocused = it }, onEvent, apps)
    }
}

@Composable
private fun History(history: List<Line>, modifier: Modifier) {
    val listState = rememberLazyListState()
    LaunchedEffect(history.size) {
        if (history.isNotEmpty()) listState.scrollToItem(history.lastIndex)
    }
    LazyColumn(state = listState, modifier = modifier.fillMaxWidth()) {
        itemsIndexed(history) { _, line ->
            BasicText(line.text, style = baseStyle.copy(color = colorOf(line.kind)))
        }
    }
}

@Composable
private fun InputLine(
    input: String,
    focusRequester: FocusRequester,
    onFocusChanged: (Boolean) -> Unit,
    onEvent: (Event) -> Unit,
    apps: List<App>,
) {
    Row(modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
        BasicText("$ ", style = baseStyle.copy(color = promptColor))
        BasicTextField(
            value = input,
            onValueChange = { onEvent(Event.Typed(it.replace("\n", "").replace("\t", ""))) },
            singleLine = true,
            textStyle = baseStyle,
            cursorBrush = SolidColor(promptColor),
            keyboardOptions = KeyboardOptions(
                capitalization = KeyboardCapitalization.None,
                autoCorrectEnabled = false,
                keyboardType = KeyboardType.Ascii,
                imeAction = ImeAction.Go,
            ),
            keyboardActions = KeyboardActions(onGo = { onEvent(Event.Submitted(apps)) }),
            modifier = Modifier
                .weight(1f)
                .testTag("input")
                .focusRequester(focusRequester)
                .onFocusChanged { onFocusChanged(it.isFocused) }
                .onPreviewKeyEvent { keyEvent -> handleKey(keyEvent, onEvent, apps) },
        )
        BasicText(
            "[tab]",
            style = baseStyle.copy(color = dimColor),
            modifier = Modifier.testTag("tab").clickable { onEvent(Event.Completed(apps)) }.padding(start = 8.dp),
        )
    }
}

private fun handleKey(
    keyEvent: androidx.compose.ui.input.key.KeyEvent,
    onEvent: (Event) -> Unit,
    apps: List<App>,
): Boolean {
    if (keyEvent.type != KeyEventType.KeyDown) return keyEvent.key == Key.Tab || keyEvent.key == Key.Enter
    return when (keyEvent.key) {
        Key.Tab -> true.also { onEvent(Event.Completed(apps)) }
        Key.Enter, Key.NumPadEnter -> true.also { onEvent(Event.Submitted(apps)) }
        else -> false
    }
}

private fun colorOf(kind: LineKind): Color = when (kind) {
    LineKind.Prompt -> promptColor
    LineKind.Output -> outputColor
    LineKind.Error -> errorColor
}
