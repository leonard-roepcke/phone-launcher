package io.github.leonardroepcke.launcher.ui

import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.dp

@Composable
fun InputLine(promptText: String, input: String, onTyped: (String) -> Unit, onSubmit: () -> Unit) {
    var field by remember { mutableStateOf(TextFieldValue(input)) }
    var focused by remember { mutableStateOf(false) }
    val shown = if (field.text == input) field else TextFieldValue(input, TextRange(input.length))
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
        BasicText("$promptText ", style = baseStyle.copy(color = promptColor), modifier = Modifier.testTag("prompt"))
        BasicTextField(
            value = shown,
            onValueChange = {
                field = it
                if (it.text != input) onTyped(it.text)
            },
            singleLine = true,
            textStyle = baseStyle,
            cursorBrush = SolidColor(accentColor),
            keyboardOptions = KeyboardOptions(
                capitalization = KeyboardCapitalization.None,
                autoCorrectEnabled = false,
                imeAction = ImeAction.Go,
            ),
            keyboardActions = KeyboardActions(onGo = { onSubmit() }),
            modifier = Modifier.weight(1f).onFocusChanged { focused = it.isFocused }.testTag("input"),
            decorationBox = { content ->
                Row(Modifier.fillMaxWidth().padding(vertical = 12.dp)) {
                    if (input.isEmpty() && !focused) BasicText("█ tap to type", style = baseStyle.copy(color = dimColor))
                    content()
                }
            },
        )
    }
}
