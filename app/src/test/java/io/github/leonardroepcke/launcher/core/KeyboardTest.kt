package io.github.leonardroepcke.launcher.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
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

    @Test fun keyboardHasEveryLetterOnce() {
        val characters = keyboardRows.flatten().filterIsInstance<Key.Character>().map { it.char }
        assertTrue(characters.containsAll(('a'..'z').toList() + ('0'..'9').toList() + "-.*/~".toList()))
        assertEquals(characters.size, characters.toSet().size)
    }

    @Test fun umlautsAreLongPressAlternatives() {
        val alternatives = "aous".map { longPressAlternative(Key.Character(it)) }
        assertEquals("äöüß".map { Key.Character(it) }, alternatives)
    }

    @Test fun otherKeysHaveNoAlternative() {
        assertEquals(null, longPressAlternative(Key.Character('b')))
        assertEquals(null, longPressAlternative(Key.Space))
    }

    @Test fun rowsHaveAtMostTenKeys() = assertTrue(keyboardRows.all { it.size <= 10 })

    @Test fun keyboardHasOneOfEachSpecialKey() {
        val keys = keyboardRows.flatten()
        listOf(Key.Space, Key.Backspace, Key.Enter, Key.Tab).forEach { special ->
            assertEquals(1, keys.count { it == special })
        }
    }

    @Test fun layoutIsQwertz() {
        val letterRow = keyboardRows[1].filterIsInstance<Key.Character>().joinToString("") { it.char.toString() }
        assertEquals("qwertzuiop", letterRow)
    }

    @Test fun keyIdsAreUnique() {
        val ids = keyboardRows.flatten().map(::keyId)
        assertEquals(ids.size, ids.toSet().size)
    }
}
