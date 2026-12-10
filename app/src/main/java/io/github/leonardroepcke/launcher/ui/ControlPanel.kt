package io.github.leonardroepcke.launcher.ui

import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import io.github.leonardroepcke.launcher.core.ControlAction
import io.github.leonardroepcke.launcher.core.Controls
import io.github.leonardroepcke.launcher.core.Level
import io.github.leonardroepcke.launcher.core.Switch
import io.github.leonardroepcke.launcher.core.levelStep
import io.github.leonardroepcke.launcher.core.meter
import io.github.leonardroepcke.launcher.core.switchLine

@Composable
fun ControlPanel(controls: Controls, onControl: (ControlAction) -> Unit, onClose: () -> Unit) {
    Column(
        modifier = Modifier.fillMaxWidth().border(1.dp, keyBorder).padding(8.dp).testTag("control-panel"),
    ) {
        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            BasicText("~ $ ctl", style = baseStyle.copy(color = promptColor), modifier = Modifier.weight(1f))
            PanelButton("[close]", "ctl-close", onClose)
        }
        Switch.entries.chunked(2).forEach { pair ->
            Row(modifier = Modifier.fillMaxWidth()) {
                pair.forEach { switch -> SwitchCell(switch, controls.switches[switch], onControl, Modifier.weight(1f)) }
            }
        }
        Level.entries.forEach { LevelRow(it, controls.levels[it], onControl) }
    }
}

@Composable
private fun SwitchCell(switch: Switch, value: Boolean?, onControl: (ControlAction) -> Unit, modifier: Modifier) {
    val color = if (value == true) promptColor else outputColor
    BasicText(
        switchLine(switch, value),
        style = baseStyle.copy(color = color),
        modifier = modifier
            .clickable { onControl(ControlAction.Flip(switch, null)) }
            .padding(vertical = 10.dp)
            .testTag("ctl-${switch.label}"),
    )
}

@Composable
private fun LevelRow(level: Level, percent: Int?, onControl: (ControlAction) -> Unit) {
    Row(modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        BasicText(
            "${level.label.padEnd(6)} ${meter(percent)}",
            style = baseStyle,
            modifier = Modifier.weight(1f).testTag("ctl-${level.label}"),
        )
        PanelButton("[-]", "ctl-${level.label}-down") { onControl(ControlAction.Step(level, -levelStep)) }
        PanelButton("[+]", "ctl-${level.label}-up") { onControl(ControlAction.Step(level, levelStep)) }
    }
}

@Composable
private fun PanelButton(label: String, tag: String, onTap: () -> Unit) {
    BasicText(
        label,
        style = baseStyle.copy(color = promptColor),
        modifier = Modifier.clickable(onClick = onTap).padding(horizontal = 8.dp, vertical = 6.dp).testTag(tag),
    )
}
