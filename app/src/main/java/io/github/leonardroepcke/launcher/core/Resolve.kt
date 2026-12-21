package io.github.leonardroepcke.launcher.core

data class App(
    val label: String,
    val packageName: String,
    val activityName: String,
    val name: String = commandName(label),
    val category: String = otherCategory,
) {
    val key: String = "$packageName/$activityName"
}

sealed interface Resolution {
    data class Found(val app: App) : Resolution
    data object NotFound : Resolution
}

private val whitespace = Regex("\\s+")

fun commandName(label: String): String =
    label.trim().lowercase().replace(whitespace, "-")

fun sortedByName(apps: List<App>): List<App> = apps.sortedWith(compareBy({ it.name }, { it.packageName }))

fun withUniqueNames(apps: List<App>): List<App> {
    val ordered = apps
        .map { commandName(it.label) to it }
        .sortedWith(compareBy({ it.first }, { it.second.packageName }, { it.second.activityName }))
    val taken = HashSet<String>(ordered.size * 2)
    return ordered.map { (base, app) ->
        val name = generateSequence(1) { it + 1 }.map { if (it == 1) base else "$base-$it" }.first { it !in taken }
        taken += name
        app.copy(name = name)
    }
}

fun displayName(app: App, config: Config): String = if (isHidden(config, app)) ".${app.name}" else app.name

data class NameQuery(val folder: FolderRef?, val visibility: Visibility, val name: String)

fun parseNameQuery(raw: String, config: Config, cwd: String?): NameQuery? {
    val text = raw.trim()
    val slash = text.lastIndexOf('/')
    val folder = when {
        slash < 0 -> null
        text.startsWith("./") && slash == 1 -> FolderRef(cwd)
        else -> resolveFolder(text.substring(0, slash).ifEmpty { "~" }, config, cwd) ?: return null
    }
    val last = text.substring(slash + 1)
    val visibility = if (last.startsWith(".")) Visibility.Hidden else Visibility.Visible
    return NameQuery(folder, visibility, commandName(last.removePrefix(".")))
}

fun resolveApp(
    query: String,
    apps: List<App>,
    config: Config,
    cwd: String? = null,
    visibility: Visibility? = null,
    onlyHere: Boolean = false,
): Resolution {
    val parsed = parseNameQuery(query, config, cwd) ?: return Resolution.NotFound
    if (parsed.name.isEmpty()) return Resolution.NotFound
    val wanted = visibility ?: parsed.visibility
    val folder = parsed.folder ?: if (onlyHere) FolderRef(cwd) else null
    val pool = sortedByName(apps)
        .filter { visibilityOf(config, it) == wanted }
        .filter { folder == null || folderOf(config, it) == folder.name }
    val local = pool.filter { folderOf(config, it) == cwd }
    val match = local.named(parsed.name) ?: pool.named(parsed.name)
        ?: local.prefixed(parsed.name) ?: pool.prefixed(parsed.name)
    return if (match == null) Resolution.NotFound else Resolution.Found(match)
}

private fun List<App>.named(name: String): App? = firstOrNull { it.name == name }

private fun List<App>.prefixed(name: String): App? = firstOrNull { it.name.startsWith(name) }

fun foundApp(resolution: Resolution): App? = (resolution as? Resolution.Found)?.app
