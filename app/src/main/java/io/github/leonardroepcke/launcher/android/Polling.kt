package io.github.leonardroepcke.launcher.android

import android.content.Context
import io.github.leonardroepcke.launcher.core.Controls
import io.github.leonardroepcke.launcher.core.NowPlaying
import io.github.leonardroepcke.launcher.core.statusLine
import java.time.LocalDateTime

data class SystemSnapshot(val status: String, val playing: NowPlaying?, val controls: Controls?)

fun pollSystem(context: Context, withControls: Boolean): SystemSnapshot = SystemSnapshot(
    status = statusLine(LocalDateTime.now(), batteryPercent(context)),
    playing = nowPlaying(context),
    controls = if (withControls) readControls(context) else null,
)
