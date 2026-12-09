package io.github.leonardroepcke.launcher

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import io.github.leonardroepcke.launcher.android.batteryPercent
import io.github.leonardroepcke.launcher.android.launchApp
import io.github.leonardroepcke.launcher.android.loadApps
import io.github.leonardroepcke.launcher.core.App
import io.github.leonardroepcke.launcher.core.Event
import io.github.leonardroepcke.launcher.core.State
import io.github.leonardroepcke.launcher.core.reduce
import io.github.leonardroepcke.launcher.core.statusLine
import io.github.leonardroepcke.launcher.ui.TerminalScreen
import java.time.LocalDateTime
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    private var state by mutableStateOf(State())
    private var apps by mutableStateOf(emptyList<App>())
    private var status by mutableStateOf("")
    private var focusRequests by mutableIntStateOf(0)

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        setContent {
            BackHandler {}
            TerminalScreen(
                state = state,
                status = status,
                focusRequests = focusRequests,
                onEvent = ::dispatch,
                apps = apps,
            )
        }
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                while (true) {
                    status = statusLine(LocalDateTime.now(), batteryPercent(this@MainActivity))
                    delay(1000)
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        apps = loadApps(this)
        focusRequests += 1
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) focusRequests += 1
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        focusRequests += 1
    }

    private fun dispatch(event: Event) {
        state = reduce(state, event)
        val app = state.pendingLaunch ?: return
        state = reduce(state, Event.LaunchFinished(app, launchApp(this, app)))
    }
}
