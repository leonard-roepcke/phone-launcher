package io.github.leonardroepcke.launcher.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.leonardroepcke.launcher.core.App

@Composable
fun Dock(apps: List<App>, icons: Map<String, ImageBitmap?>, onTap: (App) -> Unit) {
    if (apps.isEmpty()) return
    Row(
        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(top = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        apps.forEach { app ->
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier.size(52.dp).clip(controlShape).clickable { onTap(app) }.testTag("pin-${app.name}"),
            ) {
                AppIcon(app, icons[app.key], 40.dp)
            }
        }
    }
}

@Composable
internal fun AppIcon(app: App, icon: ImageBitmap?, size: Dp) {
    if (icon != null) {
        Image(icon, contentDescription = app.name, colorFilter = iconTint, modifier = Modifier.size(size))
        return
    }
    Box(Modifier.size(size).border(1.dp, keyBorder, controlShape), contentAlignment = Alignment.Center) {
        BasicText(app.name.take(1), style = baseStyle.copy(color = promptColor, fontSize = 18.sp))
    }
}
