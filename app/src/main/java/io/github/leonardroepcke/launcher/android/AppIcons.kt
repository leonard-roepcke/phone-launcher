package io.github.leonardroepcke.launcher.android

import android.content.ComponentName
import android.content.Context
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.core.graphics.drawable.toBitmap
import io.github.leonardroepcke.launcher.core.App

fun loadIcon(context: Context, app: App, sizePx: Int): ImageBitmap? = runCatching {
    val component = ComponentName(app.packageName, app.activityName)
    context.packageManager.getActivityIcon(component).toBitmap(sizePx, sizePx).asImageBitmap()
}.getOrNull()
