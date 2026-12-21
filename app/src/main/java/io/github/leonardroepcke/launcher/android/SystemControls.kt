package io.github.leonardroepcke.launcher.android

import android.app.NotificationManager
import android.bluetooth.BluetoothAdapter
import android.content.ActivityNotFoundException
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.media.AudioManager
import android.net.Uri
import android.net.wifi.WifiManager
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import io.github.leonardroepcke.launcher.core.ControlAction
import io.github.leonardroepcke.launcher.core.Controls
import io.github.leonardroepcke.launcher.core.Level
import io.github.leonardroepcke.launcher.core.LevelAction
import io.github.leonardroepcke.launcher.core.Switch
import io.github.leonardroepcke.launcher.core.targetPercent
import io.github.leonardroepcke.launcher.core.targetSwitch

private const val maxBrightness = 255

object Torch {
    @Volatile var on = false
        private set

    @Volatile private var watching = false

    @Volatile private var cachedCamera: Result<String?>? = null

    fun watch(context: Context) {
        if (watching) return
        watching = true
        val manager = context.applicationContext.getSystemService(CameraManager::class.java) ?: return
        manager.registerTorchCallback(object : CameraManager.TorchCallback() {
            override fun onTorchModeChanged(cameraId: String, enabled: Boolean) {
                on = enabled
            }
        }, Handler(Looper.getMainLooper()))
    }

    fun camera(context: Context): String? {
        cachedCamera?.let { return it.getOrNull() }
        return findTorchCamera(context).also { cachedCamera = Result.success(it) }
    }
}

fun readControls(context: Context): Controls = Controls(
    switches = Switch.entries.associateWith { readSwitch(context, it) },
    levels = Level.entries.associateWith { readLevel(context, it) },
)

private fun readSwitch(context: Context, switch: Switch): Boolean? = when (switch) {
    Switch.Wifi -> runCatching { context.getSystemService(WifiManager::class.java)?.isWifiEnabled }.getOrNull()
    Switch.Bluetooth -> runCatching { BluetoothAdapter.getDefaultAdapter()?.isEnabled }.getOrNull()
    Switch.Torch -> if (torchCamera(context) == null) null else Torch.on
    Switch.Dnd -> dndOn(context)
    Switch.Hotspot -> hotspotOn(context)
}

private fun readLevel(context: Context, level: Level): Int? = when (level) {
    Level.Brightness -> brightness(context)
    Level.Volume -> volume(context)
}

fun applyControl(context: Context, action: ControlAction): String = when (action) {
    is ControlAction.Flip -> flip(context, action)
    is LevelAction -> {
        val percent = targetPercent(action, readLevel(context, action.level))
        if (percent == null) "${action.level.label}: n/a" else setLevel(context, action.level, percent)
    }
}

private fun flip(context: Context, action: ControlAction.Flip): String {
    val current = readSwitch(context, action.switch)
    val on = targetSwitch(action, current)
    return when (action.switch) {
        Switch.Wifi -> openPanel(context, Intent(Settings.Panel.ACTION_WIFI), "wifi: opened panel")
        Switch.Bluetooth -> setBluetooth(context, on)
        Switch.Torch -> setTorch(context, on)
        Switch.Dnd -> setDnd(context, on)
        Switch.Hotspot -> openHotspotSettings(context)
    }
}

private fun stateWord(on: Boolean) = if (on) "on" else "off"

private fun openPanel(context: Context, intent: Intent, message: String): String {
    context.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    return message
}

private fun setBluetooth(context: Context, on: Boolean): String {
    val adapter = BluetoothAdapter.getDefaultAdapter() ?: return "bluetooth: n/a"
    val changed = runCatching { if (on) adapter.enable() else adapter.disable() }.getOrDefault(false)
    if (changed) return "bluetooth: ${stateWord(on)}"
    return openPanel(context, Intent(Settings.ACTION_BLUETOOTH_SETTINGS), "bluetooth: opened settings")
}

private fun torchCamera(context: Context): String? = Torch.camera(context)

private fun findTorchCamera(context: Context): String? {
    val manager = context.getSystemService(CameraManager::class.java) ?: return null
    return runCatching {
        manager.cameraIdList.firstOrNull {
            manager.getCameraCharacteristics(it).get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true
        }
    }.getOrNull()
}

private fun setTorch(context: Context, on: Boolean): String {
    val camera = torchCamera(context) ?: return "torch: n/a"
    val manager = context.getSystemService(CameraManager::class.java) ?: return "torch: n/a"
    return runCatching { manager.setTorchMode(camera, on) }.fold({ "torch: ${stateWord(on)}" }, { "torch: camera busy" })
}

