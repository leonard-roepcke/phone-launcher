package io.github.leonardroepcke.launcher.core

import org.junit.Assert.assertEquals
import org.junit.Test

class NoticesTest {
    private val hello = Notice("1", "signal", "anna", "hi")
    private val mail = Notice("2", "mail", "invoice", "")

    private fun withNotices(state: State, vararg notices: Notice, access: Boolean = true): State =
        reduce(state, Event.NoticesChanged(notices.toList(), access))

    @Test fun notifsListsAll() {
        val state = ran(Command.Notifs, withNotices(State(), hello, mail))
        assertEquals(listOf("signal: anna - hi", "mail: invoice"), state.history.takeLast(2).map { it.text })
    }

    @Test fun notifsWhenEmpty() = assertEquals("(no notifications)", ran(Command.Notifs, withNotices(State())).history.last().text)

    @Test fun notifsWithoutAccessOpensSettings() =
        assertEquals(Effect.OpenNoticeAccess, ran(Command.Notifs, withNotices(State(), access = false)).effect)
}
