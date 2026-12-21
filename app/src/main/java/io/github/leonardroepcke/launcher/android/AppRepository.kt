package io.github.leonardroepcke.launcher.android

import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import io.github.leonardroepcke.launcher.core.App
import io.github.leonardroepcke.launcher.core.guessCategory
import io.github.leonardroepcke.launcher.core.withUniqueNames

fun loadApps(context: Context): List<App> {
    val packageManager = context.packageManager
    val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
    return packageManager.queryIntentActivities(intent, 0)
        .map { info ->
            App(
                label = info.loadLabel(packageManager).toString(),
                packageName = info.activityInfo.packageName,
                activityName = info.activityInfo.name,
                category = guessCategory(systemCategory(info.activityInfo.applicationInfo), info.activityInfo.packageName),
            )
        }
        .filter { it.packageName != context.packageName }
        .let(::withUniqueNames)
}

private fun systemCategory(info: ApplicationInfo): String? = when (info.category) {
    ApplicationInfo.CATEGORY_GAME -> "games"
    ApplicationInfo.CATEGORY_PRODUCTIVITY -> "work"
    ApplicationInfo.CATEGORY_SOCIAL -> "social"
    ApplicationInfo.CATEGORY_AUDIO, ApplicationInfo.CATEGORY_VIDEO, ApplicationInfo.CATEGORY_IMAGE -> "media"
    ApplicationInfo.CATEGORY_MAPS -> "travel"
    ApplicationInfo.CATEGORY_NEWS -> "news"
    else -> null
}
