package io.github.leonardroepcke.launcher.core

sealed interface Menu {
    data object Closed : Menu
    data object Categories : Menu
    data class Apps(val category: String, val expanded: Boolean = false) : Menu
}

const val openCommand = "open"

val barCommands: List<String> = listOf(openCommand, "ctl", "torch", "wifi", "clear")

fun menuBack(menu: Menu): Menu = when (menu) {
    is Menu.Apps -> Menu.Categories
    Menu.Categories, Menu.Closed -> Menu.Closed
}

fun menuExpanded(menu: Menu): Menu = if (menu is Menu.Apps) menu.copy(expanded = true) else menu

fun menuToggled(menu: Menu): Menu = if (menu == Menu.Closed) Menu.Categories else Menu.Closed
