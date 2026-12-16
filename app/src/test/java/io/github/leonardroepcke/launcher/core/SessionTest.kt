package io.github.leonardroepcke.launcher.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class SessionTest {
    private val config = Config(folders = setOf("tools"))
    private val session = Session(
        history = listOf(Line("~ $ ls", LineKind.Prompt), Line("a\tb", LineKind.Output), Line("not found: x", LineKind.Error)),
        cwd = "tools",
        recall = listOf("ls", "help | grep pin"),
    )

    @Test fun roundTrips() = assertEquals(session, decodeSession(encodeSession(session), config))

    @Test fun rootCwdRoundTrips() = assertNull(decodeSession(encodeSession(session.copy(cwd = null)), config).cwd)

    @Test fun deletedFolderFallsBackToRoot() = assertNull(decodeSession(encodeSession(session), Config()).cwd)

    @Test fun oldSessionWithoutRecallLoads() =
        assertEquals(Session(listOf(Line("x", LineKind.Output)), null), decodeSession("cwd\t\nOutput\tx", config))

    @Test fun recallIsCappedOnLoad() {
        val long = Session(emptyList(), null, List(maxRecall + 10) { "c$it" })
        assertEquals(maxRecall, decodeSession(encodeSession(long), config).recall.size)
    }

    @Test fun emptyTextIsEmptySession() = assertEquals(Session(emptyList(), null), decodeSession("", config))

    @Test fun historyIsCappedOnLoad() {
        val long = Session(List(maxHistory + 10) { Line("x", LineKind.Output) }, null)
        assertEquals(maxHistory, decodeSession(encodeSession(long), config).history.size)
    }
}
