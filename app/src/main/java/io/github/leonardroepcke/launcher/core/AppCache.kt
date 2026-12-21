package io.github.leonardroepcke.launcher.core

private const val separator = "\t"
private val unsafe = Regex("[\\t\\r\\n]")

fun encodeApps(apps: List<App>): String =
    apps.joinToString("\n") { app ->
        listOf(app.label, app.packageName, app.activityName, app.category).joinToString(separator) { it.replace(unsafe, " ") }
    }

fun decodeApps(text: String): List<App> =
    text.lines()
        .map { it.split(separator) }
        .filter { it.size in 3..4 && it[1].isNotEmpty() && it[2].isNotEmpty() }
        .map { App(label = it[0], packageName = it[1], activityName = it[2], category = it.getOrElse(3) { otherCategory }) }
        .let(::withUniqueNames)
