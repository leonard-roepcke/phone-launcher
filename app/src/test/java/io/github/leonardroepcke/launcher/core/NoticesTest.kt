package io.github.leonardroepcke.launcher.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class NoticesTest {
    private val hello = Notice("1", "signal", "anna", "hi")
    private val mail = Notice("2", "mail", "invoice", "")

    private fun withNotices(state: State, vararg notices: Notice, access: Boolean = true): State =
        reduce(state, Event.NoticesChanged(notices.toList(), access))

    private fun typed(input: String, state: State): State =
        reduce(reduce(state, Event.Typed(input)), Event.Submitted(testApps))

    @Test fun summaryShowsCountAndLatest() = assertEquals("[2] signal: anna - hi", noticeSummary(listOf(hello, mail), true))

    @Test fun summarySkipsBlankParts() = assertEquals("[1] mail: invoice", noticeSummary(listOf(mail), true))

    @Test fun noSummaryWithoutNotices() = assertNull(noticeSummary(emptyList(), true))

    @Test fun summaryHintsWithoutAccess() = assertEquals(noticeAccessHint, noticeSummary(listOf(hello), false))

    @Test fun nowPlayingShowsArtistAndTitle() = assertEquals("♪ band - song", nowPlayingLine(NowPlaying("song", "band", true)))

    @Test fun nowPlayingWithoutArtist() = assertEquals("♪ song", nowPlayingLine(NowPlaying("song", "", false)))

    @Test fun nowPlayingWithoutMetadata() = assertEquals("♪ unknown", nowPlayingLine(NowPlaying("", "", true)))

    @Test fun notifsListsAll() {
        val state = typed("notifs", withNotices(visibleState, hello, mail))
        assertEquals(listOf("signal: anna - hi", "mail: invoice"), state.history.takeLast(2).map { it.text })
    }

    @Test fun notifsWhenEmpty() = assertEquals("(no notifications)", typed("notifs", withNotices(visibleState)).history.last().text)

    @Test fun notifsWithoutAccessOpensSettings() =
        assertEquals(Effect.OpenNoticeAccess, typed("notifs", withNotices(visibleState, access = false)).effect)

    @Test fun pinnedAppsKeepPinOrderAndSkipUninstalled() {
        val config = Config(pinned = listOf(maps.key, "gone/app", spotify.key))
        assertEquals(listOf(maps, spotify), pinnedApps(config, testApps))
    }

    @Test fun tappingPinLaunchesAndLogs() {
        val state = reduce(visibleState, Event.PinTapped(signal))
        assertEquals(Effect.Launch(signal), state.effect)
        assertEquals("starting signal", state.history.last().text)
    }
}
