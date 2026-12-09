package io.github.leonardroepcke.launcher.core

data class App(val label: String, val packageName: String, val activityName: String) {
    val name: String = commandName(label)
    val key: String = "$packageName/$activityName"
}

sealed interface Resolution {
    data class Found(val app: App) : Resolution
    data object NotFound : Resolution
}

fun commandName(label: String): String =
    label.trim().lowercase().replace(Regex("\\s+"), "-")

fun sortedByName(apps: List<App>): List<App> = apps.sortedWith(compareBy({ it.name }, { it.packageName }))

fun resolveApp(query: String, apps: List<App>, config: Config = Config()): Resolution {
    val wanted = commandName(query)
    if (wanted.isEmpty()) return Resolution.NotFound
    val sorted = sortedByName(apps)
    val exact = sorted.firstOrNull { it.name == wanted }
    val match = exact ?: sorted.firstOrNull { it.name.startsWith(wanted) && !isHidden(config, it) }
    return if (match == null) Resolution.NotFound else Resolution.Found(match)
}

fun complete(input: String, apps: List<App>, config: Config = Config()): String {
    if (input.isBlank() || input.endsWith(" ")) return input
    val words = input.trimStart().split(Regex("\\s+"))
    val prefix = words.last().lowercase()
    val candidates = completionCandidates(words, apps, config)
    val match = candidates.firstOrNull { it == prefix } ?: candidates.firstOrNull { it.startsWith(prefix) } ?: return input
    return (words.dropLast(1) + match).joinToString(" ")
}

private fun completionCandidates(words: List<String>, apps: List<App>, config: Config): List<String> {
    val visible = apps.filterNot { isHidden(config, it) }.map { it.name }
    val hidden = apps.filter { isHidden(config, it) }.map { it.name }
    val folders = config.folders.toList()
    val candidates = when (words.first().lowercase()) {
        "cd", "rmdir" -> folders
        "unhide" -> hidden
        "hide", "open" -> visible
        "ls", "mv" -> folders + visible
        else -> commandNames + visible
    }
    val pool = if (words.size == 1) commandNames + visible else candidates
    return pool.distinct().sorted()
}
