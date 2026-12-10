package io.github.leonardroepcke.launcher.android

import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent

@SuppressLint("DiscouragedApi", "InternalInsetResource")
fun statusBarHeightPx(context: Context): Int {
    val id = context.resources.getIdentifier("status_bar_height", "dimen", "android")
    return if (id == 0) 0 else context.resources.getDimensionPixelSize(id)
}

@SuppressLint("WrongConstant")
fun collapseShade(context: Context) {
    @Suppress("DEPRECATION")
    runCatching { context.sendBroadcast(Intent(Intent.ACTION_CLOSE_SYSTEM_DIALOGS)) }
    runCatching {
        val service = context.getSystemService("statusbar")
        Class.forName("android.app.StatusBarManager").getMethod("collapsePanels").invoke(service)
    }
}
