package io.github.leonardroepcke.launcher.android

import android.content.Context
import android.content.Intent
import io.github.leonardroepcke.launcher.core.App

fun loadApps(context: Context): List<App> {
    val packageManager = context.packageManager
    val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
    return packageManager.queryIntentActivities(intent, 0)
        .map { info ->
            App(
                label = info.loadLabel(packageManager).toString(),
                packageName = info.activityInfo.packageName,
                activityName = info.activityInfo.name,
            )
        }
        .filter { it.packageName != context.packageName }
}
