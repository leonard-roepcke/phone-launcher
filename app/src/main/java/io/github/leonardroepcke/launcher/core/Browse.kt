package io.github.leonardroepcke.launcher.core

const val gridApps = 8

data class Listing(val folders: List<String>, val apps: List<App>, val remaining: Int)

fun listingOf(menu: Menu.Browse, config: Config, apps: List<App>): Listing {
    val folders = filledSubfolders(config, apps, menu.folder)
    val inside = appsIn(config, apps, menu.folder)
    val everything = menu.expanded || menu.goal != Goal.Open || inside.size <= gridApps
    val shown = if (everything) inside else topApps(inside, config, gridApps - 1)
    return Listing(folders, shown, inside.size - shown.size)
}

fun crumbs(folder: String): List<String> =
    generateSequence(folder) { path -> if (path == topLevel) null else parentOf(path) }.toList().asReversed()

fun appsUnder(config: Config, apps: List<App>, folder: String): List<App> =
    sortedByName(apps.filter { isInside(folderOf(config, it), folder) })

fun appStep(menu: Menu.Browse, app: App, config: Config): Step = when (menu.goal) {
    Goal.Open -> Step.Launch(app)
    Goal.Move -> Step.Go(menu.copy(selected = toggled(menu.selected, app.key)))
    Goal.Pin -> Step.Run(if (app.key in config.pinned) Command.Unpin(app) else Command.Pin(app), next = menu)
    Goal.Usage -> Step.Run(Command.Fallow("usage ${app.name}"))
    Goal.Limit -> Step.Go(Menu.PickLimit(menu, app))
    Goal.Block -> Step.Go(Menu.PickBlock(menu, app))
}

private fun toggled(keys: Set<String>, key: String): Set<String> = if (key in keys) keys - key else keys + key

fun isMarked(menu: Menu.Browse, app: App, config: Config): Boolean? = when (menu.goal) {
    Goal.Move -> app.key in menu.selected
    Goal.Pin -> app.key in config.pinned
    else -> null
}

fun moveChoice(menu: Menu.Browse): Choice? {
    if (menu.goal != Goal.Move || menu.selected.isEmpty()) return null
    return Choice("move ${appCount(menu.selected.size)} to ...", Step.Go(Menu.PickFolder(FolderUse.AppsInto(menu))))
}
