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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.leonardroepcke.launcher.core.App
import io.github.leonardroepcke.launcher.core.Category
import io.github.leonardroepcke.launcher.core.Event
import io.github.leonardroepcke.launcher.core.Menu

private const val categoryColumns = 3

@Composable
fun MenuPanel(menu: Menu, categories: List<Category>, icons: Map<String, ImageBitmap?>, onEvent: (Event) -> Unit) {
    when (menu) {
        Menu.Closed -> Unit
        Menu.Categories -> CategoryGrid(categories) { onEvent(Event.CategoryTapped(it)) }
        is Menu.Apps -> AppList(menu, categories.find { it.name == menu.category }, icons, onEvent)
    }
}

@Composable
private fun CategoryGrid(categories: List<Category>, onTap: (String) -> Unit) {
    Column(
        modifier = Modifier.fillMaxWidth().padding(top = 8.dp).testTag("categories"),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        categories.chunked(categoryColumns).forEach { row ->
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                row.forEach { category ->
                    TextButton(category.name, "cat-${category.name}", primary = false) { onTap(category.name) }
                }
                repeat(categoryColumns - row.size) { Spacer(Modifier.weight(1f)) }
            }
        }
    }
}

@Composable
private fun AppList(menu: Menu.Apps, category: Category?, icons: Map<String, ImageBitmap?>, onEvent: (Event) -> Unit) {
    val shown = if (menu.expanded) category?.all.orEmpty() else category?.top.orEmpty()
    val remaining = category?.all.orEmpty().size - shown.size
    Column(modifier = Modifier.fillMaxWidth().padding(top = 8.dp).panel().testTag("app-list")) {
        MenuLine("< ${menu.category}", "menu-back") { onEvent(Event.BackPressed) }
        LazyColumn(modifier = Modifier.heightIn(max = 364.dp)) {
            items(shown, key = { it.key }) { app -> AppRow(app, icons[app.key]) { onEvent(Event.AppTapped(app)) } }
        }
        if (remaining > 0) MenuLine("+ $remaining more", "menu-more") { onEvent(Event.MoreTapped) }
    }
}

@Composable
private fun AppRow(app: App, icon: ImageBitmap?, onTap: () -> Unit) {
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
        AppIcon(app, icon, 32.dp)
        Spacer(Modifier.width(12.dp))
        BasicText(app.name, style = baseStyle, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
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
