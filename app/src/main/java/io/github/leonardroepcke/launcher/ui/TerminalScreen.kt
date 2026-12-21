package io.github.leonardroepcke.launcher.ui

import android.view.HapticFeedbackConstants
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.testTagsAsResourceId
import androidx.compose.ui.unit.dp
import io.github.leonardroepcke.launcher.core.App
import io.github.leonardroepcke.launcher.core.Category
import io.github.leonardroepcke.launcher.core.Event
import io.github.leonardroepcke.launcher.core.Line
import io.github.leonardroepcke.launcher.core.LineKind
import io.github.leonardroepcke.launcher.core.State
import io.github.leonardroepcke.launcher.core.prompt

data class AppMenu(val dock: List<App>, val categories: List<Category>, val icons: Map<String, ImageBitmap?>)

@OptIn(ExperimentalComposeUiApi::class)
@Composable
fun TerminalScreen(state: State, menu: AppMenu, apps: List<App>, onEvent: (Event) -> Unit) {
    val view = LocalView.current
    val onTap: (Event) -> Unit = { event ->
        view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
        onEvent(event)
    }
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(background)
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .padding(horizontal = 12.dp, vertical = 4.dp)
            .semantics { testTagsAsResourceId = true },
    ) {
        History(state.history, Modifier.weight(1f))
        if (state.panelOpen) {
            ControlPanel(
                state.controls,
                onControl = { onTap(Event.ControlTapped(it)) },
                onClose = { onTap(Event.PanelShown(false)) },
            )
        }
        Dock(menu.dock, menu.icons) { app -> onTap(Event.AppTapped(app)) }
        InputLine(
            prompt(state.cwd),
            state.input,
            onTyped = { onEvent(Event.Typed(it)) },
            onSubmit = { onEvent(Event.Submitted(apps)) },
        )
        MenuPanel(state.menu, menu.categories, menu.icons, onTap)
        CommandBar { command -> onTap(Event.CommandTapped(command, apps)) }
    }
}

@Composable
private fun History(history: List<Line>, modifier: Modifier) {
    val listState = rememberLazyListState()
    val newestFirst = remember(history) { history.asReversed() }
    SideEffect { if (history.isNotEmpty()) listState.requestScrollToItem(0) }
    LazyColumn(state = listState, reverseLayout = true, modifier = modifier.fillMaxWidth().testTag("history")) {
        items(newestFirst, contentType = { it.kind }) { line ->
            BasicText(line.text, style = baseStyle.copy(color = colorOf(line.kind)))
        }
    }
}

@Composable
private fun colorOf(kind: LineKind): Color = when (kind) {
    LineKind.Prompt -> promptColor
    LineKind.Output -> outputColor
    LineKind.Error -> errorColor
}
