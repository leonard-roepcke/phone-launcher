package io.github.leonardroepcke.launcher

import android.content.ActivityNotFoundException
import android.content.Intent
import android.content.res.Configuration
import android.os.Bundle
import android.view.KeyEvent
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.graphics.ImageBitmap
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import io.github.leonardroepcke.launcher.android.AppCatalog
import io.github.leonardroepcke.launcher.android.NoticeHub
import io.github.leonardroepcke.launcher.android.Torch
import io.github.leonardroepcke.launcher.android.applyControl
import io.github.leonardroepcke.launcher.android.applySystemBars
import io.github.leonardroepcke.launcher.android.callPermissions
import io.github.leonardroepcke.launcher.android.hasNoticeAccess
import io.github.leonardroepcke.launcher.android.askFallow
import io.github.leonardroepcke.launcher.android.homeRoleIntent
import io.github.leonardroepcke.launcher.android.isDefaultHome
import io.github.leonardroepcke.launcher.android.keyOf
import io.github.leonardroepcke.launcher.android.launchApp
import io.github.leonardroepcke.launcher.android.loadConfig
import io.github.leonardroepcke.launcher.android.loadSession
import io.github.leonardroepcke.launcher.android.markHomeRequestPending
import io.github.leonardroepcke.launcher.android.noticeAccessIntent
import io.github.leonardroepcke.launcher.android.placeCall
import io.github.leonardroepcke.launcher.android.readControls
import io.github.leonardroepcke.launcher.android.saveConfig
import io.github.leonardroepcke.launcher.android.saveSession
import io.github.leonardroepcke.launcher.android.takeHomeRequestPending
import io.github.leonardroepcke.launcher.android.toNotice
import io.github.leonardroepcke.launcher.core.App
import io.github.leonardroepcke.launcher.core.Category
import io.github.leonardroepcke.launcher.core.ControlAction
import io.github.leonardroepcke.launcher.core.Effect
import io.github.leonardroepcke.launcher.core.Event
import io.github.leonardroepcke.launcher.core.Line
import io.github.leonardroepcke.launcher.core.Menu
import io.github.leonardroepcke.launcher.core.Recall
import io.github.leonardroepcke.launcher.core.Session
import io.github.leonardroepcke.launcher.core.State
import io.github.leonardroepcke.launcher.core.categoriesOf
import io.github.leonardroepcke.launcher.core.contactsHint
import io.github.leonardroepcke.launcher.core.dockApps
import io.github.leonardroepcke.launcher.core.output
import io.github.leonardroepcke.launcher.core.reduce
import io.github.leonardroepcke.launcher.core.themeOf
import io.github.leonardroepcke.launcher.ui.AppMenu
import io.github.leonardroepcke.launcher.ui.TerminalScreen
import io.github.leonardroepcke.launcher.ui.TerminalTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private const val controlRefreshMillis = 1000L
private const val dockIconDp = 40

@OptIn(ExperimentalCoroutinesApi::class)
private val controlDispatcher = Dispatchers.IO.limitedParallelism(1)
private val fallowDispatcher = Dispatchers.IO.limitedParallelism(1)

class MainActivity : ComponentActivity() {
    private var state by mutableStateOf(State())
    private var apps by mutableStateOf(emptyList<App>())
    private var icons by mutableStateOf(emptyMap<String, ImageBitmap?>())
    private var noticeJob: Job? = null

    private var awaitingHomeResult = false

