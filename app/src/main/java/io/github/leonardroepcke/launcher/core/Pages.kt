package io.github.leonardroepcke.launcher.core

private val focusLengths = listOf("25m", "50m", "90m")
private val limitMinutes = listOf("15", "30", "45", "60", "90", "120", "off")
private val blockLengths = listOf("30m", "1h", "2h", "4h", "8h")
private const val initialColumns = 6

fun pageOf(menu: Menu, config: Config, apps: List<App>): Page? = when (menu) {
    Menu.Closed, is Menu.Browse, is Menu.Naming, is Menu.Sort -> null
    is Menu.Topics -> topicPage(menu.topic, config, apps)
    is Menu.PickFolder -> folderPage(menu.use, config, apps)
    is Menu.ConfirmDelete -> confirmPage(menu)
    is Menu.PickLimit -> fallowPage("limit ${menu.app.name}", limitMinutes)
    is Menu.PickBlock -> fallowPage("block ${menu.app.name}", blockLengths)
    is Menu.Contacts -> contactsPage(menu)
}

private fun fallow(label: String, line: String): Choice = Choice(label, Step.Run(Command.Fallow(line)))

private fun fallowPage(line: String, values: List<String>): Page = Page(line, values.map { fallow(it, "$line $it") })

private fun topicPage(topic: Topic, config: Config, apps: List<App>): Page = when (topic) {
    Topic.Actions -> Page("mv", actionChoices, columns = 2)
    Topic.Quick -> Page("do", quickChoices(apps))
    Topic.More -> Page("more", moreChoices)
    Topic.Themes -> themesPage(config)
    Topic.Usage -> Page(
        "usage",
        listOf(fallow("today", "usage"), fallow("week", "usage week"), Choice("app", Step.Go(Menu.Browse(Goal.Usage)))),
    )
    Topic.Limit -> Page("limit", listOf(fallow("list", "limit"), Choice("set", Step.Go(Menu.Browse(Goal.Limit)))))
    Topic.Focus -> fallowPage("focus", focusLengths + listOf("status", "stop"))
}

private val actionChoices: List<Choice> = listOf(
    Choice("sort apps", Step.Go(Menu.Sort())),
    Choice("undo", Step.Run(Command.Undo, next = actionsMenu)),
    Choice("move app", Step.Go(Menu.Browse(Goal.Move))),
    Choice("dock apps", Step.Go(Menu.Browse(Goal.Pin))),
    Choice("new dir", Step.Go(Menu.PickFolder(FolderUse.NewIn))),
    Choice("move dir", Step.Go(Menu.PickFolder(FolderUse.Move))),
    Choice("rename dir", Step.Go(Menu.PickFolder(FolderUse.Rename))),
    Choice("delete dir", Step.Go(Menu.PickFolder(FolderUse.Delete))),
)

private val moreChoices: List<Choice> = listOf(
    Choice("notifs", Step.Run(Command.Notifs)),
    Choice("call", Step.Run(Command.Contacts)),
    Choice("theme", Step.Go(Menu.Topics(Topic.Themes))),
    Choice("usage", Step.Go(Menu.Topics(Topic.Usage))),
    Choice("limit", Step.Go(Menu.Topics(Topic.Limit))),
    Choice("block", Step.Go(Menu.Browse(Goal.Block))),
    Choice("focus", Step.Go(Menu.Topics(Topic.Focus))),
    fallow("streak", "streak"),
    Choice("home", Step.Run(Command.Home)),
)

private fun themesPage(config: Config): Page {
    val current = themeOf(config).name
    val choices = themeNames.map { name ->
        Choice(name, Step.Run(Command.Theme(name), next = Menu.Topics(Topic.Themes)), selected = name == current)
    }
    return Page("theme", choices, columns = 1)
}

private fun folderPage(use: FolderUse, config: Config, apps: List<App>): Page {
    val folders = sortedFolders(config)
    return when (use) {
        FolderUse.NewIn -> folderRows("new dir in", listOf(topLevel) + folders) { Step.Go(Menu.Naming(parent = it)) }
        FolderUse.Rename -> folderRows("rename dir", folders) { Step.Go(Menu.Naming(parentOf(it), it, leafOf(it))) }
        FolderUse.Delete -> folderRows("delete dir", folders) { Step.Go(Menu.ConfirmDelete(it)) }
        FolderUse.Move -> folderRows("move dir", folders) { Step.Go(Menu.PickFolder(FolderUse.MoveInto(it))) }
        is FolderUse.MoveInto -> folderRows("move ${folderLabel(use.source)} into", parentsFor(use.source, config)) {
            Step.Run(Command.MoveFolder(use.source, childPath(it, leafOf(use.source))), next = actionsMenu)
        }
        is FolderUse.AppsInto -> appTargetPage(use.origin, config, apps)
    }
}

private fun folderRows(title: String, folders: List<String>, step: (String) -> Step): Page =
    Page(title, folders.map { Choice(folderLabel(it), step(it)) }, columns = 2)

fun parentsFor(source: String, config: Config): List<String> =
    (listOf(topLevel) + sortedFolders(config))
        .filterNot { it != topLevel && isInside(it, source) }
        .filterNot { childPath(it, leafOf(source)) in config.folders }

private fun appTargetPage(origin: Menu.Browse, config: Config, apps: List<App>): Page {
    val chosen = sortedByName(apps.filter { it.key in origin.selected })
    val targets = (listOf(mainFolder) + sortedFolders(config)).filterNot { target -> chosen.all { folderOf(config, it) == target } }
    return folderRows("move ${appCount(chosen.size)} to", targets) {
        Step.Run(Command.MoveApps(chosen, it), next = origin.copy(selected = emptySet()))
    }
}

private fun confirmPage(menu: Menu.ConfirmDelete): Page = Page(
    "delete ${folderLabel(menu.folder)} (apps go to ${folderLabel(heirOf(menu.folder))})",
    listOf(
        Choice("delete", Step.Run(Command.RemoveFolder(menu.folder), next = menu.origin?.let(::afterFiling) ?: actionsMenu)),
        Choice("cancel", Step.Go(menuBack(menu))),
    ),
    columns = 2,
)

private fun initialOf(name: String): String = name.trim().take(1).uppercase()

private fun contactsPage(menu: Menu.Contacts): Page {
    val initial = menu.initial
    if (initial == null) {
        val initials = menu.names.map(::initialOf).distinct().sorted()
        return Page("call", initials.map { Choice(it, Step.Go(menu.copy(initial = it))) }, initialColumns)
    }
    val names = menu.names.filter { initialOf(it) == initial }
    return Page("call $initial", names.map { Choice(it, Step.Run(Command.Call(it))) }, columns = 1)
}
