package io.github.leonardroepcke.launcher.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import kotlin.math.abs
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.leonardroepcke.launcher.core.App
import io.github.leonardroepcke.launcher.core.MediaAction
import io.github.leonardroepcke.launcher.core.NowPlaying
import io.github.leonardroepcke.launcher.core.nowPlayingLine

data class TopBarState(val status: String, val nowPlaying: NowPlaying?, val notice: String?)

data class DockIcon(val app: App, val icon: ImageBitmap?)

private val terminalTint = ColorFilter.colorMatrix(
    ColorMatrix(
        floatArrayOf(
            0.087f, 0.170f, 0.033f, 0f, 0f,
            0.289f, 0.566f, 0.110f, 0f, 0f,
            0.045f, 0.088f, 0.017f, 0f, 0f,
            0f, 0f, 0f, 1f, 0f,
        ),
    ),
)

@Composable
fun TopBar(bar: TopBarState, onNoticeTap: () -> Unit, onMedia: (MediaAction) -> Unit, onSwipe: (Boolean) -> Unit) {
    val threshold = with(LocalDensity.current) { 40.dp.toPx() }
    var dragged by remember { mutableFloatStateOf(0f) }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("top-bar")
            .pointerInput(Unit) {
                detectVerticalDragGestures(
                    onDragStart = { dragged = 0f },
                    onDragEnd = { if (abs(dragged) > threshold) onSwipe(dragged > 0) },
                    onVerticalDrag = { _, amount -> dragged += amount },
                )
            },
    ) {
        BasicText(bar.status, style = baseStyle.copy(color = dimColor), modifier = Modifier.testTag("status"))
        bar.nowPlaying?.let { MediaLine(it, onMedia) }
        bar.notice?.let { NoticeLine(it, onNoticeTap) }
        Box(Modifier.padding(vertical = 4.dp).fillMaxWidth().height(1.dp).background(dimColor))
    }
}

@Composable
private fun MediaLine(nowPlaying: NowPlaying, onMedia: (MediaAction) -> Unit) {
    Row(modifier = Modifier.fillMaxWidth().padding(top = 2.dp), verticalAlignment = Alignment.CenterVertically) {
        BasicText(
            nowPlayingLine(nowPlaying),
            style = baseStyle.copy(color = promptColor),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f).testTag("media"),
        )
        MediaButton("|<", "media-previous") { onMedia(MediaAction.Previous) }
        MediaButton(if (nowPlaying.playing) "||" else "|>", "media-toggle") { onMedia(MediaAction.Toggle) }
        MediaButton(">|", "media-next") { onMedia(MediaAction.Next) }
    }
}

@Composable
private fun MediaButton(label: String, tag: String, onTap: () -> Unit) {
    BasicText(
        "[$label]",
        style = baseStyle.copy(color = promptColor),
        modifier = Modifier.clickable(onClick = onTap).padding(horizontal = 6.dp, vertical = 2.dp).testTag(tag),
    )
}

@Composable
private fun NoticeLine(text: String, onTap: () -> Unit) {
    BasicText(
        text,
        style = baseStyle.copy(color = outputColor),
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = Modifier.fillMaxWidth().clickable(onClick = onTap).padding(top = 2.dp).testTag("notice"),
    )
}

@Composable
fun Dock(icons: List<DockIcon>, onTap: (App) -> Unit) {
    if (icons.isEmpty()) return
    Row(
        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(top = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        icons.forEach { DockButton(it, onTap) }
    }
}

@Composable
private fun DockButton(dockIcon: DockIcon, onTap: (App) -> Unit) {
    val modifier = Modifier
        .size(40.dp)
        .clickable { onTap(dockIcon.app) }
        .testTag("pin-${dockIcon.app.name}")
    val icon = dockIcon.icon
    if (icon != null) {
        Image(icon, contentDescription = dockIcon.app.name, colorFilter = terminalTint, modifier = modifier)
        return
    }
    Box(modifier.border(1.dp, keyBorder), contentAlignment = Alignment.Center) {
        BasicText(dockIcon.app.name.take(1), style = baseStyle.copy(color = promptColor, fontSize = 18.sp))
    }
}
