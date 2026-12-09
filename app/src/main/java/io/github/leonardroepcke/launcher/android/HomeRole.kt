package io.github.leonardroepcke.launcher.android

import android.app.role.RoleManager
import android.content.Context
import android.content.Intent
import android.provider.Settings

private const val preferencesName = "home-role"
private const val pendingKey = "request-pending"

fun isDefaultHome(context: Context): Boolean {
    val roleManager = context.getSystemService(RoleManager::class.java) ?: return false
    return roleManager.isRoleAvailable(RoleManager.ROLE_HOME) && roleManager.isRoleHeld(RoleManager.ROLE_HOME)
}

fun homeRoleIntent(context: Context): Intent {
    val roleManager = context.getSystemService(RoleManager::class.java)
    if (roleManager != null && roleManager.isRoleAvailable(RoleManager.ROLE_HOME)) {
        return roleManager.createRequestRoleIntent(RoleManager.ROLE_HOME)
    }
    return Intent(Settings.ACTION_HOME_SETTINGS)
}

fun markHomeRequestPending(context: Context) {
    context.getSharedPreferences(preferencesName, Context.MODE_PRIVATE).edit().putBoolean(pendingKey, true).commit()
}

fun takeHomeRequestPending(context: Context): Boolean {
    val preferences = context.getSharedPreferences(preferencesName, Context.MODE_PRIVATE)
    val pending = preferences.getBoolean(pendingKey, false)
    if (pending) preferences.edit().putBoolean(pendingKey, false).commit()
    return pending
}
