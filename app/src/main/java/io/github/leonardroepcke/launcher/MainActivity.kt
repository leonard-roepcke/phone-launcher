package io.github.leonardroepcke.launcher

import android.content.ActivityNotFoundException
import android.os.Bundle
import android.view.KeyEvent
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import io.github.leonardroepcke.launcher.android.batteryPercent
import io.github.leonardroepcke.launcher.android.homeRoleIntent
import io.github.leonardroepcke.launcher.android.isDefaultHome
import io.github.leonardroepcke.launcher.android.keyOf
import io.github.leonardroepcke.launcher.android.launchApp
import io.github.leonardroepcke.launcher.android.AppCatalog
import io.github.leonardroepcke.launcher.android.pollSystem
import io.github.leonardroepcke.launcher.android.loadConfig
import io.github.leonardroepcke.launcher.android.loadSession
import io.github.leonardroepcke.launcher.android.saveSession
import io.github.leonardroepcke.launcher.core.Recall
import io.github.leonardroepcke.launcher.core.Session
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import io.github.leonardroepcke.launcher.android.saveConfig
import io.github.leonardroepcke.launcher.android.markHomeRequestPending
import io.github.leonardroepcke.launcher.android.takeHomeRequestPending
import io.github.leonardroepcke.launcher.core.App
import androidx.compose.ui.graphics.ImageBitmap
import io.github.leonardroepcke.launcher.android.NoticeHub
import io.github.leonardroepcke.launcher.android.Torch
import io.github.leonardroepcke.launcher.android.collapseShade
import io.github.leonardroepcke.launcher.android.statusBarHeightPx
import androidx.compose.ui.unit.dp
import io.github.leonardroepcke.launcher.android.applyControl
import io.github.leonardroepcke.launcher.android.callPermissions
import io.github.leonardroepcke.launcher.android.placeCall
import io.github.leonardroepcke.launcher.core.contactsHint
import io.github.leonardroepcke.launcher.core.output
import io.github.leonardroepcke.launcher.android.readControls
import io.github.leonardroepcke.launcher.android.controlMedia
import io.github.leonardroepcke.launcher.android.hasNoticeAccess
import io.github.leonardroepcke.launcher.android.noticeAccessIntent
import io.github.leonardroepcke.launcher.android.nowPlaying
import io.github.leonardroepcke.launcher.android.openNotification
import io.github.leonardroepcke.launcher.android.toNotice
import io.github.leonardroepcke.launcher.core.MediaAction
import io.github.leonardroepcke.launcher.core.NowPlaying
import io.github.leonardroepcke.launcher.core.noticeSummary
import io.github.leonardroepcke.launcher.core.pinnedApps
import io.github.leonardroepcke.launcher.ui.DockIcon
import io.github.leonardroepcke.launcher.ui.TopBarState
import io.github.leonardroepcke.launcher.core.Effect
import io.github.leonardroepcke.launcher.core.Event
import io.github.leonardroepcke.launcher.core.Line
import io.github.leonardroepcke.launcher.core.State
import io.github.leonardroepcke.launcher.core.reduce
import io.github.leonardroepcke.launcher.ui.TerminalScreen
import io.github.leonardroepcke.launcher.ui.TerminalTheme
import io.github.leonardroepcke.launcher.android.applySystemBars
import io.github.leonardroepcke.launcher.core.themeOf
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private const val shadeCheckDelayMillis = 150L

