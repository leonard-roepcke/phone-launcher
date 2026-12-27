package io.github.leonardroepcke.launcher.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import io.github.leonardroepcke.launcher.core.DragItem
import io.github.leonardroepcke.launcher.core.DropTarget
import io.github.leonardroepcke.launcher.core.dragLabel
import io.github.leonardroepcke.launcher.core.folderLabel

private const val smallestGhost = 0.4f

@Composable
internal fun Ghost(controller: DragController, icons: Map<String, ImageBitmap?>) {
    val item = controller.ghost ?: return
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp),
        modifier = Modifier.followFinger(controller).testTag("ghost"),
    ) {
        BasicText(
            dragLabel(item) + controller.hovered?.let { " → ${targetLabel(it)}" }.orEmpty(),
            style = uiStyle.copy(color = background, fontWeight = FontWeight.SemiBold),
            maxLines = 1,
            modifier = Modifier.clip(pillShape).background(accentColor).padding(horizontal = 12.dp, vertical = 6.dp),
        )
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .shadow(12.dp, controlShape)
                .background(keyBackground, controlShape)
                .border(1.dp, accentColor, controlShape)
                .size(64.dp),
        ) {
            GhostIcon(item, icons)
        }
    }
}

@Composable
private fun GhostIcon(item: DragItem, icons: Map<String, ImageBitmap?>) {
    when (item) {
        is DragItem.Apps -> item.apps.firstOrNull()?.let { AppIcon(it, icons[it.key], 48.dp) }
        is DragItem.Folder -> BasicText("/", style = titleStyle.copy(color = accentColor))
    }
}

private fun targetLabel(target: DropTarget): String = when (target) {
    is DropTarget.Into -> folderLabel(target.folder)
    is DropTarget.DockSlot -> "dock"
    DropTarget.NewFolder -> "new folder"
    DropTarget.OffDock -> "unpin"
    DropTarget.Rename -> "rename"
    DropTarget.Delete -> "delete"
}

private fun Modifier.followFinger(controller: DragController): Modifier = layout { measurable, constraints ->
    val placeable = measurable.measure(constraints.copy(minWidth = 0, minHeight = 0))
    layout(constraints.maxWidth, constraints.maxHeight) {
        val widest = (constraints.maxWidth - placeable.width).coerceAtLeast(0)
        val left = (controller.position.x.toInt() - placeable.width / 2).coerceIn(0, widest)
        val top = (controller.position.y.toInt() - placeable.height).coerceAtLeast(0)
        placeable.placeWithLayer(left, top) {
            val scale = smallestGhost + (1f - smallestGhost) * controller.presence
            scaleX = scale
            scaleY = scale
            alpha = controller.presence
        }
    }
}
