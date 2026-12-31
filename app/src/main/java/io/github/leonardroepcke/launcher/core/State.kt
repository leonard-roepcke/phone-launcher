package io.github.leonardroepcke.launcher.core

enum class LineKind { Prompt, Output, Error }

data class Line(val text: String, val kind: LineKind)

sealed interface Effect {
    data class Launch(val app: App) : Effect
    data class Uninstall(val app: App) : Effect
    data object RequestHome : Effect
    data object OpenNoticeAccess : Effect
    data object LoadContacts : Effect
    data class Control(val action: ControlAction) : Effect
    data class Call(val query: String) : Effect
    data class AskFallow(val line: String) : Effect
    data class OpenLink(val link: QuickLink) : Effect
}

data class State(
    val history: List<Line> = emptyList(),
    val effect: Effect? = null,
    val config: Config = Config(),
    val notices: List<Notice> = emptyList(),
    val noticeAccess: Boolean = false,
    val controls: Controls = Controls(),
    val panelOpen: Boolean = false,
    val menu: Menu = Menu.Closed,
    val undo: List<Layout> = emptyList(),
    val undoOffered: Boolean = false,
)

sealed interface Event {
    data class StepTapped(val step: Step, val apps: List<App>) : Event
    data class LaunchFinished(val app: App, val succeeded: Boolean) : Event
    data class HomeChecked(val isDefault: Boolean) : Event
    data class NoticesChanged(val notices: List<Notice>, val access: Boolean) : Event
    data object BackPressed : Event
    data object HomePressed : Event
    data class ControlsChanged(val controls: Controls) : Event
    data class ControlTapped(val action: ControlAction) : Event
    data class ControlDone(val message: String?) : Event
    data class PanelShown(val open: Boolean) : Event
    data class ContactsLoaded(val names: List<String>) : Event
    data object UndoOfferEnded : Event
    data class CallDone(val line: Line) : Event
    data class LinkFailed(val link: QuickLink) : Event
    data class FallowAnswered(val reply: FallowReply) : Event
}

const val notDefaultMessage = "not the default home app yet, tap more, then home"
const val isDefaultMessage = "term launcher is your home app"
const val maxHistory = 500

fun reduce(state: State, event: Event): State = when (event) {
    is Event.StepTapped -> takeStep(state, event.step, event.apps)
    is Event.LaunchFinished -> finishLaunch(state, event)
    is Event.HomeChecked -> state.withHistory(state.history + homeLine(event.isDefault))
    is Event.NoticesChanged -> state.copy(notices = event.notices, noticeAccess = event.access)
    Event.BackPressed -> goBack(state)
    Event.HomePressed -> state.copy(menu = Menu.Closed, panelOpen = false)
    is Event.ControlsChanged -> state.copy(controls = event.controls)
    is Event.ControlTapped -> state.copy(effect = Effect.Control(event.action))
    is Event.ControlDone -> finishControl(state, event.message)
    is Event.PanelShown -> state.copy(panelOpen = event.open)
    is Event.ContactsLoaded -> showContacts(state, event.names)
    Event.UndoOfferEnded -> state.copy(undoOffered = false)
    is Event.CallDone -> state.copy(effect = null).withHistory(state.history + event.line)
    is Event.LinkFailed -> state.withHistory(state.history + error(quickFailed(event.link)))
    is Event.FallowAnswered -> state.withHistory(state.history + fallowLines(event.reply))
}

private fun takeStep(state: State, step: Step, apps: List<App>): State = when (step) {
    is Step.Go -> state.copy(menu = step.menu, panelOpen = false)
    is Step.Toggle -> state.copy(menu = menuToggled(state.menu, step.menu), panelOpen = false)
    is Step.Launch -> launch(state, step.app)
    is Step.Run -> run(state.copy(menu = step.next), step.command, apps)
}

private fun run(state: State, command: Command, apps: List<App>): State {
    val echoed = state.withHistory(state.history + Line("$prompt ${commandLine(command)}", LineKind.Prompt))
    return when (command) {
        Command.Clear -> state.copy(history = emptyList())
        Command.Home -> echoed.copy(effect = Effect.RequestHome)
        Command.Notifs -> notifs(echoed)
        Command.Ctl -> echoed.copy(panelOpen = !state.panelOpen)
        Command.Undo -> undo(echoed)
        Command.Contacts -> echoed.copy(effect = Effect.LoadContacts)
        is Command.Flip -> echoed.copy(effect = Effect.Control(ControlAction.Flip(command.switch, null)))
        is Command.Uninstall -> echoed.copy(effect = Effect.Uninstall(command.app))
        is Command.Call -> echoed.copy(effect = Effect.Call(command.name))
        is Command.Quick -> echoed.copy(effect = Effect.OpenLink(command.link))
        is Command.Fallow -> echoed.copy(effect = Effect.AskFallow(command.line))
        else -> {
            val outcome = execute(command, apps, state.config)
            if (command is Command.Pin && outcome == Outcome(emptyList(), state.config)) state else applyOutcome(echoed, outcome)
        }
    }
}

private fun applyOutcome(state: State, outcome: Outcome): State =
    remembered(state.undo, state.config, outcome.config).let { undo ->
        state.withHistory(state.history + outcome.lines)
            .copy(config = outcome.config, undo = undo, undoOffered = undo != state.undo)
    }

private fun undo(state: State): State {
    val layout = state.undo.lastOrNull() ?: return state.withHistory(state.history + error("undo: nothing to undo"))
    return state.copy(config = withLayout(state.config, layout), undo = state.undo.dropLast(1), undoOffered = false)
}

private fun goBack(state: State): State =
    if (state.menu == Menu.Closed) state.copy(panelOpen = false) else state.copy(menu = menuBack(state.menu))

private fun finishControl(state: State, message: String?): State {
    val cleared = state.copy(effect = null)
    if (message == null) return cleared
    return cleared.withHistory(state.history + output(message))
}

private fun launch(state: State, app: App): State =
    state.withHistory(state.history + output("starting ${app.name}")).copy(effect = Effect.Launch(app), menu = Menu.Closed)

private fun notifs(state: State): State {
    if (state.noticeAccess) return state.withHistory(state.history + noticeLines(state.notices).map { output(it) })
    return state.withHistory(state.history + output("allow notification access for term launcher"))
        .copy(effect = Effect.OpenNoticeAccess)
}

private fun showContacts(state: State, names: List<String>): State {
    if (names.isEmpty()) return state.withHistory(state.history + error("call: no contacts with a number"))
    return state.copy(menu = Menu.Contacts(names), panelOpen = false)
}

private fun finishLaunch(state: State, event: Event.LaunchFinished): State {
    val cleared = state.copy(effect = null)
    if (event.succeeded) return cleared.copy(config = countLaunch(state.config, event.app))
    return cleared.withHistory(state.history + error("failed to start ${event.app.name}"))
}

private fun homeLine(isDefault: Boolean): Line = if (isDefault) output(isDefaultMessage) else error(notDefaultMessage)

private fun State.withHistory(lines: List<Line>): State = copy(history = lines.takeLast(maxHistory))
