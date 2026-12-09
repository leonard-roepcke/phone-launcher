package io.github.leonardroepcke.launcher.core

sealed interface Key {
    data class Character(val char: Char) : Key
    data object Space : Key
    data object Backspace : Key
    data object Enter : Key
    data object Tab : Key
}

private fun characters(row: String): List<Key> = row.map { Key.Character(it) }

val keyboardRows: List<List<Key>> = listOf(
    characters("1234567890"),
    characters("qwertzuiop"),
    characters("asdfghjkl"),
    listOf(Key.Tab) + characters("yxcvbnm") + Key.Backspace,
    characters("-.*/~") + Key.Space + Key.Enter,
)

private val longPressAlternatives = mapOf('a' to 'ä', 'o' to 'ö', 'u' to 'ü', 's' to 'ß')

fun longPressAlternative(key: Key): Key? =
    (key as? Key.Character)?.let { longPressAlternatives[it.char] }?.let { Key.Character(it) }

fun keyLabel(key: Key): String = when (key) {
    is Key.Character -> key.char.toString()
    Key.Space -> "space"
    Key.Backspace -> "⌫"
    Key.Enter -> "enter"
    Key.Tab -> "tab"
}

fun keyId(key: Key): String = when (key) {
    is Key.Character -> "key-${key.char}"
    Key.Space -> "key-space"
    Key.Backspace -> "key-backspace"
    Key.Enter -> "key-enter"
    Key.Tab -> "key-tab"
}

fun keyWidth(key: Key): Float = when (key) {
    Key.Space -> 4f
    Key.Enter -> 2.5f
    Key.Tab, Key.Backspace -> 2f
    is Key.Character -> 1f
}

fun applyKey(input: String, key: Key): String = when (key) {
    is Key.Character -> input + key.char
    Key.Space -> "$input "
    Key.Backspace -> input.dropLast(1)
    Key.Enter, Key.Tab -> input
}
