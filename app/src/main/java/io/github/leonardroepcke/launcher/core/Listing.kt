package io.github.leonardroepcke.launcher.core

private data class Entry(val label: String, val app: App?)

fun listLines(command: Command.Ls, apps: List<App>, config: Config, cwd: String?): List<Line> {
    if (command.targets.isEmpty()) return folderLines(cwd, apps, config, command)
    return command.targets.flatMap { target -> targetLines(target, apps, config, cwd, command) }
}

private fun targetLines(target: String, apps: List<App>, config: Config, cwd: String?, command: Command.Ls): List<Line> {
    val folder = resolveFolder(target, config, cwd)
    if (folder != null) return folderLines(folder.name, apps, config, command)
    val dotted = target.startsWith(".")
    val pattern = if (isGlob(target)) target.removePrefix(".") else commandName(target.removePrefix("."))
    val matches = sortedByName(apps)
        .filter { if (dotted) isHidden(config, it) else command.showHidden || !isHidden(config, it) }
        .filter { globMatches(pattern, it.name) }
    if (matches.isEmpty()) return listOf(error("ls: $target: no such app or folder"))
    return render(matches.map { Entry(path(it, config), it) }, command.long)
}

private fun folderLines(folder: String?, apps: List<App>, config: Config, command: Command.Ls): List<Line> {
    val subfolders = if (folder == null) config.folders.sorted().map { Entry("$it/", null) } else emptyList()
    val inside = sortedByName(apps).filter { folderOf(config, it) == folder }
    val contained = inside
        .filter { command.showHidden || !isHidden(config, it) }
        .map { Entry(displayName(it, config), it) }
    val entries = subfolders + contained
    if (entries.isNotEmpty()) return render(entries, command.long)
    val allHidden = inside.isNotEmpty() && !command.showHidden
    return listOf(output(if (allHidden) "(all hidden: ls -a shows them, unhide <app>)" else "(empty)"))
}

private fun render(entries: List<Entry>, long: Boolean): List<Line> {
    if (!long) return listOf(output(entries.joinToString("  ") { it.label }))
    val width = entries.maxOf { it.label.length }
    return entries.map { entry ->
        output(if (entry.app == null) entry.label else "${entry.label.padEnd(width)}  ${entry.app.packageName}")
    }
}

private fun path(app: App, config: Config): String {
    val folder = folderOf(config, app)
    val name = displayName(app, config)
    return if (folder == null) name else "$folder/$name"
}
