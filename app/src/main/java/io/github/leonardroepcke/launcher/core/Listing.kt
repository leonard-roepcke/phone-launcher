package io.github.leonardroepcke.launcher.core

fun listLines(command: Command.Ls, apps: List<App>, config: Config, cwd: String?): List<Line> {
    if (command.targets.isEmpty()) return listOf(output(listFolder(cwd, apps, config, command.showHidden)))
    return command.targets.map { target -> listTarget(target, apps, config, cwd, command.showHidden) }
}

private fun listTarget(target: String, apps: List<App>, config: Config, cwd: String?, showHidden: Boolean): Line {
    val folder = resolveFolder(target, config, cwd)
    if (folder != null) return output(listFolder(folder.name, apps, config, showHidden))
    val pool = if (showHidden) apps else apps.filterNot { isHidden(config, it) }
    val pattern = if (isGlob(target)) target else commandName(target)
    val matches = sortedByName(pool).filter { globMatches(pattern, it.name) }
    if (matches.isEmpty()) return error("ls: $target: no such app or folder")
    return output(matches.joinToString("  ") { path(it, config) })
}

fun listFolder(folder: String?, apps: List<App>, config: Config, showHidden: Boolean): String {
    val subfolders = if (folder == null) config.folders.sorted().map { "$it/" } else emptyList()
    val contained = sortedByName(apps)
        .filter { folderOf(config, it) == folder }
        .filter { showHidden || !isHidden(config, it) }
        .map { displayName(it, config) }
    val entries = subfolders + contained
    return if (entries.isEmpty()) "(empty)" else entries.joinToString("  ")
}

private fun displayName(app: App, config: Config): String = if (isHidden(config, app)) ".${app.name}" else app.name

private fun path(app: App, config: Config): String {
    val folder = folderOf(config, app)
    val name = displayName(app, config)
    return if (folder == null) name else "$folder/$name"
}
