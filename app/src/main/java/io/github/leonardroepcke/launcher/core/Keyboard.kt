package io.github.leonardroepcke.launcher.core

sealed interface Key {
    data class Character(val char: Char) : Key
    data object Space : Key
    data object Backspace : Key
    data object Enter : Key
    data object Tab : Key
    data object DeleteWord : Key
    data object Up : Key
    data object Down : Key
}

fun applyKey(input: String, key: Key): String = when (key) {
    is Key.Character -> input + key.char
    Key.Space -> "$input "
    Key.Backspace -> input.dropLast(1)
    Key.DeleteWord -> deleteWord(input)
    Key.Enter, Key.Tab, Key.Up, Key.Down -> input
}

fun deleteWord(input: String): String = input.trimEnd().dropLastWhile { !it.isWhitespace() }
