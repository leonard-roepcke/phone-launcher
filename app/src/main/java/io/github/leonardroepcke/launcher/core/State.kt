package io.github.leonardroepcke.launcher.core

enum class LineKind { Prompt, Output, Error }

data class Line(val text: String, val kind: LineKind)

sealed interface Effect {
    data class Launch(val app: App) : Effect
    data object RequestHome : Effect
    data object OpenNoticeAccess : Effect
    data class Control(val action: ControlAction) : Effect
    data class Call(val query: String) : Effect
    data class AskFallow(val line: String, val filters: List<Filter> = emptyList()) : Effect
}

data class State(
    val history: List<Line> = emptyList(),
    val input: String = "",
    val effect: Effect? = null,
    val config: Config = Config(),
    val cwd: String? = null,
    val notices: List<Notice> = emptyList(),
    val noticeAccess: Boolean = false,
    val controls: Controls = Controls(),
    val panelOpen: Boolean = false,
    val recall: Recall = Recall(),
    val menu: Menu = Menu.Closed,
)

sealed interface Event {
    data class Typed(val text: String) : Event
    data class Pressed(val key: Key, val apps: List<App>) : Event
    data class Submitted(val apps: List<App>) : Event
    data class Completed(val apps: List<App>) : Event
    data class LaunchFinished(val app: App, val succeeded: Boolean) : Event
    data class HomeChecked(val isDefault: Boolean) : Event
    data class NoticesChanged(val notices: List<Notice>, val access: Boolean) : Event
    data class AppTapped(val app: App) : Event
    data class CommandTapped(val command: String, val apps: List<App>) : Event
    data class CategoryTapped(val name: String) : Event
    data object MoreTapped : Event
    data object BackPressed : Event
    data object HomePressed : Event
    data class ControlsChanged(val controls: Controls) : Event
    data class ControlTapped(val action: ControlAction) : Event
    data class ControlDone(val message: String?) : Event
    data class PanelShown(val open: Boolean) : Event
    data class CallDone(val line: Line) : Event
    data class FallowAnswered(val reply: FallowReply, val filters: List<Filter>) : Event
}

val helpLines: List<String> = listOf(
    "ls              list apps and folders",
    "ls -a           also hidden (.name)",
    "ls -l           show package names",
    "ls <dir|pat>    ls games, ls s*, ls *",
    "open <name>     launch (prefix ok)",
    "o <name>        same as open <name>",
    "open .<name>    launch a hidden app",
    "<name>          same as open <name>",
    "cd <dir>        enter folder, cd ..",
    "mkdir <dir>     create folder",
    "rmdir <dir>     delete folder",
    "mv <app> <dir>  move apps, mv sp* ~",
    "hide <app>      hide from ls",
    "unhide <app>    show it (unhide *)",
    "pin <app>       add icon to the dock",
    "unpin <app>     remove dock icon",
    "call <name>     call a contact or number",
    "notifs          list notifications",
    "ctl             control center",
    "theme [name]    list or switch colors",
    "bt|torch|dnd    toggle, or bt on / off",
    "wifi            open the wifi panel",
    "hotspot         open hotspot settings",
    "bright|vol <n>  0-100, + or -",
    "usage [app]     screen time, usage week",
    "limit [app] [n] daily minutes, or off",
    "block <app> <t> block now, 30m or 2h",
    "focus [25m]     focus, stop, status",
    "streak          your fallow streak",
    "alias n=cmd     define, alias lists",
    "unalias <n>     remove an alias",
    "cmd | grep <p>  filter lines, -v drops",
    "tab             complete (hardware keyboard)",
    "↑ ↓             recall (hardware keyboard)",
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
    is Event.HomeChecked -> state.withHistory(state.history + homeLine(event.isDefault))
    is Event.NoticesChanged -> state.copy(notices = event.notices, noticeAccess = event.access)
    is Event.AppTapped -> launch(state, state.history, event.app)
    is Event.CommandTapped -> tapCommand(state, event)
    is Event.CategoryTapped -> state.copy(menu = Menu.Apps(event.name))
    Event.MoreTapped -> state.copy(menu = menuExpanded(state.menu))
    Event.BackPressed -> goBack(state)
    Event.HomePressed -> state.copy(menu = Menu.Closed, panelOpen = false)
    is Event.ControlsChanged -> state.copy(controls = event.controls)
    is Event.ControlTapped -> state.copy(effect = Effect.Control(event.action))
    is Event.ControlDone -> finishControl(state, event.message)
    is Event.PanelShown -> state.copy(panelOpen = event.open)
    is Event.CallDone -> state.copy(effect = null).withHistory(state.history + event.line)
    is Event.FallowAnswered -> state.withHistory(state.history + event.filters.fold(fallowLines(event.reply), ::applyFilter))
}

