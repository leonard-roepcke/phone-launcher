package io.github.leonardroepcke.launcher.core

data class Completion(val input: String, val options: List<String>)

fun complete(input: String, apps: List<App>, config: Config): Completion {
    val unchanged = Completion(input, emptyList())
    if (input.isBlank() || input.endsWith(" ")) return unchanged
    val words = input.trimStart().split(Regex("\\s+"))
    val prefix = words.last().lowercase()
    val matches = completionCandidates(words, apps, config).filter { it.startsWith(prefix) }
    if (matches.isEmpty()) return unchanged
    val common = matches.reduce { shared, word -> shared.commonPrefixWith(word) }
    if (common.length > prefix.length) return Completion((words.dropLast(1) + common).joinToString(" "), emptyList())
    return if (matches.size == 1) unchanged else Completion(input, matches)
}

private fun completionCandidates(words: List<String>, apps: List<App>, config: Config): List<String> {
    val dotted = words.last().startsWith(".")
    val hiddenApps = apps.filter { isHidden(config, it) }
    val visible = apps.filterNot { isHidden(config, it) }.map { it.name }
    val hidden = hiddenApps.map { ".${it.name}" }
    val names = if (dotted) hidden else visible
    val folders = config.folders.map { "$it/" }
    if (words.size == 1) return (commandNames + names).distinct().sorted()
    val candidates = when (words.first().lowercase()) {
        "cd", "rmdir" -> folders
        "unhide" -> if (dotted) hidden else hiddenApps.map { it.name }
        "hide" -> visible
        "mkdir" -> emptyList()
        "ls", "mv" -> folders + names
        else -> names
    }
    return candidates.distinct().sorted()
}
