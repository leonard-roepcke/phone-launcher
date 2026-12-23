package io.github.leonardroepcke.launcher.core

import org.junit.Assert.assertEquals
import org.junit.Test

class SessionTest {
    private val history = listOf(Line("~ $ ctl", LineKind.Prompt), Line("a\tb", LineKind.Output), Line("oops", LineKind.Error))

    @Test fun roundTrips() = assertEquals(history, decodeSession(encodeSession(history)))

    @Test fun oldSessionKeepsOnlyTheLog() =
        assertEquals(listOf(output("x")), decodeSession("cwd\ttools\nOutput\tx\nrecall\tls"))

    @Test fun emptyTextIsEmptySession() = assertEquals(emptyList<Line>(), decodeSession(""))

    @Test fun historyIsCappedOnLoad() =
        assertEquals(maxHistory, decodeSession(encodeSession(List(maxHistory + 10) { output("x") })).size)
}
