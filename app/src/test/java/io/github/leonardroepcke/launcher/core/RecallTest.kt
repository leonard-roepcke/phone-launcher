package io.github.leonardroepcke.launcher.core

import org.junit.Assert.assertEquals
import org.junit.Test

class RecallTest {
    private val filled = Recall(listOf("ls", "help", "open signal"))

    private fun pressed(state: State, vararg keys: Key): State =
        keys.fold(state) { current, key -> reduce(current, Event.Pressed(key, testApps)) }

    private fun submitted(state: State, input: String): State =
        reduce(reduce(state, Event.Typed(input)), Event.Submitted(testApps))

    @Test fun upShowsLatest() = assertEquals("open signal", recallUp(filled, "dr").input)

    @Test fun upKeepsDraft() = assertEquals("dr", recallUp(filled, "dr").recall.draft)

    @Test fun upWalksBack() = assertEquals("help", recallUp(recallUp(filled, "").recall, "open signal").input)

    @Test fun upStopsAtOldest() {
        val oldest = (1..5).fold(Recalled(filled, "")) { current, _ -> recallUp(current.recall, current.input) }
        assertEquals("ls", oldest.input)
        assertEquals(0, oldest.recall.position)
    }

    @Test fun upOnEmptyKeepsInput() = assertEquals(Recalled(Recall(), "x"), recallUp(Recall(), "x"))

    @Test fun downWithoutRecallKeepsInput() = assertEquals(Recalled(filled, "x"), recallDown(filled, "x"))

    @Test fun downWalksForward() {
        val back = recallUp(recallUp(filled, "dr").recall, "")
        assertEquals("open signal", recallDown(back.recall, back.input).input)
    }

    @Test fun downPastNewestRestoresDraft() {
        val up = recallUp(filled, "dr")
        val down = recallDown(up.recall, up.input)
        assertEquals("dr", down.input)
        assertEquals(null, down.recall.position)
    }

    @Test fun rememberAppends() = assertEquals(listOf("ls", "help", "open signal", "cd"), remember(filled, " cd ").entries)

    @Test fun rememberSkipsBlank() = assertEquals(filled.entries, remember(filled, "  ").entries)

    @Test fun rememberSkipsRepeat() = assertEquals(filled.entries, remember(filled, "open signal").entries)

    @Test fun rememberResetsPosition() = assertEquals(Recall(filled.entries), remember(filled.copy(position = 1, draft = "x"), ""))

    @Test fun rememberIsCapped() =
        assertEquals(maxRecall, (1..maxRecall + 5).fold(Recall()) { recall, i -> remember(recall, "c$i") }.entries.size)

    @Test fun keysRecallSubmittedInputs() {
        val state = submitted(submitted(visibleState, "ls"), "help")
        assertEquals("ls", pressed(state.copy(input = "dr"), Key.Up, Key.Up).input)
        assertEquals("dr", pressed(state.copy(input = "dr"), Key.Up, Key.Down).input)
    }

    @Test fun submitResetsRecall() {
        val state = pressed(submitted(visibleState, "ls"), Key.Up, Key.Enter)
        assertEquals(Recall(listOf("ls")), state.recall)
    }
}
