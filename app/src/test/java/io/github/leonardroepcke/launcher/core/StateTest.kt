package io.github.leonardroepcke.launcher.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class StateTest {
    private fun submitted(input: String, state: State = visibleState): State =
        reduce(reduce(state, Event.Typed(input)), Event.Submitted(testApps))

    @Test fun typingSetsInput() = assertEquals("ab", reduce(State(), Event.Typed("ab")).input)

    @Test fun lsEchoesAndListsSorted() {
        val state = submitted("ls")
        assertEquals(
            listOf(
                Line("~ $ ls", LineKind.Prompt),
                Line("file  files  google-maps  signal  spotify", LineKind.Output),
            ),
            state.history,
        )
        assertEquals("", state.input)
    }

    @Test fun helpPrintsHelpLines() = assertEquals(helpLines.size + 1, submitted("help").history.size)

    @Test fun clearEmptiesHistory() = assertEquals(emptyList<Line>(), submitted("clear", submitted("ls")).history)

    @Test fun openSetsPendingLaunch() = assertEquals(Effect.Launch(signal), submitted("open sig").effect)

    @Test fun bareNameSetsPendingLaunch() = assertEquals(Effect.Launch(spotify), submitted("spo").effect)

    @Test fun notFoundPrintsError() {
        val state = submitted("open nope")
        assertEquals(Line("not found: nope", LineKind.Error), state.history.last())
        assertNull(state.effect)
    }

    @Test fun openWithoutNamePrintsUsage() = assertEquals(LineKind.Error, submitted("open").history.last().kind)

    @Test fun successfulLaunchClearsPending() {
        val launching = submitted("signal")
        val done = reduce(launching, Event.LaunchFinished(signal, succeeded = true))
        assertNull(done.effect)
        assertEquals(launching.history, done.history)
    }

    @Test fun failedLaunchPrintsError() {
        val done = reduce(submitted("signal"), Event.LaunchFinished(signal, succeeded = false))
        assertNull(done.effect)
        assertEquals(Line("failed to start signal", LineKind.Error), done.history.last())
    }

    @Test fun tabCompletesInput() =
        assertEquals("open signal", reduce(visibleState.copy(input = "open si"), Event.Completed(testApps)).input)

    @Test fun homeCommandRequestsHomeRole() = assertEquals(Effect.RequestHome, submitted("home").effect)

    @Test fun homeRequestedClearsEffect() =
        assertNull(reduce(submitted("home"), Event.HomeRequested).effect)

    @Test fun notDefaultPrintsHint() = assertEquals(
        Line(notDefaultMessage, LineKind.Error),
        reduce(State(), Event.HomeChecked(isDefault = false)).history.last(),
    )

    @Test fun isDefaultPrintsConfirmation() = assertEquals(
        Line(isDefaultMessage, LineKind.Output),
        reduce(State(), Event.HomeChecked(isDefault = true)).history.last(),
    )

    @Test fun historyIsCapped() {
        val full = visibleState.copy(history = List(maxHistory) { Line("x", LineKind.Output) })
        assertEquals(maxHistory, submitted("ls", full).history.size)
    }
}
