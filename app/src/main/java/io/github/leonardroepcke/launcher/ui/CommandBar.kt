package io.github.leonardroepcke.launcher.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.leonardroepcke.launcher.core.barCommands
import io.github.leonardroepcke.launcher.core.openCommand

@Composable
fun CommandBar(onCommand: (String) -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(top = 8.dp, bottom = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        barCommands.forEach { command ->
            val primary = command == openCommand
            TextButton(command, "cmd-$command", primary, if (primary) 1.5f else 1f) { onCommand(command) }
        }
    }
}

@Composable
internal fun RowScope.TextButton(label: String, tag: String, primary: Boolean, weight: Float = 1f, onTap: () -> Unit) {
    val fill = if (primary) accentColor else keyBackground
    val textColor = if (primary) background else keyTextColor
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .weight(weight)
            .height(52.dp)
            .clip(controlShape)
            .background(fill)
            .border(1.dp, if (primary) accentColor else keyBorder, controlShape)
            .clickable(onClick = onTap)
            .testTag(tag),
    ) {
        BasicText(
            label,
            style = baseStyle.copy(color = textColor, fontSize = 14.sp, fontWeight = FontWeight.SemiBold),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}
