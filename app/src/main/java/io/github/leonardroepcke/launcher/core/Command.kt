package io.github.leonardroepcke.launcher.core

sealed interface Command {
    data object Empty : Command
    data object Help : Command
    data object Clear : Command
    data object Home : Command
    data class Ls(val showHidden: Boolean, val targets: List<String>, val long: Boolean = false) : Command
    data class Cd(val target: String?) : Command
    data class Mkdir(val names: List<String>) : Command
    data class Rmdir(val names: List<String>) : Command
    data class Mv(val sources: List<String>, val destination: String) : Command
    data class Hide(val patterns: List<String>) : Command
    data class Unhide(val patterns: List<String>) : Command
    data class Pin(val patterns: List<String>) : Command
    data class Unpin(val patterns: List<String>) : Command
    data object Notifs : Command
    data object Ctl : Command
    data class Theme(val name: String?) : Command
    data class Control(val action: ControlAction) : Command
    data class Open(val query: String) : Command
    data class Call(val query: String) : Command
    data class Usage(val text: String) : Command
    data class Alias(val name: String?, val value: String?) : Command
    data class Unalias(val names: List<String>) : Command
    data class Fallow(val line: String) : Command
    data class Pipe(val source: Command, val filters: List<Filter>) : Command
}

val commandNames = (
    listOf("alias", "call", "cd", "clear", "help", "hide", "home", "ls", "mkdir", "mv", "notifs", "o", "open", "pin", "rmdir", "theme", "unalias", "unhide", "unpin") +
        controlWords + fallowWords
    ).distinct().sorted()

fun parse(input: String): Command {
    val words = input.trim().split(Regex("\\s+")).filter { it.isNotEmpty() }
    if (words.isEmpty()) return Command.Empty
    val arguments = words.drop(1)
    val word = words.first().lowercase()
    if (word == "alias" && '=' in input) return parseAlias(arguments)
    if ('|' in input) return parsePipe(input)
    parseControl(word, arguments)?.let { return it }
    parseFallow(word, arguments)?.let { return it }
    return when (word) {
        "ls" -> parseLs(arguments)
        "cd" -> if (arguments.size <= 1) Command.Cd(arguments.firstOrNull()) else Command.Usage("usage: cd <folder>")
        "mkdir" -> needs(arguments, "usage: mkdir <folder>") { Command.Mkdir(it) }
        "rmdir" -> needs(arguments, "usage: rmdir <folder>") { Command.Rmdir(it) }
        "mv" -> if (arguments.size >= 2) Command.Mv(arguments.dropLast(1), arguments.last()) else Command.Usage("usage: mv <app>... <folder>")
        "hide" -> needs(arguments, "usage: hide <app>...") { Command.Hide(it) }
        "unhide" -> needs(arguments, "usage: unhide <app>...") { Command.Unhide(it) }
        "pin" -> needs(arguments, "usage: pin <app>...") { Command.Pin(it) }
        "unpin" -> needs(arguments, "usage: unpin <app>...") { Command.Unpin(it) }
        "notifs" -> Command.Notifs
        "ctl" -> Command.Ctl
        "theme" -> if (arguments.size <= 1) Command.Theme(arguments.firstOrNull()) else Command.Usage("usage: theme [name]")
        "call" -> needs(arguments, "usage: call <name|number>") { Command.Call(it.joinToString(" ")) }
        "alias" -> parseAlias(arguments)
        "unalias" -> needs(arguments, "usage: unalias <name>...") { Command.Unalias(it) }
        "open", "o" -> needs(arguments, "usage: open <name>") { Command.Open(it.joinToString(" ")) }
        "help" -> Command.Help
        "clear" -> Command.Clear
        "home" -> if (arguments.isEmpty()) Command.Home else Command.Open(words.joinToString(" "))
        else -> Command.Open(words.joinToString(" "))
    }
}

private fun needs(arguments: List<String>, usage: String, build: (List<String>) -> Command): Command =
    if (arguments.isEmpty()) Command.Usage(usage) else build(arguments)

private fun parseLs(arguments: List<String>): Command {
    val (flags, targets) = arguments.partition { it.startsWith("-") && it.length > 1 }
    val letters = flags.joinToString("") { it.drop(1) }
    if (letters.any { it != 'a' && it != 'l' }) return Command.Usage("usage: ls [-al] [folder|pattern]...")
    return Command.Ls(showHidden = 'a' in letters, targets = targets, long = 'l' in letters)
}
