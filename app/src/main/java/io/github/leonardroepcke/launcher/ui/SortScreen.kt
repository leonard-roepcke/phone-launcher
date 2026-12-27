package io.github.leonardroepcke.launcher.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.leonardroepcke.launcher.core.App
import io.github.leonardroepcke.launcher.core.Command
import io.github.leonardroepcke.launcher.core.Config
import io.github.leonardroepcke.launcher.core.DragItem
import io.github.leonardroepcke.launcher.core.Menu
import io.github.leonardroepcke.launcher.core.Step
import io.github.leonardroepcke.launcher.core.dropStep
import io.github.leonardroepcke.launcher.core.folderLabel
import io.github.leonardroepcke.launcher.core.folderOf
import io.github.leonardroepcke.launcher.core.keepStep
import io.github.leonardroepcke.launcher.core.removeFolderStep
import io.github.leonardroepcke.launcher.core.removingStep
import io.github.leonardroepcke.launcher.core.undoStep
import io.github.leonardroepcke.launcher.core.unsortedApps

@Composable
internal fun SortScreen(
    menu: Menu.Sort,
    config: Config,
    apps: List<App>,
    icons: Map<String, ImageBitmap?>,
    onStep: (Step) -> Unit,
    onBack: () -> Unit,
) {
    val waiting = remember(config, apps) { unsortedApps(config, apps) }
    val current = waiting.firstOrNull()
    Column(modifier = Modifier.fillMaxSize().testTag("sort"), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        SortHeader(apps.size - waiting.size, apps.size, onBack)
        when {
            menu.removing -> Removing(menu, config, apps, onStep)
            current == null -> AllSorted(Modifier.weight(1f))
            else -> Sorting(menu, current, config, apps, icons, onStep)
        }
        if (!menu.removing) SortTools(menu, current, onStep)
        SortFooter(menu, current, config, onStep, onBack)
    }
}

@Composable
private fun SortTools(menu: Menu.Sort, current: App?, onStep: (Step) -> Unit) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        TextButton("remove folders", "sort-remove") { onStep(removingStep(menu)) }
        if (current == null) return@Row
        TextButton("uninstall app", "sort-uninstall", Emphasis.Danger) {
            onStep(Step.Run(Command.Uninstall(current), next = menu))
        }
    }
}

@Composable
private fun SortFooter(menu: Menu.Sort, current: App?, config: Config, onStep: (Step) -> Unit, onBack: () -> Unit) {
    Row(Modifier.fillMaxWidth().padding(bottom = 4.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        undoStep(menu)?.let { TextButton("undo", "sort-undo") { onStep(it) } }
        if (menu.removing) {
            TextButton("back to sorting", "sort-remove-done", Emphasis.Primary, weight = 2f) { onStep(removingStep(menu)) }
            return@Row
        }
        if (current == null) {
            TextButton("start over", "sort-again") { onStep(Step.Run(Command.SortAgain, next = Menu.Sort())) }
            TextButton("done", "sort-done", Emphasis.Primary, onTap = onBack)
            return@Row
        }
        val label = "keep in ${folderLabel(folderOf(config, current))}"
        TextButton(label, "sort-keep", Emphasis.Primary, weight = 2f) { onStep(keepStep(menu, current)) }
    }
}

@Composable
private fun ColumnScope.Removing(menu: Menu.Sort, config: Config, apps: List<App>, onStep: (Step) -> Unit) {
    BasicText("tap a folder to delete it, its apps move up one level", style = captionStyle)
    RemoveGrid(config, apps, Modifier.weight(1f)) { folder -> onStep(removeFolderStep(menu, folder)) }
}

@Composable
private fun SortHeader(sorted: Int, total: Int, onBack: () -> Unit) {
    val fraction = animateFloatAsState(sorted / total.coerceAtLeast(1).toFloat(), tween(mediumMillis), label = "progress")
    val fill = accentColor
    Column {
        Row(verticalAlignment = Alignment.CenterVertically) {
            BackButton("sort-back", onBack)
            BasicText("sort apps", style = titleStyle, modifier = Modifier.weight(1f))
            BasicText(
                "$sorted of $total",
                style = uiStyle.copy(color = dimColor, fontFeatureSettings = "tnum"),
                modifier = Modifier.padding(end = 4.dp).testTag("sort-progress"),
            )
        }
        Box(
            Modifier
                .fillMaxWidth()
                .height(4.dp)
                .clip(pillShape)
                .background(keyBorder)
                .drawBehind { drawRect(fill, size = Size(size.width * fraction.value, size.height)) },
        )
    }
}

@Composable
private fun ColumnScope.Sorting(
    menu: Menu.Sort,
    current: App,
    config: Config,
    apps: List<App>,
    icons: Map<String, ImageBitmap?>,
    onStep: (Step) -> Unit,
) {
    val item = remember(current) { DragItem.Apps(listOf(current)) }
    AnimatedContent(
        targetState = current,
        contentKey = { it.key },
        transitionSpec = {
            (fadeIn(tween(mediumMillis)) + slideInHorizontally(tween(mediumMillis)) { it / 4 }) togetherWith
                fadeOut(tween(fastMillis / 2))
        },
        label = "card",
    ) { app -> SortCard(app, folderOf(config, app), icons[app.key]) }
    DropGrid(item, config, apps, Modifier.weight(1f)) { target ->
        dropStep(item, target, menu, config, apps)?.let(onStep)
    }
}

@Composable
private fun SortCard(app: App, folder: String, icon: ImageBitmap?) {
    val item = remember(app) { DragItem.Apps(listOf(app)) }
    val lifted = LocalDrag.current.item == item
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("sort-card")
            .dragSource(item, instant = true)
            .panel()
            .padding(vertical = 12.dp)
            .alpha(if (lifted) liftedAlpha else 1f),
    ) {
        AppIcon(app, icon, 72.dp)
        BasicText(app.name, style = titleStyle, maxLines = 1, overflow = TextOverflow.Ellipsis)
        BasicText("in ${folderLabel(folder)} · drag me onto a folder or tap one", style = captionStyle, maxLines = 1)
    }
}

@Composable
private fun AllSorted(modifier: Modifier) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterVertically),
        modifier = modifier.fillMaxWidth(),
    ) {
        BasicText("every app is sorted", style = titleStyle)
        BasicText("newly installed apps will show up here", style = captionStyle)
    }
}
