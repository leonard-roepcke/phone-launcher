package io.github.leonardroepcke.launcher.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import io.github.leonardroepcke.launcher.core.App
import io.github.leonardroepcke.launcher.core.Choice
import io.github.leonardroepcke.launcher.core.Command
import io.github.leonardroepcke.launcher.core.Menu
import io.github.leonardroepcke.launcher.core.Step
import io.github.leonardroepcke.launcher.core.barRows
import io.github.leonardroepcke.launcher.core.menuRoot
import io.github.leonardroepcke.launcher.core.openMenu

@Composable
fun CommandBar(menu: Menu, apps: List<App>, panelOpen: Boolean, onStep: (Step) -> Unit) {
    val root = menuRoot(menu)
    val rows = remember(apps) { barRows(apps) }
    Column(
        modifier = Modifier.fillMaxWidth().padding(top = 8.dp, bottom = 4.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        rows.forEach { row ->
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                row.forEach { choice ->
                    TextButton(choice.label, "cmd-${choice.label}", emphasisOf(choice, root, panelOpen)) { onStep(choice.step) }
                }
            }
        }
    }
}

private fun emphasisOf(choice: Choice, root: Menu, panelOpen: Boolean): Emphasis {
    val step = choice.step
    val active = if (step is Step.Toggle) step.menu == root else panelOpen && step == Step.Run(Command.Ctl)
    return when {
        step == Step.Toggle(openMenu) -> Emphasis.Primary
        active -> Emphasis.Active
        else -> Emphasis.Plain
    }
}
