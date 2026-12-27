package io.github.leonardroepcke.launcher.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.leonardroepcke.launcher.core.App
import io.github.leonardroepcke.launcher.core.Config
import io.github.leonardroepcke.launcher.core.DragItem
import io.github.leonardroepcke.launcher.core.Goal
import io.github.leonardroepcke.launcher.core.Menu
import io.github.leonardroepcke.launcher.core.Step
import io.github.leonardroepcke.launcher.core.appStep
import io.github.leonardroepcke.launcher.core.appsUnder
import io.github.leonardroepcke.launcher.core.crumbs
import io.github.leonardroepcke.launcher.core.draggedApps
import io.github.leonardroepcke.launcher.core.enter
import io.github.leonardroepcke.launcher.core.folderLabel
import io.github.leonardroepcke.launcher.core.isMarked
import io.github.leonardroepcke.launcher.core.leafOf
import io.github.leonardroepcke.launcher.core.listingOf
import io.github.leonardroepcke.launcher.core.mainFolder
import io.github.leonardroepcke.launcher.core.moveChoice
import io.github.leonardroepcke.launcher.core.topLevel
import io.github.leonardroepcke.launcher.core.unsortedApps

private const val tileColumns = 4
const val previewIcons = 4

@Composable
internal fun BrowsePanel(
    menu: Menu.Browse,
    config: Config,
    apps: List<App>,
    icons: Map<String, ImageBitmap?>,
    onStep: (Step) -> Unit,
    onBack: () -> Unit,
) {
    val listing = remember(menu, config, apps) { listingOf(menu, config, apps) }
    val unsorted = remember(config, apps) { unsortedApps(config, apps).size }
    MenuFrame(header = { BrowseHeader(menu, unsorted, onStep, onBack) }) {
        LazyVerticalGrid(columns = GridCells.Fixed(tileColumns), modifier = Modifier.heightIn(max = listHeight)) {
            items(listing.folders, key = { "folder $it" }) { folder ->
                val inside = remember(folder, config, apps) { appsUnder(config, apps, folder) }
                FolderTile(folder, inside, icons, Modifier.animateItem()) { onStep(Step.Go(enter(menu, folder))) }
            }
            items(listing.apps, key = { it.key }) { app ->
                val item = remember(menu, app, apps) { draggedApps(menu, app, apps) }
                AppTile(app, icons[app.key], isMarked(menu, app, config), item, Modifier.animateItem()) {
                    onStep(appStep(menu, app, config))
                }
            }
            if (listing.remaining > 0) {
                item(key = "more") { MoreTile(listing.remaining) { onStep(Step.Go(menu.copy(expanded = true))) } }
            }
        }
        if (listing.apps.isEmpty() && listing.folders.isEmpty()) EmptyLine()
        moveChoice(menu)?.let { choice ->
            Row(Modifier.fillMaxWidth().padding(top = 8.dp)) {
                TextButton(choice.label, "menu-move", Emphasis.Primary) { onStep(choice.step) }
            }
        }
    }
}

@Composable
private fun BrowseHeader(menu: Menu.Browse, unsorted: Int, onStep: (Step) -> Unit, onBack: () -> Unit) {
    val scroll = rememberScrollState()
    LaunchedEffect(scroll.maxValue) { scroll.scrollTo(scroll.maxValue) }
    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        BackButton("menu-back", onBack)
        if (menu.goal != Goal.Open) BasicText("${menu.goal.title} ", style = uiStyle.copy(color = dimColor))
        Row(Modifier.weight(1f).horizontalScroll(scroll)) {
            crumbs(menu.folder).forEach { path -> Crumb(path, path == menu.folder) { onStep(Step.Go(enter(menu, path))) } }
        }
        if (menu == Menu.Browse(Goal.Open) && unsorted > 0) {
            Pill("sort $unsorted", "menu-sort") { onStep(Step.Go(Menu.Sort())) }
        }
    }
}

@Composable
private fun Crumb(path: String, current: Boolean, onTap: () -> Unit) {
    val label = if (path == topLevel) "~/" else folderLabel(leafOf(path))
    BasicText(
        label,
        style = baseStyle.copy(color = if (current) promptColor else dimColor),
        modifier = Modifier.testTag("crumb-$label").pressable(onTap).padding(horizontal = 1.dp, vertical = 12.dp),
    )
}

@Composable
private fun Tile(label: String, modifier: Modifier, icon: @Composable BoxScope.() -> Unit) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp),
        modifier = modifier.fillMaxWidth().padding(horizontal = 2.dp, vertical = 8.dp),
    ) {
        Box(Modifier.size(52.dp), contentAlignment = Alignment.Center) { icon() }
        BasicText(label, style = tileStyle, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
private fun FolderTile(
    folder: String,
    inside: List<App>,
    icons: Map<String, ImageBitmap?>,
    modifier: Modifier,
    onTap: () -> Unit,
) {
    val item = if (folder == mainFolder) null else DragItem.Folder(folder)
    val label = folderLabel(leafOf(folder))
    Tile(label, modifier.testTag("choice-$label").dragSource(item).pressable(onTap)) {
        Column(
            verticalArrangement = Arrangement.spacedBy(4.dp, Alignment.CenterVertically),
            modifier = Modifier
                .size(52.dp)
                .clip(controlShape)
                .background(background)
                .border(1.dp, keyBorder, controlShape)
                .padding(8.dp),
        ) {
            inside.take(previewIcons).chunked(2).forEach { row ->
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    row.forEach { app -> AppIcon(app, icons[app.key], 16.dp) }
                }
            }
        }
    }
}

@Composable
private fun AppTile(
    app: App,
    icon: ImageBitmap?,
    marked: Boolean?,
    item: DragItem.Apps,
    modifier: Modifier,
    onTap: () -> Unit,
) {
    Tile(app.name, modifier.testTag("app-${app.name}").dragSource(item).pressable(onTap)) {
        AppIcon(app, icon, 48.dp)
        if (marked != null) Mark(marked, Modifier.align(Alignment.TopEnd))
    }
}

@Composable
private fun Mark(marked: Boolean, modifier: Modifier) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .size(20.dp)
            .clip(pillShape)
            .background(if (marked) accentColor else keyBackground)
            .border(1.dp, if (marked) accentColor else dimColor, pillShape),
    ) {
        if (marked) BasicText("✓", style = captionStyle.copy(color = background, fontWeight = FontWeight.SemiBold))
    }
}

@Composable
private fun MoreTile(count: Int, onTap: () -> Unit) {
    Tile("more", Modifier.testTag("menu-more").pressable(onTap)) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier.size(48.dp).clip(controlShape).background(accentSoft),
        ) {
            BasicText("+$count", style = uiStyle.copy(color = accentColor, fontSize = 16.sp, fontWeight = FontWeight.SemiBold))
        }
    }
}
