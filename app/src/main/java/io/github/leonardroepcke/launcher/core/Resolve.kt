package io.github.leonardroepcke.launcher.core

data class App(val label: String, val packageName: String, val activityName: String) {
    val name: String = commandName(label)
}

sealed interface Resolution {
    data class Found(val app: App) : Resolution
    data object NotFound : Resolution
}

fun commandName(label: String): String =
    label.trim().lowercase().replace(Regex("\\s+"), "-")

fun sortedByName(apps: List<App>): List<App> = apps.sortedWith(compareBy({ it.name }, { it.packageName }))

fun resolveApp(query: String, apps: List<App>): Resolution {
    val wanted = commandName(query)
    if (wanted.isEmpty()) return Resolution.NotFound
    val sorted = sortedByName(apps)
    val match = sorted.firstOrNull { it.name == wanted } ?: sorted.firstOrNull { it.name.startsWith(wanted) }
    return if (match == null) Resolution.NotFound else Resolution.Found(match)
}

fun complete(input: String, apps: List<App>): String {
    val trimmed = input.trimStart()
    val hasOpen = trimmed.lowercase().startsWith("open ")
    val query = if (hasOpen) trimmed.drop("open ".length).trim() else trimmed.trim()
    val resolution = resolveApp(query, apps)
    if (resolution !is Resolution.Found) return input
    return if (hasOpen) "open ${resolution.app.name}" else resolution.app.name
}