private fun dndOn(context: Context): Boolean? {
    val manager = context.getSystemService(NotificationManager::class.java) ?: return null
    return manager.currentInterruptionFilter > NotificationManager.INTERRUPTION_FILTER_ALL
}

private fun setDnd(context: Context, on: Boolean): String {
    val manager = context.getSystemService(NotificationManager::class.java) ?: return "dnd: n/a"
    if (!manager.isNotificationPolicyAccessGranted) {
        val intent = Intent(Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS)
        return openPanel(context, intent, "dnd: allow do-not-disturb access, then try again")
    }
    val filter = if (on) NotificationManager.INTERRUPTION_FILTER_PRIORITY else NotificationManager.INTERRUPTION_FILTER_ALL
    manager.setInterruptionFilter(filter)
    return "dnd: ${stateWord(on)}"
}

private const val apStateAction = "android.net.wifi.WIFI_AP_STATE_CHANGED"
private const val apStateExtra = "wifi_state"
private const val apStateEnabled = 13
private const val apStateEnabling = 12

private val tetherScreens = listOf(
    "com.android.settings.TetherSettings",
    "com.android.settings.Settings\$TetherSettingsActivity",
)

private fun hotspotOn(context: Context): Boolean? = hotspotByReflection(context) ?: hotspotBySticky(context)

private fun hotspotByReflection(context: Context): Boolean? = runCatching {
    val manager = context.applicationContext.getSystemService(WifiManager::class.java)
    WifiManager::class.java.getMethod("isWifiApEnabled").invoke(manager) as? Boolean
}.getOrNull()

private fun hotspotBySticky(context: Context): Boolean? {
    val sticky = runCatching { context.registerReceiver(null, IntentFilter(apStateAction)) }.getOrNull() ?: return null
    val state = sticky.getIntExtra(apStateExtra, -1).takeIf { it >= 0 } ?: return null
    return state == apStateEnabled || state == apStateEnabling
}

private fun openHotspotSettings(context: Context): String {
    val opened = tetherScreens.any { tryStart(context, Intent().setComponent(ComponentName("com.android.settings", it))) }
    if (opened) return "hotspot: opened tethering settings"
    return openPanel(context, Intent(Settings.ACTION_WIRELESS_SETTINGS), "hotspot: opened wireless settings")
}

private fun tryStart(context: Context, intent: Intent): Boolean = try {
    context.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    true
} catch (failure: ActivityNotFoundException) {
    false
} catch (failure: SecurityException) {
    false
}

private fun brightness(context: Context): Int? =
    runCatching { Settings.System.getInt(context.contentResolver, Settings.System.SCREEN_BRIGHTNESS) }
        .getOrNull()
        ?.let { (it * 100 + maxBrightness / 2) / maxBrightness }

private fun volume(context: Context): Int? {
    val audio = context.getSystemService(AudioManager::class.java) ?: return null
    val max = audio.getStreamMaxVolume(AudioManager.STREAM_MUSIC).takeIf { it > 0 } ?: return null
    return (audio.getStreamVolume(AudioManager.STREAM_MUSIC) * 100 + max / 2) / max
}

private fun setLevel(context: Context, level: Level, percent: Int): String = when (level) {
    Level.Brightness -> setBrightness(context, percent)
    Level.Volume -> setVolume(context, percent)
}

private fun setBrightness(context: Context, percent: Int): String {
    if (!Settings.System.canWrite(context)) {
        val intent = Intent(Settings.ACTION_MANAGE_WRITE_SETTINGS, Uri.parse("package:${context.packageName}"))
        return openPanel(context, intent, "bright: allow modify system settings, then try again")
    }
    val resolver = context.contentResolver
    Settings.System.putInt(resolver, Settings.System.SCREEN_BRIGHTNESS_MODE, Settings.System.SCREEN_BRIGHTNESS_MODE_MANUAL)
    Settings.System.putInt(resolver, Settings.System.SCREEN_BRIGHTNESS, (percent * maxBrightness + 50) / 100)
    return "bright: $percent%"
}

private fun setVolume(context: Context, percent: Int): String {
    val audio = context.getSystemService(AudioManager::class.java) ?: return "vol: n/a"
    val max = audio.getStreamMaxVolume(AudioManager.STREAM_MUSIC)
    runCatching { audio.setStreamVolume(AudioManager.STREAM_MUSIC, (percent * max + 50) / 100, 0) }
        .onFailure { return "vol: blocked by do-not-disturb" }
    return "vol: ${volume(context) ?: percent}%"
}
