package io.github.leonardroepcke.launcher.core

data class App(
    val label: String,
    val packageName: String,
    val activityName: String,
    val name: String = commandName(label),
    val category: String = otherCategory,
) {
    val key: String = "$packageName/$activityName"
}

const val topAppCount = 5

private val whitespace = Regex("\\s+")

fun commandName(label: String): String =
    label.trim().lowercase().replace(whitespace, "-")

fun sortedByName(apps: List<App>): List<App> = apps.sortedWith(compareBy({ it.name }, { it.packageName }))

fun withUniqueNames(apps: List<App>): List<App> {
    val ordered = apps
        .map { commandName(it.label) to it }
        .sortedWith(compareBy({ it.first }, { it.second.packageName }, { it.second.activityName }))
    val taken = HashSet<String>(ordered.size * 2)
    return ordered.map { (base, app) ->
        val name = generateSequence(1) { it + 1 }.map { if (it == 1) base else "$base-$it" }.first { it !in taken }
        taken += name
        app.copy(name = name)
    }
}

fun appCount(count: Int): String = if (count == 1) "1 app" else "$count apps"

fun topApps(apps: List<App>, config: Config, count: Int = topAppCount): List<App> {
    val ranked = apps.sortedWith(compareBy({ -launchesOf(config, it) }, { it.name }))
    return sortedByName(ranked.take(count))
}

fun launchesOf(config: Config, app: App): Int = config.launches[app.key] ?: 0

fun countLaunch(config: Config, app: App): Config =
    config.copy(launches = config.launches + (app.key to launchesOf(config, app) + 1))

fun pinnedApps(config: Config, apps: List<App>): List<App> {
    val byKey = apps.associateBy { it.key }
    return config.pinned.mapNotNull { byKey[it] }
}

fun dockApps(config: Config, apps: List<App>): List<App> =
    pinnedApps(config, apps).ifEmpty { topApps(apps.filter { launchesOf(config, it) > 0 }, config) }
