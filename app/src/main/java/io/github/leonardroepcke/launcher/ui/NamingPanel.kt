package io.github.leonardroepcke.launcher.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import io.github.leonardroepcke.launcher.core.Config
import io.github.leonardroepcke.launcher.core.Menu
import io.github.leonardroepcke.launcher.core.Step
import io.github.leonardroepcke.launcher.core.confirmNameStep
import io.github.leonardroepcke.launcher.core.eraseStep
import io.github.leonardroepcke.launcher.core.letterRows
import io.github.leonardroepcke.launcher.core.letterStep
import io.github.leonardroepcke.launcher.core.nameSuggestions
import io.github.leonardroepcke.launcher.core.namingTitle

private const val suggestionColumns = 3

@Composable
fun NamingPanel(menu: Menu.Naming, config: Config, onStep: (Step) -> Unit, onBack: () -> Unit) {
    val confirm = confirmNameStep(menu, config)
    MenuFrame(header = { PanelHeader(namingTitle(menu), onBack) }) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            nameSuggestions(menu, config).chunked(suggestionColumns).forEach { ChoiceRow(it, suggestionColumns, onStep) }
            letterRows.forEach { letters -> LetterRow(letters) { onStep(letterStep(menu, it)) } }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                TextButton("⌫", "name-erase") { onStep(eraseStep(menu)) }
                TextButton("ok", "name-ok", if (confirm == null) Emphasis.Plain else Emphasis.Primary) { confirm?.let(onStep) }
            }
        }
    }
}

@Composable
private fun LetterRow(letters: String, onLetter: (Char) -> Unit) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        letters.forEach { letter -> TextButton("$letter", "letter-$letter") { onLetter(letter) } }
    }
}
