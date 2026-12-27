package io.github.leonardroepcke.launcher.ui

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.leonardroepcke.launcher.core.App
import io.github.leonardroepcke.launcher.core.DragItem
import io.github.leonardroepcke.launcher.core.DropTarget
import io.github.leonardroepcke.launcher.core.dockPreview
import io.github.leonardroepcke.launcher.core.dockSlotAt

internal const val liftedAlpha = 0.25f

@Composable
fun Dock(dock: List<App>, icons: Map<String, ImageBitmap?>, onTap: (App) -> Unit) {
    val drag = LocalDrag.current
    val dragged = drag.item as? DragItem.Apps
    val shown = dockPreview(dock, dragged, drag.hovered)
    val over = drag.hovered is DropTarget.DockSlot
    BoxWithConstraints(
        contentAlignment = Alignment.CenterStart,
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 8.dp)
            .height(64.dp)
            .dropTargetAt { DropTarget.DockSlot(dockSlotAt(it, dock, dragged)) }
            .clip(controlShape)
            .background(if (over) accentSoft else keyBackground)
            .border(1.dp, if (dragged != null) accentColor else keyBorder, controlShape)
            .testTag("dock"),
    ) {
        if (shown.isEmpty()) {
            BasicText(if (dragged == null) "your dock: hold an app and drop it here" else "drop here to pin", style = captionStyle, modifier = Modifier.align(Alignment.Center))
        }
        val slotWidth = maxWidth / shown.size.coerceAtLeast(1)
        shown.forEachIndexed { index, app ->
            key(app.key) { DockItem(app, icons[app.key], slotWidth, index, dragged?.apps.orEmpty(), onTap) }
        }
    }
}

@Composable
private fun DockItem(app: App, icon: ImageBitmap?, slotWidth: Dp, index: Int, lifted: List<App>, onTap: (App) -> Unit) {
    val left by animateDpAsState(slotWidth * index, tween(fastMillis), label = "slot")
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .offset(x = left)
            .width(slotWidth)
            .fillMaxHeight()
            .testTag("pin-${app.name}")
            .dragSource(DragItem.Apps(listOf(app), fromDock = true))
            .pressable { onTap(app) }
            .alpha(if (app in lifted) liftedAlpha else 1f),
    ) {
        AppIcon(app, icon, if (slotWidth < 48.dp) 34.dp else 42.dp)
    }
}

@Composable
internal fun AppIcon(app: App, icon: ImageBitmap?, size: Dp) {
    if (icon != null) {
        Image(icon, contentDescription = app.name, colorFilter = iconTint, modifier = Modifier.size(size))
        return
    }
    Box(Modifier.size(size).border(1.dp, keyBorder, controlShape), contentAlignment = Alignment.Center) {
        BasicText(app.name.take(1), style = uiStyle.copy(color = accentColor, fontSize = (size.value * 0.45f).sp))
    }
}
