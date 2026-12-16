package io.github.leonardroepcke.launcher.core

private val protectedNames = setOf("alias", "unalias")

fun parseAlias(arguments: List<String>): Command {
    if (arguments.isEmpty()) return Command.Alias(null, null)
    val text = arguments.joinToString(" ")
    val name = text.substringBefore('=').trim().lowercase()
    if ('=' !in text) return Command.Alias(name, null)
    val value = text.substringAfter('=').trim()
    if (name.isEmpty() || value.isEmpty()) return Command.Usage("usage: alias name=command")
    return Command.Alias(name, value)
}

fun runAlias(command: Command.Alias, config: Config, cwd: String?): Outcome {
    val unchanged = Outcome(emptyList(), config, cwd)
    val name = command.name ?: return unchanged.copy(lines = aliasLines(config.aliases))
    val value = command.value ?: return unchanged.copy(lines = listOf(showAlias(name, config.aliases)))
    if (!isValidFolderName(name)) return unchanged.copy(lines = listOf(error("alias: invalid name: $name")))
    if (name in protectedNames) return unchanged.copy(lines = listOf(error("alias: $name can't be redefined")))
    return Outcome(listOf(output("$name=$value")), config.copy(aliases = config.aliases + (name to value)), cwd)
}

fun runUnalias(names: List<String>, config: Config, cwd: String?): Outcome {
    val wanted = names.map { it.lowercase() }
    val (known, missing) = wanted.partition { it in config.aliases }
    val lines = missing.map { error("unalias: no such alias: $it") } + known.map { output("removed alias $it") }
    return Outcome(lines, config.copy(aliases = config.aliases - known.toSet()), cwd)
}

private fun aliasLines(aliases: Map<String, String>): List<Line> {
    if (aliases.isEmpty()) return listOf(output("(no aliases)"))
    return aliases.toSortedMap().map { (name, value) -> output("$name=$value") }
}

private fun showAlias(name: String, aliases: Map<String, String>): Line {
    val value = aliases[name] ?: return error("alias: no such alias: $name")
    return output("$name=$value")
}

fun expandAlias(input: String, aliases: Map<String, String>): String = expandFrom(input, aliases, emptySet())

private tailrec fun expandFrom(input: String, aliases: Map<String, String>, used: Set<String>): String {
    val trimmed = input.trimStart()
    val first = trimmed.takeWhile { !it.isWhitespace() && it != '|' }
    val name = first.lowercase()
    val value = aliases[name] ?: return input
    if (name in used) return input
    return expandFrom(value + trimmed.drop(first.length), aliases, used + name)
}
