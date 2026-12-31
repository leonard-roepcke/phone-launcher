package io.github.leonardroepcke.launcher.core

sealed interface Command {
    data object Clear : Command
    data object Home : Command
    data object Notifs : Command
    data object Ctl : Command
    data object Contacts : Command
    data object Undo : Command
    data object SortAgain : Command
    data class Flip(val switch: Switch) : Command
    data class Call(val name: String) : Command
    data class Fallow(val line: String) : Command
    data class Quick(val link: QuickLink) : Command
    data class Theme(val name: String) : Command
    data class Pin(val app: App, val slot: Int = dockEnd, val filed: Boolean = false) : Command
    data class Unpin(val app: App) : Command
    data class MoveApps(val apps: List<App>, val folder: String) : Command
    data class Uninstall(val app: App) : Command
    data class Keep(val app: App) : Command
    data class MakeFolder(val path: String, val apps: List<App> = emptyList()) : Command
    data class RemoveFolder(val path: String) : Command
    data class MoveFolder(val source: String, val target: String) : Command
}

fun commandLine(command: Command): String = when (command) {
    Command.Clear -> "clear"
    Command.Home -> "home"
    Command.Notifs -> "notifs"
    Command.Ctl -> "ctl"
    Command.Contacts -> "call"
    Command.Undo -> "undo"
    Command.SortAgain -> "sort --again"
    is Command.Flip -> command.switch.label
    is Command.Call -> "call ${command.name}"
    is Command.Fallow -> command.line
    is Command.Quick -> command.link.line
    is Command.Theme -> "theme ${command.name}"
    is Command.Pin -> "pin ${command.app.name}"
    is Command.Unpin -> "unpin ${command.app.name}"
    is Command.MoveApps -> moveLine(command.apps, command.folder)
    is Command.Uninstall -> "uninstall ${command.app.name}"
    is Command.Keep -> "keep ${command.app.name}"
    is Command.MakeFolder -> makeLine(command)
    is Command.RemoveFolder -> "rmdir ${folderLabel(command.path)}"
    is Command.MoveFolder -> "mv ${folderLabel(command.source)} ${folderLabel(command.target)}"
}

private fun moveLine(apps: List<App>, folder: String): String =
    "mv ${apps.joinToString(" ") { it.name }} ${folderLabel(folder)}"

private fun makeLine(command: Command.MakeFolder): String {
    val made = "mkdir ${folderLabel(command.path)}"
    return if (command.apps.isEmpty()) made else "$made && ${moveLine(command.apps, command.path)}"
}
