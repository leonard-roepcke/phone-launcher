package io.github.leonardroepcke.launcher.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.leonardroepcke.launcher.core.App
import io.github.leonardroepcke.launcher.core.Config
import io.github.leonardroepcke.launcher.core.DragItem
import io.github.leonardroepcke.launcher.core.DropTarget
import io.github.leonardroepcke.launcher.core.appCount
import io.github.leonardroepcke.launcher.core.appsIn
import io.github.leonardroepcke.launcher.core.dockApps
import io.github.leonardroepcke.launcher.core.dockEnd
import io.github.leonardroepcke.launcher.core.dropFolders
import io.github.leonardroepcke.launcher.core.folderLabel
import io.github.leonardroepcke.launcher.core.folderOf
import io.github.leonardroepcke.launcher.core.leafOf
import io.github.leonardroepcke.launcher.core.maxPinned
import io.github.leonardroepcke.launcher.core.parentOf
import io.github.leonardroepcke.launcher.core.sortedFolders
import io.github.leonardroepcke.launcher.core.topLevel

private const val dropColumns = 3
private const val hoverScale = 1.05f

private data class DropCell(val target: DropTarget, val label: String, val caption: String, val current: Boolean = false)

@Composable
internal fun DropGrid(item: DragItem, config: Config, apps: List<App>, modifier: Modifier, onTap: (DropTarget) -> Unit) {
    val cells = remember(item, config, apps) { dropCells(item, config, apps) }
    val gridState = rememberLazyGridState()
    LazyVerticalGrid(
        columns = GridCells.Fixed(dropColumns),
        state = gridState,
        modifier = modifier.scrollsWhileDragging(gridState),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        items(cells) { cell -> DropTile(cell) { onTap(cell.target) } }
    }
}

@Composable
internal fun RemoveGrid(config: Config, apps: List<App>, modifier: Modifier, onTap: (String) -> Unit) {
    LazyVerticalGrid(
        columns = GridCells.Fixed(dropColumns),
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        items(sortedFolders(config)) { folder ->
            val cell = DropCell(DropTarget.Into(folder), "× ${folderLabel(leafOf(folder))}", captionOf(folder, null, config, apps))
            DropTile(cell, errorColor) { onTap(folder) }
        }
    }
}

private fun dropCells(item: DragItem, config: Config, apps: List<App>): List<DropCell> {
    val home = (item as? DragItem.Apps)?.apps?.map { folderOf(config, it) }?.distinct()?.singleOrNull()
    val folders = dropFolders(item, config).map { folder ->
        DropCell(DropTarget.Into(folder), folderLabel(leafOf(folder)), captionOf(folder, home, config, apps), folder == home)
    }
    val extras = when (item) {
        is DragItem.Apps -> listOf(DropCell(DropTarget.NewFolder, "+ new", "folder"))
        is DragItem.Folder -> listOf(
            DropCell(DropTarget.Rename, "rename", "this folder"),
            DropCell(DropTarget.Delete, "delete", "asks first"),
        )
    }
    return folders + dockCells(item, config, apps) + extras
}

private fun dockCells(item: DragItem, config: Config, apps: List<App>): List<DropCell> {
    val app = (item as? DragItem.Apps)?.apps?.singleOrNull() ?: return emptyList()
    val dock = dockApps(config, apps)
    val pinned = app in dock
    val caption = if (pinned) "is here now" else "${dock.size} of $maxPinned"
    return listOf(DropCell(DropTarget.DockSlot(dockEnd), "dock/", caption, pinned))
}

private fun captionOf(folder: String, home: String?, config: Config, apps: List<App>): String = when {
    folder == topLevel -> "top level"
    folder == home -> "is here now"
    parentOf(folder) != topLevel -> "in ${folderLabel(parentOf(folder))}"
    else -> appCount(appsIn(config, apps, folder).size)
}

@Composable
private fun DropTile(cell: DropCell, color: Color = keyTextColor, onTap: () -> Unit) {
    val hovered = LocalDrag.current.hovered == cell.target
    val fill by animateColorAsState(if (hovered) accentColor else background, tween(fastMillis), label = "drop")
    val scale = animateFloatAsState(if (hovered) hoverScale else 1f, tween(fastMillis), label = "hover")
    val border = if (hovered || cell.current) accentColor else keyBorder
    Column(
        verticalArrangement = Arrangement.Center,
        modifier = Modifier
            .fillMaxWidth()
            .height(60.dp)
            .dropTarget(cell.target)
            .testTag("drop-${cell.label}")
            .graphicsLayer {
                scaleX = scale.value
                scaleY = scale.value
            }
            .pressable(onTap)
            .clip(controlShape)
            .background(fill)
            .border(1.dp, border, controlShape)
            .padding(horizontal = 12.dp),
    ) {
        val ink = if (hovered) background else color
        BasicText(
            cell.label,
            style = uiStyle.copy(color = ink, fontWeight = FontWeight.SemiBold),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        BasicText(
            cell.caption,
            style = captionStyle.copy(color = if (hovered) background else dimColor),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun Modifier.scrollsWhileDragging(gridState: LazyGridState): Modifier {
    val drag = LocalDrag.current
    val place = remember { arrayOfNulls<LayoutCoordinates>(1) }
    val edge = with(LocalDensity.current) { 56.dp.toPx() }
    val dragging = drag.item != null
    LaunchedEffect(dragging) {
        while (dragging) {
            withFrameNanos { }
            val bounds = place[0]?.takeIf { it.isAttached }?.boundsInRoot() ?: continue
            val speed = edgeSpeed(drag.position, bounds, edge)
            if (speed != 0f && gridState.scrollBy(speed) != 0f) drag.refresh()
        }
    }
    return onGloballyPositioned { place[0] = it }
}

private fun edgeSpeed(point: Offset, bounds: Rect, edge: Float): Float = when {
    !bounds.contains(point) -> 0f
    point.y < bounds.top + edge -> -(bounds.top + edge - point.y) / 4
    point.y > bounds.bottom - edge -> (point.y - bounds.bottom + edge) / 4
    else -> 0f
}
