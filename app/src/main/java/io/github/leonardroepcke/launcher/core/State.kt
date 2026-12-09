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
    "ls -a           also hidden apps",
    "ls <dir|pat>    ls games, ls s*, ls *",
    "open <name>     launch (prefix ok)",
    "<name>          same as open <name>",
    "cd <dir>        enter folder, cd ..",
    "mkdir <dir>     create folder",
    "rmdir <dir>     delete folder",
    "mv <app> <dir>  move apps, mv sp* ~",
    "hide <app>      hide from ls",
    "unhide <app>    show again",
    "home            set as home app",
    "clear           clear the screen",
)

const val notDefaultMessage = "not the default home app yet, type home"
const val isDefaultMessage = "term launcher is your home app"
const val maxHistory = 500

fun reduce(state: State, event: Event): State = when (event) {
    is Event.Typed -> state.copy(input = event.text)
    is Event.Pressed -> press(state, event)
    is Event.Completed -> state.copy(input = complete(state.input, event.apps, state.config))
    is Event.Submitted -> submit(state, event.apps)
    is Event.LaunchFinished -> finishLaunch(state, event)
    Event.HomeRequested -> state.copy(effect = null)
    is Event.HomeChecked -> state.withHistory(state.history + homeLine(event.isDefault))
}

private fun press(state: State, event: Event.Pressed): State = when (event.key) {
    Key.Enter -> submit(state, event.apps)
    Key.Tab -> state.copy(input = complete(state.input, event.apps, state.config))
    else -> state.copy(input = applyKey(state.input, event.key))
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
    when (val resolution = resolveApp(query, apps, state.config)) {
        Resolution.NotFound -> state.withHistory(echoed + error("not found: $query"))
        is Resolution.Found -> state.withHistory(echoed + output("starting ${resolution.app.name}"))
            .copy(effect = Effect.Launch(resolution.app))
    }

private fun finishLaunch(state: State, event: Event.LaunchFinished): State {
    val cleared = state.copy(effect = null)
    if (event.succeeded) return cleared
    return cleared.withHistory(state.history + error("failed to start ${event.app.name}"))
}

private fun homeLine(isDefault: Boolean): Line = if (isDefault) output(isDefaultMessage) else error(notDefaultMessage)

private fun State.withHistory(lines: List<Line>): State = copy(history = lines.takeLast(maxHistory))
