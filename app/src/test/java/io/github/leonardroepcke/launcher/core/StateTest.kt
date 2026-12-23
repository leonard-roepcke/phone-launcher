package io.github.leonardroepcke.launcher.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class StateTest {
    @Test fun clearEmptiesHistory() = assertEquals(emptyList<Line>(), tapBar(ran(Command.Notifs), "clear").history)

    @Test fun commandsAreEchoed() =
        assertEquals(Line("~ $ torch", LineKind.Prompt), tapBar(State(), "torch").history.last())

    @Test fun homeRequestsHomeRole() = assertEquals(Effect.RequestHome, choose(tapBar(State(), "more"), "home").effect)

    @Test fun failedLaunchPrintsError() {
        val done = reduce(State(effect = Effect.Launch(signal)), Event.LaunchFinished(signal, succeeded = false))
        assertNull(done.effect)
        assertEquals(Line("failed to start signal", LineKind.Error), done.history.last())
    }

    @Test fun homeCheckIsLogged() {
        assertEquals(error(notDefaultMessage), reduce(State(), Event.HomeChecked(isDefault = false)).history.last())
        assertEquals(output(isDefaultMessage), reduce(State(), Event.HomeChecked(isDefault = true)).history.last())
    }

    @Test fun historyIsCapped() {
        val full = State(history = List(maxHistory) { output("x") })
        assertEquals(maxHistory, ran(Command.Notifs, full).history.size)
    }
}