private fun tapCommand(state: State, event: Event.CommandTapped): State {
    if (event.command == openCommand) return state.copy(menu = menuToggled(state.menu), panelOpen = false)
    val submitted = submit(state.copy(input = event.command, menu = Menu.Closed), event.apps)
    return submitted.copy(input = state.input, recall = state.recall)
}

private fun goBack(state: State): State =
    if (state.menu == Menu.Closed) state.copy(panelOpen = false) else state.copy(menu = menuBack(state.menu))

private fun finishControl(state: State, message: String?): State {
    val cleared = state.copy(effect = null)
    if (message == null) return cleared
    return cleared.withHistory(state.history + output(message))
}

private fun press(state: State, event: Event.Pressed): State = when (event.key) {
    Key.Enter -> submit(state, event.apps)
    Key.Tab -> completeInput(state, event.apps)
    Key.Up -> recalled(state, recallUp(state.recall, state.input))
    Key.Down -> recalled(state, recallDown(state.recall, state.input))
    else -> state.copy(input = applyKey(state.input, event.key))
}

private fun recalled(state: State, result: Recalled): State = state.copy(recall = result.recall, input = result.input)

private fun completeInput(state: State, apps: List<App>): State {
    val completion = complete(state.input, apps, state.config, state.cwd)
    val completed = state.copy(input = completion.input)
    if (completion.options.isEmpty()) return completed
    return completed.withHistory(state.history + output(completion.options.joinToString("  ")))
}

private fun submit(state: State, apps: List<App>): State {
    val command = parse(expandAlias(state.input, state.config.aliases))
    val echoed = state.history + Line("${prompt(state.cwd)} ${state.input.trim()}".trimEnd(), LineKind.Prompt)
    val cleared = state.copy(input = "", recall = remember(state.recall, state.input))
    return when (command) {
        Command.Empty -> cleared.withHistory(echoed)
        Command.Clear -> cleared.copy(history = emptyList())
        Command.Help -> cleared.withHistory(echoed + helpLines.map { output(it) })
        Command.Home -> cleared.withHistory(echoed).copy(effect = Effect.RequestHome)
        Command.Notifs -> notifs(cleared, echoed)
        Command.Ctl -> cleared.withHistory(echoed).copy(panelOpen = !state.panelOpen)
        is Command.Control -> cleared.withHistory(echoed).copy(effect = Effect.Control(command.action))
        is Command.Call -> cleared.withHistory(echoed).copy(effect = Effect.Call(command.query))
        is Command.Open -> open(cleared, echoed, command.query, apps)
        is Command.Fallow -> cleared.withHistory(echoed).copy(effect = Effect.AskFallow(command.line))
        is Command.Pipe -> pipe(cleared, echoed, command, apps)
        else -> applyOutcome(cleared, echoed, execute(command, apps, state.config, state.cwd))
    }
}

private fun pipe(state: State, echoed: List<Line>, command: Command.Pipe, apps: List<App>): State {
    val source = command.source
    if (source !is Command.Fallow) return state.withHistory(echoed + pipeLines(command, apps, state))
    return state.withHistory(echoed).copy(effect = Effect.AskFallow(source.line, command.filters))
}

private fun applyOutcome(state: State, echoed: List<Line>, outcome: Outcome): State =
    state.withHistory(echoed + outcome.lines).copy(config = outcome.config, cwd = outcome.cwd)

private fun open(state: State, echoed: List<Line>, query: String, apps: List<App>): State =
    when (val resolution = resolveApp(query, apps, state.config, state.cwd, onlyHere = true)) {
        Resolution.NotFound -> state.withHistory(echoed + error(notFoundMessage(query, apps, state)))
        is Resolution.Found -> launch(state, echoed, resolution.app)
    }

private fun launch(state: State, history: List<Line>, app: App): State =
    state.withHistory(history + output("starting ${app.name}")).copy(effect = Effect.Launch(app), menu = Menu.Closed)

private fun notifs(state: State, echoed: List<Line>): State {
    if (!state.noticeAccess) {
        return state.withHistory(echoed + output("allow notification access for term launcher"))
            .copy(effect = Effect.OpenNoticeAccess)
    }
    return state.withHistory(echoed + noticeLines(state.notices).map { output(it) })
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
    if (event.succeeded) return cleared.copy(config = countLaunch(state.config, event.app))
    return cleared.withHistory(state.history + error("failed to start ${event.app.name}"))
}

private fun homeLine(isDefault: Boolean): Line = if (isDefault) output(isDefaultMessage) else error(notDefaultMessage)

private fun State.withHistory(lines: List<Line>): State = copy(history = lines.takeLast(maxHistory))
