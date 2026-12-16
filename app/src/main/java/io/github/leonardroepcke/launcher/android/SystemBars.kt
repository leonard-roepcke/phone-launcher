package io.github.leonardroepcke.launcher.android

import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.enableEdgeToEdge
import io.github.leonardroepcke.launcher.core.Palette
import io.github.leonardroepcke.launcher.core.isLight

fun applySystemBars(activity: ComponentActivity, palette: Palette) {
    val color = palette.background.toInt()
    val style = if (isLight(palette)) SystemBarStyle.light(color, color) else SystemBarStyle.dark(color)
    activity.enableEdgeToEdge(statusBarStyle = style, navigationBarStyle = style)
}
