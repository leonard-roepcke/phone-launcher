package io.github.leonardroepcke.launcher.core

data class Outcome(val lines: List<Line>, val config: Config, val cwd: String?, val effect: Effect? = null)

fun prompt(cwd: String?): String = if (cwd == null) "~ $" else "~/$cwd $"

fun output(text: String): Line = Line(text, LineKind.Output)

fun error(text: String): Line = Line(text, LineKind.Error)

fun execute(command: Command, apps: List<App>, config: Config, cwd: String?): Outcome {
    val unchanged = Outcome(emptyList(), config, cwd)
    return when (command) {
        is Command.Ls -> unchanged.copy(lines = listLines(command, apps, config, cwd))
        is Command.Cd -> changeDirectory(command.target, config, cwd)
        is Command.Mkdir -> makeFolders(command.names, config, cwd)
        is Command.Rmdir -> removeFolders(command.names, config, cwd)
        is Command.Mv -> move(command, apps, config, cwd)
        is Command.Hide -> setHidden(command.patterns, apps, config, cwd, hide = true)
        is Command.Unhide -> setHidden(command.patterns, apps, config, cwd, hide = false)
        is Command.Pin -> setPinned(command.patterns, apps, config, cwd, pin = true)
        is Command.Unpin -> setPinned(command.patterns, apps, config, cwd, pin = false)
        is Command.Theme -> switchTheme(command.name, config, cwd)
        is Command.Alias -> runAlias(command, config, cwd)
        is Command.Unalias -> runUnalias(command.names, config, cwd)
        is Command.Usage -> unchanged.copy(lines = listOf(error(command.text)))
        else -> unchanged
    }
}

private fun switchTheme(name: String?, config: Config, cwd: String?): Outcome {
    if (name == null) return Outcome(themeListLines(themeOf(config).name).map { output(it) }, config, cwd)
    val theme = themeNamed(name) ?: return Outcome(listOf(error("theme: unknown: $name (type theme to list)")), config, cwd)
    return Outcome(listOf(output("theme: ${theme.name}")), config.copy(theme = theme.name), cwd)
}

private fun changeDirectory(target: String?, config: Config, cwd: String?): Outcome {
    val destination = resolveFolder(target ?: "~", config, cwd)
        ?: return Outcome(listOf(error("cd: no such folder: $target")), config, cwd)
    return Outcome(emptyList(), config, destination.name)
}

private fun makeFolders(names: List<String>, config: Config, cwd: String?): Outcome =
    names.fold(Outcome(emptyList(), config, cwd)) { outcome, raw ->
        val name = raw.lowercase().removeSuffix("/")
        val line = when {
            !isValidFolderName(name) -> error("mkdir: invalid name: $raw")
            name in outcome.config.folders -> error("mkdir: $name/ exists")
            else -> output("created $name/")
        }
        val folders = if (line.kind == LineKind.Output) outcome.config.folders + name else outcome.config.folders
        outcome.copy(lines = outcome.lines + line, config = outcome.config.copy(folders = folders))
    }

private fun removeFolders(names: List<String>, config: Config, cwd: String?): Outcome =
    names.fold(Outcome(emptyList(), config, cwd)) { outcome, raw ->
        val name = raw.lowercase().removeSuffix("/")
        if (name !in outcome.config.folders) return@fold outcome.copy(lines = outcome.lines + error("rmdir: no such folder: $raw"))
        val moved = outcome.config.placement.count { it.value == name }
        val nextConfig = outcome.config.copy(
            folders = outcome.config.folders - name,
            placement = outcome.config.placement.filterValues { it != name },
        )
        val nextCwd = if (outcome.cwd == name) null else outcome.cwd
        Outcome(outcome.lines + output("removed $name/, $moved apps moved to ~"), nextConfig, nextCwd)
    }

private fun move(command: Command.Mv, apps: List<App>, config: Config, cwd: String?): Outcome {
    val folder = resolveFolder(command.destination, config, cwd)
        ?: return Outcome(listOf(error("mv: no such folder: ${command.destination} (mkdir it first)")), config, cwd)
    val destination = folder.name
    val (found, missing) = expand(command.sources, apps, config, cwd, visibility = null)
    val placement = found.fold(config.placement) { current, app ->
        if (destination == null) current - app.key else current + (app.key to destination)
    }
    val target = if (destination == null) "~" else "$destination/"
    val lines = missing.map { error("mv: not found: $it") } +
        found.map { output("${displayName(it, config)} -> $target") }
    return Outcome(lines, config.copy(placement = placement), cwd)
}

private fun setHidden(patterns: List<String>, apps: List<App>, config: Config, cwd: String?, hide: Boolean): Outcome {
    val visibility = if (hide) Visibility.Visible else Visibility.Hidden
    val (found, missing) = expand(patterns, apps, config, cwd, visibility)
    val keys = found.map { it.key }.toSet()
    val shown = if (hide) config.shown - keys else config.shown + keys
    val verb = if (hide) "hidden" else "visible"
    val command = if (hide) "hide" else "unhide"
    val lines = missing.map { error("$command: not found: $it") } + found.map { output("$verb: ${it.name}") }
    return Outcome(lines, config.copy(shown = shown), cwd)
}

const val maxPinned = 8

private fun setPinned(patterns: List<String>, apps: List<App>, config: Config, cwd: String?, pin: Boolean): Outcome {
    val (found, missing) = expand(patterns, apps, config, cwd, visibility = null)
    val command = if (pin) "pin" else "unpin"
    val keys = found.map { it.key }
    val pinned = if (pin) (config.pinned + keys).distinct() else config.pinned - keys.toSet()
    if (pinned.size > maxPinned) return Outcome(listOf(error("pin: at most $maxPinned apps, unpin one first")), config, cwd)
    val verb = if (pin) "pinned" else "unpinned"
    val lines = missing.map { error("$command: not found: $it") } + found.map { output("$verb: ${it.name}") }
    return Outcome(lines, config.copy(pinned = pinned), cwd)
}

fun expand(
    patterns: List<String>,
    apps: List<App>,
    config: Config,
    cwd: String?,
    visibility: Visibility?,
): Pair<List<App>, List<String>> {
    val results = patterns.map { pattern ->
        val matches = if (isGlob(pattern)) {
            val wanted = visibility ?: if (pattern.startsWith(".")) Visibility.Hidden else Visibility.Visible
            sortedByName(apps)
                .filter { visibilityOf(config, it) == wanted }
                .filter { globMatches(pattern.removePrefix("."), it.name) }
        } else {
            val direct = foundApp(resolveApp(pattern, apps, config, cwd, visibility))
            val anyVisibility = direct ?: if (visibility == null) foundApp(resolveApp(pattern, apps, config, cwd, Visibility.Hidden)) else null
            listOfNotNull(anyVisibility)
        }
        pattern to matches
    }
    val found = results.flatMap { it.second }.distinct()
    val missing = results.filter { it.second.isEmpty() }.map { it.first }
    return found to missing
}
