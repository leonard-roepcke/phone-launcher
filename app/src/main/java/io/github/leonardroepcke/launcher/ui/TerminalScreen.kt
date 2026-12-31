package io.github.leonardroepcke.launcher.ui

import android.view.HapticFeedbackConstants
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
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
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.testTagsAsResourceId
import androidx.compose.ui.unit.dp
import io.github.leonardroepcke.launcher.core.App
import io.github.leonardroepcke.launcher.core.Command
import io.github.leonardroepcke.launcher.core.Config
import io.github.leonardroepcke.launcher.core.DragItem
import io.github.leonardroepcke.launcher.core.DropTarget
import io.github.leonardroepcke.launcher.core.Event
import io.github.leonardroepcke.launcher.core.Line
import io.github.leonardroepcke.launcher.core.LineKind
import io.github.leonardroepcke.launcher.core.Menu
import io.github.leonardroepcke.launcher.core.State
import io.github.leonardroepcke.launcher.core.Step
import io.github.leonardroepcke.launcher.core.dropStep
import kotlinx.coroutines.delay

private const val undoOfferMillis = 5000L

data class AppMenu(val dock: List<App>, val icons: Map<String, ImageBitmap?>)

@OptIn(ExperimentalComposeUiApi::class)
@Composable
fun TerminalScreen(state: State, menu: AppMenu, apps: List<App>, onEvent: (Event) -> Unit) {
    val view = LocalView.current
    val drag = rememberDragController()
    val onTap: (Event) -> Unit = { event ->
        view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
        onEvent(event)
    }
    val onStep: (Step) -> Unit = { step -> onTap(Event.StepTapped(step, apps)) }
    SideEffect {
        drag.accepts = { item, target -> dropStep(item, target, state.menu, state.config, apps) != null }
        drag.onPickup = { view.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS) }
        drag.onHover = { view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK) }
        drag.onDrop = { item, target -> dropStep(item, target, state.menu, state.config, apps)?.let(onStep) }
    }
    CompositionLocalProvider(LocalDrag provides drag) {
        Box(Modifier.fillMaxSize().background(background).semantics { testTagsAsResourceId = true }.dragRoot(drag)) {
            Crossfade(
                state.menu is Menu.Sort,
                Modifier.windowInsetsPadding(WindowInsets.safeDrawing).padding(horizontal = 12.dp, vertical = 4.dp),
                tween(fastMillis),
                label = "screen",
            ) { sorting ->
                if (sorting) {
                    val sort = state.menu as? Menu.Sort ?: Menu.Sort()
                    SortScreen(sort, state.config, apps, menu.icons, onStep) { onTap(Event.BackPressed) }
                } else {
                    HomeScreen(state, menu, apps, onTap, onStep)
                }
            }
            Ghost(drag, menu.icons)
        }
    }
}

@Composable
private fun HomeScreen(state: State, menu: AppMenu, apps: List<App>, onTap: (Event) -> Unit, onStep: (Step) -> Unit) {
    Column(Modifier.fillMaxSize()) {
        Box(Modifier.weight(1f).fillMaxWidth()) {
            History(state.history, Modifier.fillMaxSize())
            UndoOffer(state, onTap, onStep, Modifier.align(Alignment.BottomEnd))
            UnpinArea(state.config)
        }
        AnimatedVisibility(
            state.panelOpen,
            enter = fadeIn(tween(fastMillis)) + expandVertically(tween(fastMillis)),
            exit = fadeOut(tween(fastMillis)) + shrinkVertically(tween(fastMillis)),
        ) {
            ControlPanel(
                state.controls,
                onControl = { onTap(Event.ControlTapped(it)) },
                onClose = { onTap(Event.PanelShown(false)) },
            )
        }
        MenuPanel(state.menu, state.config, apps, menu.icons, onStep) { onTap(Event.BackPressed) }
        Dock(menu.dock, menu.icons) { app -> onStep(Step.Launch(app)) }
        CommandBar(state.menu, apps, state.panelOpen, onStep)
    }
}

@Composable
private fun UndoOffer(state: State, onEvent: (Event) -> Unit, onStep: (Step) -> Unit, modifier: Modifier) {
    LaunchedEffect(state.undo, state.undoOffered) {
        if (!state.undoOffered) return@LaunchedEffect
        delay(undoOfferMillis)
        onEvent(Event.UndoOfferEnded)
    }
    AnimatedVisibility(state.undoOffered, modifier, enter = fadeIn(tween(fastMillis)), exit = fadeOut(tween(fastMillis))) {
        Pill("undo", "undo") { onStep(Step.Run(Command.Undo, next = state.menu)) }
    }
}

@Composable
private fun UnpinArea(config: Config) {
    val drag = LocalDrag.current
    val item = drag.item as? DragItem.Apps ?: return
    if (!item.fromDock || item.apps.none { it.key in config.pinned }) return
    val hovered = drag.hovered == DropTarget.OffDock
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .fillMaxSize()
            .dropTarget(DropTarget.OffDock)
            .clip(controlShape)
            .background(if (hovered) accentSoft else background)
            .border(1.dp, if (hovered) accentColor else keyBorder, controlShape),
    ) {
        BasicText("drop here to unpin", style = uiStyle.copy(color = dimColor))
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
