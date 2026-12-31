package io.github.leonardroepcke.launcher.android

import android.content.ActivityNotFoundException
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.net.Uri
import android.provider.Settings
import io.github.leonardroepcke.launcher.core.App
import io.github.leonardroepcke.launcher.core.QuickLink

fun launchApp(context: Context, app: App): Boolean {
    val intent = Intent(Intent.ACTION_MAIN)
        .addCategory(Intent.CATEGORY_LAUNCHER)
        .setComponent(ComponentName(app.packageName, app.activityName))
        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED)
    return try {
        context.startActivity(intent)
        true
    } catch (error: ActivityNotFoundException) {
        false
    } catch (error: SecurityException) {
        false
    }
}

fun openLink(context: Context, link: QuickLink): Boolean = try {
    val intent = Intent(Intent.ACTION_VIEW, Uri.parse(link.uri)).setPackage(link.packageName)
    context.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    true
} catch (error: ActivityNotFoundException) {
    false
} catch (error: SecurityException) {
    false
}

fun uninstallApp(context: Context, app: App): Boolean = runCatching {
    val info = context.packageManager.getApplicationInfo(app.packageName, 0)
    val preinstalled = info.flags and ApplicationInfo.FLAG_SYSTEM != 0
    val action = if (preinstalled) Settings.ACTION_APPLICATION_DETAILS_SETTINGS else Intent.ACTION_DELETE
    context.startActivity(Intent(action, Uri.parse("package:${app.packageName}")).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
}.isSuccess
