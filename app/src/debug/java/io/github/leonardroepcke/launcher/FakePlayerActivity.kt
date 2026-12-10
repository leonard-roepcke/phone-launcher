package io.github.leonardroepcke.launcher

import android.app.Activity
import android.content.Context
import android.media.MediaMetadata
import android.media.session.MediaSession
import android.media.session.PlaybackState
import android.os.Bundle

object FakePlayer {
    private var session: MediaSession? = null

    fun start(context: Context) {
        val current = session ?: MediaSession(context.applicationContext, "fake-player").also { session = it }
        current.setMetadata(
            MediaMetadata.Builder()
                .putString(MediaMetadata.METADATA_KEY_TITLE, "test song")
                .putString(MediaMetadata.METADATA_KEY_ARTIST, "emulator band")
                .build(),
        )
        current.setCallback(object : MediaSession.Callback() {
            override fun onPlay() = setPlaying(true)
            override fun onPause() = setPlaying(false)
        })
        setPlaying(true)
        current.isActive = true
    }

    private fun setPlaying(playing: Boolean) {
        val state = if (playing) PlaybackState.STATE_PLAYING else PlaybackState.STATE_PAUSED
        session?.setPlaybackState(
            PlaybackState.Builder()
                .setActions(PlaybackState.ACTION_PLAY or PlaybackState.ACTION_PAUSE or PlaybackState.ACTION_PLAY_PAUSE)
                .setState(state, 0, 1f)
                .build(),
        )
    }
}

class FakePlayerActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        FakePlayer.start(this)
        finish()
    }
}
