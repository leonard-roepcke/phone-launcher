package io.github.leonardroepcke.launcher.core

import org.junit.Assert.assertEquals
import org.junit.Test

class KeyboardTest {
    private fun pressed(state: State, vararg keys: Key): State =
        keys.fold(state.copy(config = visibleConfig)) { current, key -> reduce(current, Event.Pressed(key, testApps)) }

    @Test fun charactersAppend() =
        assertEquals("ls", pressed(State(), Key.Character('l'), Key.Character('s')).input)

    @Test fun spaceAppends() = assertEquals("open ", pressed(State(input = "open"), Key.Space).input)

    @Test fun backspaceRemovesLast() = assertEquals("op", pressed(State(input = "ope"), Key.Backspace).input)

    @Test fun backspaceOnEmptyStaysEmpty() = assertEquals("", pressed(State(), Key.Backspace).input)

    @Test fun tabCompletes() = assertEquals("open signal", pressed(State(input = "open si"), Key.Tab).input)

    @Test fun enterSubmits() {
        val state = pressed(State(input = "sp"), Key.Enter)
        assertEquals("", state.input)
        assertEquals(Effect.Launch(spotify), state.effect)
    }

    @Test fun deleteWordRemovesLastWord() = assertEquals("open ", deleteWord("open spotify"))

    @Test fun deleteWordSkipsTrailingSpaces() = assertEquals("mv ", deleteWord("mv clock  "))

    @Test fun deleteWordOnSingleWordClears() = assertEquals("", deleteWord("spotify"))

    @Test fun deleteWordOnEmptyStaysEmpty() = assertEquals("", deleteWord(""))

    @Test fun arrowsDoNotTypeAnything() {
        assertEquals("ls", applyKey("ls", Key.Up))
        assertEquals("ls", applyKey("ls", Key.Down))
    }

}
