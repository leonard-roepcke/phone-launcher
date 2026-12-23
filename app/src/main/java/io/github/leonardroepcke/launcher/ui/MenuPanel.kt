package io.github.leonardroepcke.launcher.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.leonardroepcke.launcher.core.App
import io.github.leonardroepcke.launcher.core.Choice
import io.github.leonardroepcke.launcher.core.Config
import io.github.leonardroepcke.launcher.core.Menu
import io.github.leonardroepcke.launcher.core.Page
import io.github.leonardroepcke.launcher.core.Step
import io.github.leonardroepcke.launcher.core.appStep
import io.github.leonardroepcke.launcher.core.browseTitle
import io.github.leonardroepcke.launcher.core.enter
import io.github.leonardroepcke.launcher.core.folderLabel
import io.github.leonardroepcke.launcher.core.isMarked
import io.github.leonardroepcke.launcher.core.leafOf
import io.github.leonardroepcke.launcher.core.listingOf
import io.github.leonardroepcke.launcher.core.moveChoice
import io.github.leonardroepcke.launcher.core.pageOf

private const val folderColumns = 3
private val listHeight = 380.dp

@Composable
fun MenuPanel(
    menu: Menu,
    config: Config,
    apps: List<App>,
    icons: Map<String, ImageBitmap?>,
    onStep: (Step) -> Unit,
    onBack: () -> Unit,
) {
    when (menu) {
        Menu.Closed -> Unit
        is Menu.Browse -> BrowsePanel(menu, config, apps, icons, onStep, onBack)
        is Menu.Naming -> NamingPanel(menu, config, onStep, onBack)
        else -> remember(menu, config, apps) { pageOf(menu, config, apps) }?.let { key(menu) { ChoicePanel(it, onStep, onBack) } }
    }
}

@Composable
private fun ChoicePanel(page: Page, onStep: (Step) -> Unit, onBack: () -> Unit) {
    MenuFrame(page.title, onBack) {
        LazyColumn(modifier = Modifier.heightIn(max = listHeight), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            items(page.choices.chunked(page.columns)) { row -> ChoiceRow(row, page.columns, onStep) }
            if (page.choices.isEmpty()) item { EmptyLine() }
        }
    }
}

@Composable
private fun BrowsePanel(
    menu: Menu.Browse,
    config: Config,
    apps: List<App>,
    icons: Map<String, ImageBitmap?>,
    onStep: (Step) -> Unit,
    onBack: () -> Unit,
) {
    val listing = remember(menu, config, apps) { listingOf(menu, config, apps) }
    val folders = listing.folders.map { Choice(folderLabel(leafOf(it)), Step.Go(enter(menu, it))) }
    MenuFrame(browseTitle(menu), onBack) {
        key(menu.goal, menu.folder) {
            LazyColumn(modifier = Modifier.heightIn(max = listHeight)) {
                items(folders.chunked(folderColumns)) { row ->
                    ChoiceRow(row, folderColumns, onStep, Modifier.padding(bottom = 8.dp))
                }
                items(listing.apps, key = { it.key }) { app ->
                    AppRow(app, icons[app.key], isMarked(menu, app, config)) { onStep(appStep(menu, app, config)) }
                }
                if (listing.apps.isEmpty() && folders.isEmpty()) item { EmptyLine() }
            }
        }
        if (listing.remaining > 0) {
            MenuLine("+ ${listing.remaining} more", "menu-more") { onStep(Step.Go(menu.copy(expanded = true))) }
        }
        moveChoice(menu)?.let { choice ->
            Row(Modifier.fillMaxWidth().padding(top = 8.dp)) {
                TextButton(choice.label, "menu-move", primary = true) { onStep(choice.step) }
            }
        }
    }
}

@Composable
internal fun MenuFrame(title: String, onBack: () -> Unit, content: @Composable () -> Unit) {
    Column(modifier = Modifier.fillMaxWidth().padding(top = 8.dp).panel().testTag("menu")) {
        MenuLine("< $title", "menu-back", onBack)
        content()
    }
}

@Composable
internal fun ChoiceRow(choices: List<Choice>, columns: Int, onStep: (Step) -> Unit, modifier: Modifier = Modifier) {
    Row(modifier = modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        choices.forEach { choice ->
            TextButton(choice.label, "choice-${choice.label}", primary = false) { onStep(choice.step) }
        }
        repeat(columns - choices.size) { Spacer(Modifier.weight(1f)) }
    }
}

@Composable
private fun AppRow(app: App, icon: ImageBitmap?, marked: Boolean?, onTap: () -> Unit) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .height(52.dp)
            .clip(controlShape)
            .clickable(onClick = onTap)
            .padding(horizontal = 8.dp)
            .testTag("app-${app.name}"),
    ) {
        if (marked != null) BasicText(if (marked) "[x] " else "[ ] ", style = baseStyle.copy(color = accentColor))
        AppIcon(app, icon, 32.dp)
        Spacer(Modifier.width(12.dp))
        BasicText(app.name, style = baseStyle, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
private fun EmptyLine() {
    BasicText("(empty)", style = baseStyle.copy(color = dimColor), modifier = Modifier.padding(12.dp))
}

@Composable
private fun MenuLine(text: String, tag: String, onTap: () -> Unit) {
    BasicText(
        text,
        style = baseStyle.copy(color = dimColor),
        modifier = Modifier
            .fillMaxWidth()
            .clip(controlShape)
            .clickable(onClick = onTap)
            .padding(horizontal = 12.dp, vertical = 12.dp)
            .testTag(tag),
    )
}
