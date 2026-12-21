package io.github.leonardroepcke.launcher.core

import org.junit.Assert.assertEquals
import org.junit.Test

class NoticesTest {
    private val hello = Notice("1", "signal", "anna", "hi")
    private val mail = Notice("2", "mail", "invoice", "")

    private fun withNotices(state: State, vararg notices: Notice, access: Boolean = true): State =
        reduce(state, Event.NoticesChanged(notices.toList(), access))

    private fun typed(input: String, state: State): State =
        reduce(reduce(state, Event.Typed(input)), Event.Submitted(testApps))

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
        val state = reduce(visibleState, Event.AppTapped(signal))
        assertEquals(Effect.Launch(signal), state.effect)
        assertEquals("starting signal", state.history.last().text)
    }
}
