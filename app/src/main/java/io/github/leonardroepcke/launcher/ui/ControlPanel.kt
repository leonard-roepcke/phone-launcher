package io.github.leonardroepcke.launcher.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.drag
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import io.github.leonardroepcke.launcher.core.ControlAction
import io.github.leonardroepcke.launcher.core.Controls
import io.github.leonardroepcke.launcher.core.Level
import io.github.leonardroepcke.launcher.core.Switch
import io.github.leonardroepcke.launcher.core.percentAt
import io.github.leonardroepcke.launcher.core.percentText
import io.github.leonardroepcke.launcher.core.stateText
import kotlinx.coroutines.delay

private const val previewMillis = 1500L

@Composable
fun ControlPanel(controls: Controls, onControl: (ControlAction) -> Unit, onClose: () -> Unit) {
    Column(
        modifier = Modifier.fillMaxWidth().padding(top = 8.dp).panel().testTag("control-panel"),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        PanelHeader("control center", onClose, "ctl-close")
        Switch.entries.chunked(3).forEach { row ->
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                row.forEach { switch -> SwitchTile(switch, controls.switches[switch], onControl, Modifier.weight(1f)) }
                repeat(3 - row.size) { Spacer(Modifier.weight(1f)) }
            }
        }
        Level.entries.forEach { level -> LevelSlider(level, controls.levels[level]) { onControl(ControlAction.Set(level, it)) } }
    }
}

@Composable
private fun SwitchTile(switch: Switch, value: Boolean?, onControl: (ControlAction) -> Unit, modifier: Modifier) {
    val on = value == true
    val fill by animateColorAsState(if (on) accentSoft else background, tween(fastMillis), label = "switch")
    Column(
        modifier = modifier
            .testTag("ctl-${switch.label}")
            .pressable { onControl(ControlAction.Flip(switch, null)) }
            .clip(controlShape)
            .background(fill)
            .border(1.dp, if (on) accentColor else keyBorder, controlShape)
            .padding(horizontal = 12.dp, vertical = 10.dp),
    ) {
        BasicText(switch.label, style = uiStyle.copy(fontWeight = FontWeight.SemiBold), maxLines = 1)
        BasicText(stateText(value), style = captionStyle.copy(color = if (on) accentColor else dimColor))
    }
}

@Composable
private fun LevelSlider(level: Level, percent: Int?, onSet: (Int) -> Unit) {
    var preview by remember { mutableStateOf<Int?>(null) }
    var holding by remember { mutableStateOf(false) }
    val currentOnSet by rememberUpdatedState(onSet)
    val shown = preview ?: percent
    val fraction = animateFloatAsState((shown ?: 0) / 100f, tween(fastMillis), label = "level")
    val fill = accentSoft
    LaunchedEffect(holding) {
        if (holding) return@LaunchedEffect
        delay(previewMillis)
        preview = null
    }
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .height(48.dp)
            .testTag("ctl-${level.label}")
            .clip(controlShape)
            .background(background)
            .drawBehind { drawRect(fill, size = Size(size.width * fraction.value, size.height)) }
            .border(1.dp, keyBorder, controlShape)
            .pointerInput(level) {
                awaitEachGesture {
                    val down = awaitFirstDown()
                    holding = true
                    preview = percentAt(down.position.x / size.width)
                    val finished = drag(down.id) { change ->
                        change.consume()
                        preview = percentAt(change.position.x / size.width)
                    }
                    holding = false
                    if (finished) preview?.let(currentOnSet)
                }
            }
            .padding(horizontal = 12.dp),
    ) {
        BasicText(level.label, style = uiStyle.copy(fontWeight = FontWeight.SemiBold), modifier = Modifier.weight(1f))
        BasicText(percentText(shown), style = uiStyle.copy(color = accentColor, fontFeatureSettings = "tnum"))
    }
}
