package io.github.leonardroepcke.launcher.core

private const val family = "io.github.leonardroepcke"

data class QuickLink(val app: String, val action: String) {
    val packageName: String get() = "$family.$app"
    val uri: String get() = "moss://$app/$action"
    val line: String get() = "$app $action"
}

private data class Quick(val label: String, val app: String, val step: (App) -> Step)

private fun link(label: String, app: String, action: String): Quick =
    Quick(label, app) { Step.Run(Command.Quick(QuickLink(app, action))) }

private val quicks: List<Quick> = listOf(
    link("new note", "notes", "new"),
    link("timer", "clock", "timer"),
    link("alarm", "clock", "alarm"),
    Quick("learn", "cards", Step::Launch),
    link("weather", "weather", "show"),
    Quick("focus", "fallow") { Step.Go(Menu.Topics(Topic.Focus)) },
)

fun quickChoices(apps: List<App>): List<Choice> {
    val installed = apps.associateBy { it.packageName }
    return quicks.mapNotNull { quick -> installed["$family.${quick.app}"]?.let { Choice(quick.label, quick.step(it)) } }
}

fun quickFailed(link: QuickLink): String = "${link.app} can't do this yet, update it"
