package io.github.leonardroepcke.launcher.core

enum class LineKind { Prompt, Output, Error }

data class Line(val text: String, val kind: LineKind)

data class State(
    val history: List<Line> = emptyList(),
    val input: String = "",
    val pendingLaunch: App? = null,
)

sealed interface Event {
    data class Typed(val text: String) : Event
    data class Submitted(val apps: List<App>) : Event
    data class Completed(val apps: List<App>) : Event
    data class LaunchFinished(val app: App, val succeeded: Boolean) : Event
}

val helpLines: List<String> = listOf(
    "ls           list apps",
    "open <name>  launch app (prefix ok)",
    "<name>       same as open <name>",
    "help         show this help",
    "clear        clear the screen",
)

const val maxHistory = 500

fun reduce(state: State, event: Event): State = when (event) {
    is Event.Typed -> state.copy(input = event.text)
    is Event.Completed -> state.copy(input = complete(state.input, event.apps))
    is Event.Submitted -> submit(state, event.apps)
    is Event.LaunchFinished -> finishLaunch(state, event)
}

private fun submit(state: State, apps: List<App>): State {
    val command = parse(state.input)
    val echoed = state.history + Line("$ ${state.input.trim()}", LineKind.Prompt)
    val cleared = state.copy(input = "")
    return when (command) {
        Command.Empty -> cleared.withHistory(echoed)
        Command.Clear -> cleared.copy(history = emptyList())
        Command.Help -> cleared.withHistory(echoed + helpLines.map { Line(it, LineKind.Output) })
        Command.Ls -> cleared.withHistory(echoed + Line(listing(apps), LineKind.Output))
        is Command.Unknown -> cleared.withHistory(echoed + Line("usage: open <name>  (try help)", LineKind.Error))
        is Command.Open -> open(cleared, echoed, command.query, apps)
    }
}

private fun open(state: State, echoed: List<Line>, query: String, apps: List<App>): State =
    when (val resolution = resolveApp(query, apps)) {
        Resolution.NotFound -> state.withHistory(echoed + Line("not found: $query", LineKind.Error))
        is Resolution.Found -> state.copy(
            history = (echoed + Line("starting ${resolution.app.name}", LineKind.Output)).takeLast(maxHistory),
            pendingLaunch = resolution.app,
        )
    }

private fun finishLaunch(state: State, event: Event.LaunchFinished): State {
    val cleared = state.copy(pendingLaunch = null)
    if (event.succeeded) return cleared
    return cleared.withHistory(state.history + Line("failed to start ${event.app.name}", LineKind.Error))
}

private fun listing(apps: List<App>): String =
    if (apps.isEmpty()) "(no apps)" else sortedByName(apps).joinToString("  ") { it.name }

private fun State.withHistory(lines: List<Line>): State = copy(history = lines.takeLast(maxHistory))