    private val homeRequest = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) {
        awaitingHomeResult = false
        reportPendingHomeRequest()
    }

    private val callRequest = registerForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {}

    override fun onCreate(savedInstanceState: Bundle?) {
        val config = loadConfig(this)
        applySystemBars(this, themeOf(config).palette)
        super.onCreate(savedInstanceState)
        AppCatalog.start(this)
        apps = AppCatalog.apps.value
        val session = loadSession(this, config)
        state = state.copy(config = config, history = session.history, cwd = session.cwd, recall = Recall(session.recall))
        setContent { Content() }
        window.decorView.post { Torch.watch(this) }
        collectWhileStarted()
        if (savedInstanceState == null && !isDefaultHome(this)) requestHome()
    }

    @Composable
    private fun Content() {
        BackHandler { dispatch(Event.BackPressed) }
        val dock = remember(state.config, apps) { dockApps(state.config, apps) }
        val categories = remember(state.config, apps) { categoriesOf(apps, state.config) }
        val wanted = remember(dock, categories, state.menu) { dock + categories.flatMap { it.top } + expandedApps(categories) }
        LaunchedEffect(wanted, icons) {
            AppCatalog.loadIcons(this@MainActivity, wanted, (dockIconDp * resources.displayMetrics.density).toInt())
        }
        TerminalTheme(themeOf(state.config)) {
            TerminalScreen(state, AppMenu(dock, categories, icons), apps, ::dispatch)
        }
    }

    private fun expandedApps(categories: List<Category>): List<App> {
        val menu = state.menu as? Menu.Apps ?: return emptyList()
        return if (menu.expanded) categories.find { it.name == menu.category }?.all.orEmpty() else emptyList()
    }

    private fun collectWhileStarted() {
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                launch { AppCatalog.apps.collect { apps = it } }
                launch { AppCatalog.icons.collect { icons = it } }
                launch { NoticeHub.notifications.collect { refreshNotices() } }
                launch { snapshotFlow { state.panelOpen }.collectLatest { open -> if (open) keepControlsFresh() } }
            }
        }
    }

    private suspend fun keepControlsFresh() {
        while (true) {
            refreshControls()
            delay(controlRefreshMillis)
        }
    }

    private suspend fun refreshControls() {
        val controls = withContext(controlDispatcher) { readControls(applicationContext) }
        if (controls != state.controls) dispatch(Event.ControlsChanged(controls))
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        dispatch(Event.HomePressed)
    }

    override fun onResume() {
        super.onResume()
        if (!awaitingHomeResult) reportPendingHomeRequest()
    }

    override fun onStop() {
        super.onStop()
        currentFocus?.clearFocus()
    }

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        AppCatalog.refresh(this)
    }

    private fun refreshNotices() {
        noticeJob?.cancel()
        noticeJob = lifecycleScope.launch {
            val event = withContext(Dispatchers.Default) {
                val notices = NoticeHub.notifications.value.map { toNotice(applicationContext, it) }
                Event.NoticesChanged(notices, hasNoticeAccess(applicationContext))
            }
            dispatch(event)
        }
    }

    private fun reportPendingHomeRequest() {
        if (takeHomeRequestPending(this)) dispatch(Event.HomeChecked(isDefaultHome(this)))
    }

    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        val key = keyOf(event.keyCode, event) ?: return super.dispatchKeyEvent(event)
        if (event.action == KeyEvent.ACTION_DOWN) dispatch(Event.Pressed(key, apps))
        return true
    }

    private fun dispatch(event: Event) {
        val previous = state
        val next = reduce(previous, event)
        state = next.copy(effect = null)
        if (next.config != previous.config) saveConfig(this, next.config)
        if (next.config.theme != previous.config.theme) applySystemBars(this, themeOf(next.config).palette)
        if (next.history != previous.history || next.cwd != previous.cwd) {
            saveSession(this, Session(next.history, next.cwd, next.recall.entries))
        }
        next.effect?.let(::run)
    }

    private fun run(effect: Effect) {
        when (effect) {
            is Effect.Launch -> dispatch(Event.LaunchFinished(effect.app, launchApp(this, effect.app)))
            is Effect.Control -> control(effect.action)
            is Effect.Call -> call(effect.query)
            Effect.OpenNoticeAccess -> startActivity(noticeAccessIntent())
            is Effect.AskFallow -> forwardToFallow(effect)
            Effect.RequestHome -> requestHome()
        }
    }

    private fun control(action: ControlAction) {
        lifecycleScope.launch {
            val message = withContext(controlDispatcher) { applyControl(applicationContext, action) }
            dispatch(Event.ControlDone(message))
            if (state.panelOpen) refreshControls()
        }
    }

    private fun call(query: String) {
        lifecycleScope.launch {
            val line = withContext(Dispatchers.IO) { placeCall(applicationContext, query) }
            dispatch(Event.CallDone(line ?: requestCallAccess()))
        }
    }

    private fun forwardToFallow(effect: Effect.AskFallow) {
        lifecycleScope.launch {
            val reply = withContext(fallowDispatcher) { askFallow(applicationContext, effect.line) }
            dispatch(Event.FallowAnswered(reply, effect.filters))
        }
    }

    private fun requestCallAccess(): Line {
        callRequest.launch(callPermissions)
        return output(contactsHint)
    }

    private fun requestHome() {
        try {
            markHomeRequestPending(this)
            awaitingHomeResult = true
            homeRequest.launch(homeRoleIntent(this))
        } catch (error: ActivityNotFoundException) {
            awaitingHomeResult = false
            takeHomeRequestPending(this)
            dispatch(Event.HomeChecked(isDefault = false))
        }
    }
}
