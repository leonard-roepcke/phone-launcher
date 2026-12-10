package io.github.leonardroepcke.launcher.android

import android.view.KeyEvent
import io.github.leonardroepcke.launcher.core.Key

fun keyOf(keyCode: Int, event: KeyEvent): Key? = when (keyCode) {
    KeyEvent.KEYCODE_DEL -> if (event.isCtrlPressed) Key.DeleteWord else Key.Backspace
    KeyEvent.KEYCODE_ENTER, KeyEvent.KEYCODE_NUMPAD_ENTER -> Key.Enter
    KeyEvent.KEYCODE_TAB -> Key.Tab
    KeyEvent.KEYCODE_SPACE -> Key.Space
    else -> event.unicodeChar.takeIf { it > 0 }?.toChar()?.takeUnless { it.isISOControl() }?.let { Key.Character(it) }
}
