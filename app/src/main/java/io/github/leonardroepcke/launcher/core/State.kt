package io.github.leonardroepcke.launcher.core

enum class LineKind { Prompt, Output, Error }

data class Line(val text: String, val kind: LineKind)

sealed interface Effect {
    data class Launch(val app: App) : Effect
    data object RequestHome : Effect
}

data class State(
    val history: List<Line> = emptyList(),
    val input: String = "",
    val effect: Effect? = null,
    val config: Config = Config(),
    val cwd: String? = null,
)

sealed interface Event {
    data class Typed(val text: String) : Event
    data class Pressed(val key: Key, val apps: List<App>) : Event
    data class Submitted(val apps: List<App>) : Event
    data class Completed(val apps: List<App>) : Event
    data class LaunchFinished(val app: App, val succeeded: Boolean) : Event
    data object HomeRequested : Event
    data class HomeChecked(val isDefault: Boolean) : Event
}

val helpLines: List<String> = listOf(
    "ls              list apps and folders",
    "ls -a           also hidden (.name)",
    "ls -l           show package names",
    "ls <dir|pat>    ls games, ls s*, ls *",
    "open <name>     launch (prefix ok)",
    "open .<name>    launch a hidden app",
    "<name>          same as open <name>",
    "cd <dir>        enter folder, cd ..",
    "mkdir <dir>     create folder",
    "rmdir <dir>     delete folder",
    "mv <app> <dir>  move apps, mv sp* ~",
    "hide <app>      hide from ls",
    "unhide <app>    show it (unhide *)",
    "tab             complete, list options",
    "home            set as home app",
    "clear           clear the screen",
)

const val notDefaultMessage = "not the default home app yet, type home"
const val isDefaultMessage = "term launcher is your home app"
const val maxHistory = 500

fun reduce(state: State, event: Event): State = when (event) {
    is Event.Typed -> state.copy(input = event.text)
    is Event.Pressed -> press(state, event)
    is Event.Completed -> completeInput(state, event.apps)
    is Event.Submitted -> submit(state, event.apps)
    is Event.LaunchFinished -> finishLaunch(state, event)
    Event.HomeRequested -> state.copy(effect = null)
    is Event.HomeChecked -> state.withHistory(state.history + homeLine(event.isDefault))
}

private fun press(state: State, event: Event.Pressed): State = when (event.key) {
    Key.Enter -> submit(state, event.apps)
    Key.Tab -> completeInput(state, event.apps)
    else -> state.copy(input = applyKey(state.input, event.key))
}

private fun completeInput(state: State, apps: List<App>): State {
    val completion = complete(state.input, apps, state.config, state.cwd)
    val completed = state.copy(input = completion.input)
    if (completion.options.isEmpty()) return completed
    return completed.withHistory(state.history + output(completion.options.joinToString("  ")))
}

private fun submit(state: State, apps: List<App>): State {
    val command = parse(state.input)
    val echoed = state.history + Line("${prompt(state.cwd)} ${state.input.trim()}".trimEnd(), LineKind.Prompt)
    val cleared = state.copy(input = "")
    return when (command) {
        Command.Empty -> cleared.withHistory(echoed)
        Command.Clear -> cleared.copy(history = emptyList())
        Command.Help -> cleared.withHistory(echoed + helpLines.map { output(it) })
        Command.Home -> cleared.withHistory(echoed).copy(effect = Effect.RequestHome)
        is Command.Open -> open(cleared, echoed, command.query, apps)
        else -> applyOutcome(cleared, echoed, execute(command, apps, state.config, state.cwd))
    }
}

private fun applyOutcome(state: State, echoed: List<Line>, outcome: Outcome): State =
    state.withHistory(echoed + outcome.lines).copy(config = outcome.config, cwd = outcome.cwd)

private fun open(state: State, echoed: List<Line>, query: String, apps: List<App>): State =
    when (val resolution = resolveApp(query, apps, state.config, state.cwd, onlyHere = true)) {
        Resolution.NotFound -> state.withHistory(echoed + error(notFoundMessage(query, apps, state)))
        is Resolution.Found -> state.withHistory(echoed + output("starting ${resolution.app.name}"))
            .copy(effect = Effect.Launch(resolution.app))
    }

private fun notFoundMessage(query: String, apps: List<App>, state: State): String {
    val dotted = query.trim().startsWith(".")
    val hiddenHere = foundApp(resolveApp(query, apps, state.config, state.cwd, Visibility.Hidden, onlyHere = true))
    if (hiddenHere != null && !dotted) return "${hiddenHere.name} is hidden: open .${hiddenHere.name} or unhide ${hiddenHere.name}"
    val elsewhere = foundApp(resolveApp(query, apps, state.config, state.cwd))
        ?: foundApp(resolveApp(query, apps, state.config, state.cwd, Visibility.Hidden))
        ?: return "not found: $query"
    val folder = folderOf(state.config, elsewhere)
    val location = if (folder == null) "~" else "$folder/"
    val path = (folder ?: "~") + "/" + displayName(elsewhere, state.config)
    return "${elsewhere.name} is in $location: open $path"
}

private fun finishLaunch(state: State, event: Event.LaunchFinished): State {
    val cleared = state.copy(effect = null)
    if (event.succeeded) return cleared
    return cleared.withHistory(state.history + error("failed to start ${event.app.name}"))
}

private fun homeLine(isDefault: Boolean): Line = if (isDefault) output(isDefaultMessage) else error(notDefaultMessage)

private fun State.withHistory(lines: List<Line>): State = copy(history = lines.takeLast(maxHistory))
