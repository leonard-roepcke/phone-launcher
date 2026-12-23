package io.github.leonardroepcke.launcher.core

sealed interface Command {
    data object Clear : Command
    data object Home : Command
    data object Notifs : Command
    data object Ctl : Command
    data object Contacts : Command
    data class Flip(val switch: Switch) : Command
    data class Call(val name: String) : Command
    data class Fallow(val line: String) : Command
    data class Theme(val name: String) : Command
    data class Pin(val app: App) : Command
    data class Unpin(val app: App) : Command
    data class MoveApps(val apps: List<App>, val folder: String) : Command
    data class MakeFolder(val path: String) : Command
    data class RemoveFolder(val path: String) : Command
    data class MoveFolder(val source: String, val target: String) : Command
}

fun commandLine(command: Command): String = when (command) {
    Command.Clear -> "clear"
    Command.Home -> "home"
    Command.Notifs -> "notifs"
    Command.Ctl -> "ctl"
    Command.Contacts -> "call"
    is Command.Flip -> command.switch.label
    is Command.Call -> "call ${command.name}"
    is Command.Fallow -> command.line
    is Command.Theme -> "theme ${command.name}"
    is Command.Pin -> "pin ${command.app.name}"
    is Command.Unpin -> "unpin ${command.app.name}"
    is Command.MoveApps -> "mv ${command.apps.joinToString(" ") { it.name }} ${folderLabel(command.folder)}"
    is Command.MakeFolder -> "mkdir ${folderLabel(command.path)}"
    is Command.RemoveFolder -> "rmdir ${folderLabel(command.path)}"
    is Command.MoveFolder -> "mv ${folderLabel(command.source)} ${folderLabel(command.target)}"
}