class MainActivity : ComponentActivity() {
    private var state by mutableStateOf(State())
    private var apps by mutableStateOf(emptyList<App>())
    private var status by mutableStateOf("")
    private var playing by mutableStateOf<NowPlaying?>(null)
    private var icons by mutableStateOf(emptyMap<String, ImageBitmap?>())
    private var noticeJob: Job? = null
    private var controlsJob: Job? = null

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
        val statusBarHeight = (statusBarHeightPx(this) / resources.displayMetrics.density).dp
        val iconSizePx = (40 * resources.displayMetrics.density).toInt()
        setContent {
            BackHandler {}
            val pinned = remember(state.config.pinned, apps) { pinnedApps(state.config, apps) }
            LaunchedEffect(pinned, icons) { AppCatalog.loadIcons(this@MainActivity, pinned, iconSizePx) }
            val dock = remember(pinned, icons) { pinned.map { DockIcon(it, icons[it.key]) } }
            val notice = remember(state.notices, state.noticeAccess) { noticeSummary(state.notices, state.noticeAccess) }
            TerminalTheme(themeOf(state.config)) {
                TerminalScreen(
                    state = state,
                    bar = TopBarState(status, playing, notice),
                    dock = dock,
                    apps = apps,
                    onEvent = ::dispatch,
                    statusBarHeight = statusBarHeight,
                    onNoticeTap = ::openLatestNotice,
                    onMedia = ::controlPlayer,
                )
            }
        }
        window.decorView.post { Torch.watch(this) }
        collectWhileStarted()
        if (savedInstanceState == null && !isDefaultHome(this)) requestHome()
    }

    private fun collectWhileStarted() {
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                launch { AppCatalog.apps.collect { apps = it } }
                launch { AppCatalog.icons.collect { icons = it } }
                launch { NoticeHub.notifications.collect { refreshNotices() } }
                pollEverySecond()
            }
        }
    }

    private suspend fun pollEverySecond() {
        while (true) {
            val withControls = state.panelOpen
            val snapshot = withContext(Dispatchers.Default) { pollSystem(applicationContext, withControls) }
            status = snapshot.status
            playing = snapshot.playing
            snapshot.controls?.let { if (it != state.controls) dispatch(Event.ControlsChanged(it)) }
            closeShadeIfOpen()
            delay(1000)
        }
    }

    private fun controlPlayer(action: MediaAction) {
        lifecycleScope.launch {
            playing = withContext(Dispatchers.Default) {
                controlMedia(applicationContext, action)
                nowPlaying(applicationContext)
            }
        }
    }

    override fun onResume() {
        super.onResume()
        hideStatusBar()
        AppCatalog.refresh(this)
        refreshNotices()
        if (!awaitingHomeResult) reportPendingHomeRequest()
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) return hideStatusBar()
        window.decorView.postDelayed(::closeShadeIfOpen, shadeCheckDelayMillis)
    }

    private fun closeShadeIfOpen() {
        val resumed = lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)
        if (resumed && !hasWindowFocus()) collapseShade(this)
    }

    private fun hideStatusBar() {
        val controller = WindowCompat.getInsetsController(window, window.decorView)
        controller.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        controller.hide(WindowInsetsCompat.Type.statusBars())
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

    private fun refreshControls() {
        controlsJob?.cancel()
        controlsJob = lifecycleScope.launch {
            val controls = withContext(Dispatchers.Default) { readControls(applicationContext) }
            if (controls != state.controls) dispatch(Event.ControlsChanged(controls))
        }
    }

    private fun openLatestNotice() {
        if (!state.noticeAccess) return startActivity(noticeAccessIntent())
        NoticeHub.notifications.value.firstOrNull()?.let(::openNotification)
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
        state = reduce(state, event)
        if (state.panelOpen && !previous.panelOpen) refreshControls()
        if (state.config != previous.config) saveConfig(this, state.config)
        if (state.config.theme != previous.config.theme) applySystemBars(this, themeOf(state.config).palette)
        if (state.history != previous.history || state.cwd != previous.cwd) saveSession(this, Session(state.history, state.cwd, state.recall.entries))
        when (val effect = state.effect) {
            null -> Unit
            is Effect.Launch -> dispatch(Event.LaunchFinished(effect.app, launchApp(this, effect.app)))
            is Effect.Control -> {
                dispatch(Event.ControlDone(applyControl(this, effect.action)))
                refreshControls()
            }
            is Effect.Call -> dispatch(Event.CallDone(placeCall(this, effect.query) ?: requestCallAccess()))
            Effect.OpenNoticeAccess -> {
                startActivity(noticeAccessIntent())
                dispatch(Event.NoticeAccessRequested)
            }
            Effect.RequestHome -> {
                requestHome()
                dispatch(Event.HomeRequested)
            }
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
