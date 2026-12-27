package io.github.leonardroepcke.launcher.core

fun unsortedApps(config: Config, apps: List<App>): List<App> =
    apps.filter { it.key !in config.sorted }
        .sortedWith(compareBy({ folderOf(config, it) != mainFolder }, { it.name }, { it.packageName }))

fun markSorted(config: Config, apps: List<App>): Config = config.copy(sorted = config.sorted + apps.map { it.key })

fun keepStep(menu: Menu.Sort, app: App): Step = Step.Run(Command.Keep(app), next = afterFiling(menu))

fun undoStep(menu: Menu.Sort): Step? =
    if (menu.done == 0) null else Step.Run(Command.Undo, next = menu.copy(done = menu.done - 1))

fun removingStep(menu: Menu.Sort): Step = Step.Go(menu.copy(removing = !menu.removing))

fun removeFolderStep(menu: Menu.Sort, folder: String): Step = Step.Go(Menu.ConfirmDelete(folder, origin = menu))
