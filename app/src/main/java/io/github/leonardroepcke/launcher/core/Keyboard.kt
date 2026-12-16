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

private fun characters(row: String): List<Key> = row.map { Key.Character(it) }

val keyboardRows: List<List<Key>> = listOf(
    characters("qwertzuiop"),
    characters("asdfghjkl"),
    listOf(Key.Tab) + characters("yxcvbnm") + Key.Backspace,
    characters("-.*/~") + Key.Space + Key.Up + Key.Down + Key.Enter,
)

private val longPressCharacters = mapOf(
    'q' to "1", 'w' to "2", 'e' to "3", 'r' to "4", 't' to "5",
    'z' to "6", 'u' to "7ü", 'i' to "8", 'o' to "9ö", 'p' to "0",
    'a' to "ä", 's' to "ß", '-' to "=", '/' to "|",
)

fun longPressOptions(key: Key): List<Key> = when (key) {
    Key.Backspace -> listOf(Key.DeleteWord)
    is Key.Character -> longPressCharacters[key.char].orEmpty().map { Key.Character(it) }
    else -> emptyList()
}

fun longPressHint(key: Key): String =
    longPressOptions(key).filterIsInstance<Key.Character>().joinToString("") { it.char.toString() }

fun optionIndex(offsetX: Float, optionWidth: Float, count: Int): Int =
    (offsetX / optionWidth).toInt().coerceIn(0, count - 1)

fun keyLabel(key: Key): String = when (key) {
    is Key.Character -> key.char.toString()
    Key.Space -> "space"
    Key.Backspace -> "⌫"
    Key.Enter -> "enter"
    Key.Tab -> "tab"
    Key.DeleteWord -> "⌫word"
    Key.Up -> "↑"
    Key.Down -> "↓"
}

fun keyId(key: Key): String = when (key) {
    is Key.Character -> "key-${key.char}"
    Key.Space -> "key-space"
    Key.Backspace -> "key-backspace"
    Key.Enter -> "key-enter"
    Key.Tab -> "key-tab"
    Key.DeleteWord -> "key-delete-word"
    Key.Up -> "key-up"
    Key.Down -> "key-down"
}

fun keyWidth(key: Key): Float = when (key) {
    Key.Space -> 2.5f
    Key.Tab, Key.Backspace, Key.Enter -> 2f
    Key.Up, Key.Down -> 1.25f
    is Key.Character, Key.DeleteWord -> 1f
}

fun applyKey(input: String, key: Key): String = when (key) {
    is Key.Character -> input + key.char
    Key.Space -> "$input "
    Key.Backspace -> input.dropLast(1)
    Key.DeleteWord -> deleteWord(input)
    Key.Enter, Key.Tab, Key.Up, Key.Down -> input
}

fun deleteWord(input: String): String = input.trimEnd().dropLastWhile { !it.isWhitespace() }
