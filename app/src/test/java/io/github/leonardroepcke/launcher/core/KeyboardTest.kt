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
        assertTrue(characters.containsAll(('a'..'z').toList() + "-.*/~".toList()))
        assertEquals(characters.size, characters.toSet().size)
    }

    @Test fun noNumberRow() =
        assertTrue(keyboardRows.flatten().filterIsInstance<Key.Character>().none { it.char.isDigit() })

    @Test fun everyDigitIsALongPress() {
        val digits = keyboardRows.flatten().flatMap(::longPressOptions).filterIsInstance<Key.Character>().map { it.char }
        assertEquals(('0'..'9').toSet(), digits.filter { it.isDigit() }.toSet())
    }

    @Test fun topRowLongPressIsDigitFirst() =
        assertEquals("1234567890", keyboardRows[0].map { (longPressOptions(it).first() as Key.Character).char }.joinToString(""))

    @Test fun umlautsStayReachable() {
        assertEquals(listOf(Key.Character('7'), Key.Character('ü')), longPressOptions(Key.Character('u')))
        assertEquals(listOf(Key.Character('9'), Key.Character('ö')), longPressOptions(Key.Character('o')))
        assertEquals(listOf(Key.Character('ä')), longPressOptions(Key.Character('a')))
        assertEquals(listOf(Key.Character('ß')), longPressOptions(Key.Character('s')))
    }

    @Test fun hintShowsOptions() = assertEquals("7ü", longPressHint(Key.Character('u')))

    @Test fun otherKeysHaveNoOptions() {
        assertEquals(emptyList<Key>(), longPressOptions(Key.Character('b')))
        assertEquals(emptyList<Key>(), longPressOptions(Key.Space))
    }

    @Test fun backspaceLongPressDeletesWord() = assertEquals(listOf(Key.DeleteWord), longPressOptions(Key.Backspace))

    @Test fun deleteWordRemovesLastWord() = assertEquals("open ", deleteWord("open spotify"))

    @Test fun deleteWordSkipsTrailingSpaces() = assertEquals("mv ", deleteWord("mv clock  "))

    @Test fun deleteWordOnSingleWordClears() = assertEquals("", deleteWord("spotify"))

    @Test fun deleteWordOnEmptyStaysEmpty() = assertEquals("", deleteWord(""))

    @Test fun slideChoosesOption() {
        assertEquals(0, optionIndex(-30f, 100f, 2))
        assertEquals(0, optionIndex(50f, 100f, 2))
        assertEquals(1, optionIndex(150f, 100f, 2))
        assertEquals(1, optionIndex(900f, 100f, 2))
    }

    @Test fun rowsHaveAtMostTenKeys() = assertTrue(keyboardRows.all { it.size <= 10 })

    @Test fun keyboardHasOneOfEachSpecialKey() {
        val keys = keyboardRows.flatten()
        listOf(Key.Space, Key.Backspace, Key.Enter, Key.Tab, Key.Up, Key.Down).forEach { special ->
            assertEquals(1, keys.count { it == special })
        }
    }

    @Test fun layoutIsQwertz() {
        val letterRow = keyboardRows[0].filterIsInstance<Key.Character>().joinToString("") { it.char.toString() }
        assertEquals("qwertzuiop", letterRow)
    }

    @Test fun keyIdsAreUnique() {
        val ids = keyboardRows.flatten().map(::keyId)
        assertEquals(ids.size, ids.toSet().size)
    }

    @Test fun arrowsAreInBottomRow() = assertTrue(keyboardRows.last().containsAll(listOf(Key.Up, Key.Down)))

    @Test fun arrowsDoNotTypeAnything() {
        assertEquals("ls", applyKey("ls", Key.Up))
        assertEquals("ls", applyKey("ls", Key.Down))
    }

    @Test fun pipeAndEqualsAreLongPress() {
        assertEquals(listOf(Key.Character('|')), longPressOptions(Key.Character('/')))
        assertEquals(listOf(Key.Character('=')), longPressOptions(Key.Character('-')))
    }

    @Test fun labelsFitTheirKeyWidth() =
        keyboardRows.flatten().forEach { key -> assertTrue(keyId(key), keyLabel(key).length <= 2 * keyWidth(key)) }
}
