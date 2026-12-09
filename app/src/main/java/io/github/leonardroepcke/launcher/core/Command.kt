package io.github.leonardroepcke.launcher.core

sealed interface Command {
    data object Empty : Command
    data object Ls : Command
    data object Help : Command
    data object Clear : Command
    data object Home : Command
    data class Open(val query: String) : Command
    data class Unknown(val input: String) : Command
}

fun parse(input: String): Command {
    val words = input.trim().split(Regex("\\s+")).filter { it.isNotEmpty() }
    if (words.isEmpty()) return Command.Empty
    val arguments = words.drop(1).joinToString(" ")
    return when (words.first().lowercase()) {
        "ls" -> if (arguments.isEmpty()) Command.Ls else Command.Unknown(input.trim())
        "help" -> Command.Help
        "clear" -> Command.Clear
        "home" -> if (arguments.isEmpty()) Command.Home else Command.Open(words.joinToString(" "))
        "open" -> if (arguments.isEmpty()) Command.Unknown(input.trim()) else Command.Open(arguments)
        else -> Command.Open(words.joinToString(" "))
    }
}
