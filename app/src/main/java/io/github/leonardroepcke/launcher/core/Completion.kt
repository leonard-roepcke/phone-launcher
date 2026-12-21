package io.github.leonardroepcke.launcher.core

data class Completion(val input: String, val options: List<String>)

fun complete(input: String, apps: List<App>, config: Config, cwd: String? = null): Completion {
    val unchanged = Completion(input, emptyList())
    if (input.isBlank() || input.endsWith(" ")) return unchanged
    val words = input.trimStart().split(Regex("\\s+"))
    val prefix = words.last().lowercase()
    val matches = completionCandidates(words, apps, config, cwd).filter { it.startsWith(prefix) }
    if (matches.isEmpty()) return unchanged
    val common = matches.reduce { shared, word -> shared.commonPrefixWith(word) }
    if (common.length > prefix.length) return Completion((words.dropLast(1) + common).joinToString(" "), emptyList())
    return if (matches.size == 1) unchanged else Completion(input, matches)
}

private fun completionCandidates(words: List<String>, apps: List<App>, config: Config, cwd: String?): List<String> {
    val dotted = words.last().startsWith(".")
    val hiddenApps = apps.filter { isHidden(config, it) }
    val visible = apps.filterNot { isHidden(config, it) }.map { it.name }
    val hidden = hiddenApps.map { ".${it.name}" }
    val folders = config.folders.map { "$it/" }
    val openable = { openCandidates(words.last(), apps, config, cwd) }
    if (words.size == 1) return (commandNames + config.aliases.keys + openable()).distinct().sorted()
    val candidates = when (words.first().lowercase()) {
        "cd", "rmdir" -> folders
        "unhide" -> if (dotted) hidden else hiddenApps.map { it.name }
        "hide" -> visible
        "mkdir" -> emptyList()
        "bt", "bluetooth", "torch", "dnd" -> listOf("on", "off")
        "bright", "vol" -> emptyList()
        "theme" -> themeNames
        in fallowWords -> fallowCandidates(words, apps)
        "ls", "mv" -> folders + if (dotted) hidden else visible
        else -> openable()
    }
    return candidates.distinct().sorted()
}

private fun openCandidates(word: String, apps: List<App>, config: Config, cwd: String?): List<String> {
    val slash = word.lastIndexOf('/')
    val folderText = if (slash < 0) "" else word.substring(0, slash + 1)
    val folder = if (folderText.isEmpty()) FolderRef(cwd) else resolveFolder(folderText, config, cwd) ?: return emptyList()
    val wanted = if (word.substring(slash + 1).startsWith(".")) Visibility.Hidden else Visibility.Visible
    val names = apps
        .filter { folderOf(config, it) == folder.name && visibilityOf(config, it) == wanted }
        .map { folderText + displayName(it, config) }
    val subfolders = if (folderText.isEmpty() && cwd == null) config.folders.map { "$it/" } else emptyList()
    return names + subfolders
}
