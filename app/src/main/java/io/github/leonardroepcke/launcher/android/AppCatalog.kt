package io.github.leonardroepcke.launcher.android

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import androidx.compose.ui.graphics.ImageBitmap
import io.github.leonardroepcke.launcher.core.App
import io.github.leonardroepcke.launcher.core.decodeApps
import io.github.leonardroepcke.launcher.core.encodeApps
import java.io.File
import java.util.concurrent.atomic.AtomicBoolean
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

object AppCatalog {
    @OptIn(ExperimentalCoroutinesApi::class)
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO.limitedParallelism(1))
    private val currentApps = MutableStateFlow(emptyList<App>())
    private val currentIcons = MutableStateFlow(emptyMap<String, ImageBitmap?>())
    private val refreshPending = AtomicBoolean(false)
    private var started = false

    val apps: StateFlow<List<App>> = currentApps.asStateFlow()
    val icons: StateFlow<Map<String, ImageBitmap?>> = currentIcons.asStateFlow()

    fun start(context: Context) {
        if (started) return
        started = true
        val appContext = context.applicationContext
        currentApps.value = readOrNull(cacheFile(appContext))?.let(::decodeApps).orEmpty()
        appContext.registerReceiver(PackageReceiver, packageFilter())
        refresh(appContext)
    }

    fun refresh(context: Context) {
        refreshPending.set(true)
        val appContext = context.applicationContext
        scope.launch {
            if (!refreshPending.getAndSet(false)) return@launch
            val fresh = loadApps(appContext)
            if (fresh == currentApps.value) return@launch
            currentApps.value = fresh
            DiskWriter.writeLater(cacheFile(appContext)) { encodeApps(fresh) }
        }
    }

    fun loadIcons(context: Context, wanted: List<App>, sizePx: Int) {
        val appContext = context.applicationContext
        scope.launch {
            val missing = wanted.filter { it.key !in currentIcons.value }
            if (missing.isEmpty()) return@launch
            val loaded = missing.associate { it.key to loadIcon(appContext, it, sizePx) }
            currentIcons.value = currentIcons.value + loaded
        }
    }

    private fun forgetIcons(packageName: String?) {
        scope.launch {
            currentIcons.value = currentIcons.value.filterKeys { packageName == null || !it.startsWith("$packageName/") }
        }
    }

    private fun cacheFile(context: Context): File = File(context.filesDir, "apps.tsv")

    private fun packageFilter(): IntentFilter = IntentFilter().apply {
        addAction(Intent.ACTION_PACKAGE_ADDED)
        addAction(Intent.ACTION_PACKAGE_REMOVED)
        addAction(Intent.ACTION_PACKAGE_CHANGED)
        addAction(Intent.ACTION_PACKAGE_REPLACED)
        addDataScheme("package")
    }

    private object PackageReceiver : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            forgetIcons(intent.data?.schemeSpecificPart)
            refresh(context)
        }
    }
}
