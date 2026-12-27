package io.github.leonardroepcke.launcher.core

data class Outcome(val lines: List<Line>, val config: Config)

const val prompt = "~ $"
const val maxPinned = 8

fun output(text: String): Line = Line(text, LineKind.Output)

fun error(text: String): Line = Line(text, LineKind.Error)

fun execute(command: Command, apps: List<App>, config: Config): Outcome = when (command) {
    is Command.Theme -> Outcome(emptyList(), config.copy(theme = command.name))
    is Command.Pin -> pin(command, apps, config)
    is Command.Unpin -> Outcome(emptyList(), config.copy(pinned = config.pinned - command.app.key))
    is Command.MoveApps -> Outcome(emptyList(), filed(config, command.apps, command.folder))
    is Command.Keep -> Outcome(emptyList(), markSorted(config, listOf(command.app)))
    Command.SortAgain -> Outcome(emptyList(), config.copy(sorted = emptySet()))
    is Command.MakeFolder -> Outcome(emptyList(), filed(addFolder(config, command.path), command.apps, command.path))
    is Command.MoveFolder -> Outcome(emptyList(), moveFolder(config, apps, command.source, command.target))
    is Command.RemoveFolder -> remove(command.path, apps, config)
    else -> Outcome(emptyList(), config)
}

private fun filed(config: Config, apps: List<App>, folder: String): Config =
    markSorted(placeApps(config, apps, folder), apps)

private fun pin(command: Command.Pin, apps: List<App>, config: Config): Outcome {
    val pinned = pinnedKeys(command, apps, config)
    if (pinned.size > maxPinned) return Outcome(listOf(error("pin: at most $maxPinned apps, unpin one first")), config)
    return Outcome(emptyList(), config.copy(pinned = pinned))
}

private fun pinnedKeys(command: Command.Pin, apps: List<App>, config: Config): List<String> {
    if (command.slot == null) return (config.pinned + command.app.key).distinct()
    val visible = dockApps(config, apps).map { it.key }
    val arranged = insertedAt(visible, command.app.key, command.slot)
    if (arranged == visible) return config.pinned
    return arranged + (config.pinned - visible.toSet() - command.app.key)
}

private fun remove(path: String, apps: List<App>, config: Config): Outcome {
    val moved = appsIn(config, apps, path).size
    val lines = if (moved == 0) emptyList() else listOf(output("${appCount(moved)} moved to ${folderLabel(heirOf(path))}"))
    return Outcome(lines, removeFolder(config, apps, path))
}
