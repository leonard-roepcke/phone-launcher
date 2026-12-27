package io.github.leonardroepcke.launcher.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.ContentTransform
import androidx.compose.animation.EnterExitState
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.leonardroepcke.launcher.core.App
import io.github.leonardroepcke.launcher.core.Choice
import io.github.leonardroepcke.launcher.core.Config
import io.github.leonardroepcke.launcher.core.DragItem
import io.github.leonardroepcke.launcher.core.Goal
import io.github.leonardroepcke.launcher.core.Menu
import io.github.leonardroepcke.launcher.core.Page
import io.github.leonardroepcke.launcher.core.Step
import io.github.leonardroepcke.launcher.core.dragLabel
import io.github.leonardroepcke.launcher.core.menuDepth
import io.github.leonardroepcke.launcher.core.pageOf

internal val listHeight = 384.dp

private data class Slot(val menu: Menu, val carried: DragItem?)

private data class BrowseKey(val goal: Goal, val folder: String)

private fun keyOf(slot: Slot): Any = when {
    slot.carried != null -> "tray"
    slot.menu is Menu.Browse -> BrowseKey(slot.menu.goal, slot.menu.folder)
    slot.menu is Menu.Naming -> "naming"
    else -> slot.menu
}

@Composable
fun MenuPanel(
    menu: Menu,
    config: Config,
    apps: List<App>,
    icons: Map<String, ImageBitmap?>,
    onStep: (Step) -> Unit,
    onBack: () -> Unit,
) {
    AnimatedContent(
        targetState = Slot(menu, LocalDrag.current.item),
        contentKey = ::keyOf,
        contentAlignment = Alignment.BottomStart,
        transitionSpec = { menuTransition() },
        label = "menu",
    ) { slot ->
        Box(Modifier.fillMaxWidth().inert(transition.targetState != EnterExitState.Visible)) {
            if (slot.carried != null) DropTray(slot.carried, config, apps)
            else MenuContent(slot.menu, config, apps, icons, onStep, onBack)
        }
    }
}

private fun AnimatedContentTransitionScope<Slot>.menuTransition(): ContentTransform {
    val sameDepth = menuDepth(targetState.menu) == menuDepth(initialState.menu)
    val direction = if (menuDepth(targetState.menu) > menuDepth(initialState.menu)) 1 else -1
    val shift = if (sameDepth || initialState.menu == Menu.Closed) 0 else direction
    val enter = fadeIn(tween(fastMillis)) + slideInHorizontally(tween(fastMillis)) { shift * it / 10 }
    return enter togetherWith fadeOut(tween(fastMillis / 2)) using SizeTransform { _, _ -> tween(fastMillis) }
}

@Composable
private fun MenuContent(
    menu: Menu,
    config: Config,
    apps: List<App>,
    icons: Map<String, ImageBitmap?>,
    onStep: (Step) -> Unit,
    onBack: () -> Unit,
) {
    when (menu) {
        Menu.Closed, is Menu.Sort -> Unit
        is Menu.Browse -> BrowsePanel(menu, config, apps, icons, onStep, onBack)
        is Menu.Naming -> NamingPanel(menu, config, onStep, onBack)
        else -> remember(menu, config, apps) { pageOf(menu, config, apps) }?.let { ChoicePanel(it, onStep, onBack) }
    }
}

@Composable
private fun DropTray(item: DragItem, config: Config, apps: List<App>) {
    MenuFrame(
        header = {
            BasicText(
                "drop ${dragLabel(item)} on a folder",
                style = uiStyle.copy(color = dimColor),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(horizontal = 4.dp, vertical = 12.dp),
            )
        },
    ) {
        DropGrid(item, config, apps, Modifier.heightIn(max = listHeight)) {}
    }
}

@Composable
private fun ChoicePanel(page: Page, onStep: (Step) -> Unit, onBack: () -> Unit) {
    MenuFrame(header = { PanelHeader(page.title, onBack) }) {
        LazyColumn(modifier = Modifier.heightIn(max = listHeight), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            items(page.choices.chunked(page.columns)) { row -> ChoiceRow(row, page.columns, onStep) }
            if (page.choices.isEmpty()) item { EmptyLine() }
        }
    }
}

@Composable
internal fun MenuFrame(header: @Composable () -> Unit, content: @Composable () -> Unit) {
    Column(modifier = Modifier.fillMaxWidth().padding(top = 8.dp).panel().testTag("menu")) {
        header()
        content()
    }
}

@Composable
internal fun PanelHeader(title: String, onBack: () -> Unit, tag: String = "menu-back") {
    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        BackButton(tag, onBack)
        BasicText(title, style = baseStyle.copy(color = dimColor), maxLines = 1, overflow = TextOverflow.StartEllipsis)
    }
}

@Composable
internal fun BackButton(tag: String, onBack: () -> Unit) {
    BasicText(
        "‹",
        style = titleStyle.copy(color = accentColor, fontSize = 26.sp),
        modifier = Modifier
            .testTag(tag)
            .semantics { contentDescription = "back" }
            .pressable(onBack)
            .padding(horizontal = 14.dp, vertical = 6.dp),
    )
}

@Composable
internal fun ChoiceRow(choices: List<Choice>, columns: Int, onStep: (Step) -> Unit) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        choices.forEach { choice ->
            val emphasis = if (choice.selected) Emphasis.Active else Emphasis.Plain
            TextButton(choice.label, "choice-${choice.label}", emphasis) { onStep(choice.step) }
        }
        repeat(columns - choices.size) { Spacer(Modifier.weight(1f)) }
    }
}

@Composable
internal fun EmptyLine() {
    BasicText("nothing here yet", style = uiStyle.copy(color = dimColor), modifier = Modifier.padding(12.dp))
}
