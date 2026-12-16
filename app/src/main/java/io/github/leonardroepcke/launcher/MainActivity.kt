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
import io.github.leonardroepcke.launcher.android.loadApps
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
import io.github.leonardroepcke.launcher.android.loadIcon
import io.github.leonardroepcke.launcher.android.noticeAccessIntent
import io.github.leonardroepcke.launcher.android.nowPlaying
import io.github.leonardroepcke.launcher.android.openNotification
import io.github.leonardroepcke.launcher.android.toNotice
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
import io.github.leonardroepcke.launcher.core.statusLine
import io.github.leonardroepcke.launcher.ui.TerminalScreen
import io.github.leonardroepcke.launcher.ui.TerminalTheme
import io.github.leonardroepcke.launcher.android.applySystemBars
import io.github.leonardroepcke.launcher.core.themeOf
import java.time.LocalDateTime
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private const val shadeCheckDelayMillis = 150L

class MainActivity : ComponentActivity() {
    private var state by mutableStateOf(State())
    private var apps by mutableStateOf(emptyList<App>())
    private var status by mutableStateOf("")
    private var playing by mutableStateOf<NowPlaying?>(null)
    private val icons = mutableMapOf<String, ImageBitmap?>()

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
        Torch.watch(this)
        val session = loadSession(this, config)
        state = state.copy(config = config, history = session.history, cwd = session.cwd, recall = Recall(session.recall))
        setContent {
            BackHandler {}
            TerminalTheme(themeOf(state.config)) {
                TerminalScreen(
                    state = state,
                    bar = TopBarState(status, playing, noticeSummary(state.notices, state.noticeAccess)),
                    dock = pinnedApps(state.config, apps).map { DockIcon(it, iconOf(it)) },
                    apps = apps,
                    onEvent = ::dispatch,
                    statusBarHeight = (statusBarHeightPx(this) / resources.displayMetrics.density).dp,
                    onNoticeTap = ::openLatestNotice,
                    onMedia = { action ->
                        controlMedia(this, action)
                        playing = nowPlaying(this)
                    },
                )
            }
        }
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                while (true) {
                    status = statusLine(LocalDateTime.now(), batteryPercent(this@MainActivity))
                    playing = nowPlaying(this@MainActivity)
                    refreshControls()
                    closeShadeIfOpen()
                    delay(1000)
                }
            }
        }
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                NoticeHub.notifications.collect { refreshNotices() }
            }
        }
        if (savedInstanceState == null && !isDefaultHome(this)) requestHome()
    }

    override fun onResume() {
        super.onResume()
        apps = loadApps(this)
        hideStatusBar()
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
        val notices = NoticeHub.notifications.value.map { toNotice(this, it) }
        dispatch(Event.NoticesChanged(notices, hasNoticeAccess(this)))
    }

    private fun refreshControls() {
        val controls = readControls(this)
        if (controls != state.controls) dispatch(Event.ControlsChanged(controls))
    }

    private fun openLatestNotice() {
        if (!state.noticeAccess) return startActivity(noticeAccessIntent())
        NoticeHub.notifications.value.firstOrNull()?.let(::openNotification)
    }

    private fun iconOf(app: App): ImageBitmap? =
        icons.getOrPut(app.key) { loadIcon(this, app, (40 * resources.displayMetrics.density).toInt()) }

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
