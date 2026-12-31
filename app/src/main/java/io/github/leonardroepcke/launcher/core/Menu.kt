package io.github.leonardroepcke.launcher.core

enum class Goal(val title: String) {
    Open("open"),
    Move("mv"),
    Pin("pin"),
    Usage("usage"),
    Limit("limit"),
    Block("block"),
}

enum class Topic { Actions, Quick, More, Themes, Usage, Limit, Focus }

sealed interface FolderUse {
    data object NewIn : FolderUse
    data object Rename : FolderUse
    data object Move : FolderUse
    data object Delete : FolderUse
    data class MoveInto(val source: String) : FolderUse
    data class AppsInto(val origin: Menu.Browse) : FolderUse
}

sealed interface Menu {
    data object Closed : Menu
    data class Topics(val topic: Topic) : Menu
    data class Browse(
        val goal: Goal,
        val folder: String = topLevel,
        val expanded: Boolean = false,
        val selected: Set<String> = emptySet(),
    ) : Menu
    data class PickFolder(val use: FolderUse) : Menu
    data class ConfirmDelete(val folder: String, val origin: Menu? = null) : Menu
    data class Naming(
        val parent: String,
        val renamed: String? = null,
        val text: String = "",
        val carried: List<App> = emptyList(),
        val origin: Menu? = null,
    ) : Menu
    data class Sort(val done: Int = 0, val removing: Boolean = false) : Menu
    data class PickLimit(val origin: Browse, val app: App) : Menu
    data class PickBlock(val origin: Browse, val app: App) : Menu
    data class Contacts(val names: List<String>, val initial: String? = null) : Menu
}

sealed interface Step {
    data class Go(val menu: Menu) : Step
    data class Toggle(val menu: Menu) : Step
    data class Launch(val app: App) : Step
    data class Run(val command: Command, val next: Menu = Menu.Closed) : Step
}

data class Choice(val label: String, val step: Step, val selected: Boolean = false)

data class Page(val title: String, val choices: List<Choice>, val columns: Int = 3)

val openMenu: Menu = Menu.Browse(Goal.Open)
val actionsMenu: Menu = Menu.Topics(Topic.Actions)
val moreMenu: Menu = Menu.Topics(Topic.More)
val quickMenu: Menu = Menu.Topics(Topic.Quick)

private val rootTopics = setOf(Topic.Actions, Topic.Quick, Topic.More)

fun barRows(apps: List<App>): List<List<Choice>> = listOf(
    listOfNotNull(
        Choice("open", Step.Toggle(openMenu)),
        Choice("do", Step.Toggle(quickMenu)).takeIf { quickChoices(apps).isNotEmpty() },
        Choice("mv", Step.Toggle(actionsMenu)),
        Choice("ctl", Step.Run(Command.Ctl)),
    ),
    listOf(
        Choice("torch", Step.Run(Command.Flip(Switch.Torch))),
        Choice("wifi", Step.Run(Command.Flip(Switch.Wifi))),
        Choice("more", Step.Toggle(moreMenu)),
        Choice("clear", Step.Run(Command.Clear)),
    ),
)

fun menuBack(menu: Menu): Menu = when (menu) {
    Menu.Closed -> Menu.Closed
    is Menu.Topics -> if (menu.topic in rootTopics) Menu.Closed else moreMenu
    is Menu.Browse -> if (menu.folder == topLevel) browseOrigin(menu.goal) else enter(menu, parentOf(menu.folder))
    is Menu.PickFolder -> folderPickOrigin(menu.use)
    is Menu.Sort -> if (menu.removing) menu.copy(removing = false) else Menu.Closed
    is Menu.ConfirmDelete -> menu.origin ?: Menu.PickFolder(FolderUse.Delete)
    is Menu.Naming -> menu.origin ?: Menu.PickFolder(if (menu.renamed == null) FolderUse.NewIn else FolderUse.Rename)
    is Menu.PickLimit -> menu.origin
    is Menu.PickBlock -> menu.origin
    is Menu.Contacts -> if (menu.initial == null) moreMenu else menu.copy(initial = null)
}

private fun browseOrigin(goal: Goal): Menu = when (goal) {
    Goal.Open -> Menu.Closed
    Goal.Move, Goal.Pin -> actionsMenu
    Goal.Usage -> Menu.Topics(Topic.Usage)
    Goal.Limit -> Menu.Topics(Topic.Limit)
    Goal.Block -> moreMenu
}

private fun folderPickOrigin(use: FolderUse): Menu = when (use) {
    is FolderUse.AppsInto -> use.origin
    is FolderUse.MoveInto -> Menu.PickFolder(FolderUse.Move)
    else -> actionsMenu
}

private fun menuPath(menu: Menu): Sequence<Menu> =
    generateSequence(menu) { current -> menuBack(current).takeIf { it != Menu.Closed } }

fun menuRoot(menu: Menu): Menu = menuPath(menu).last()

fun menuDepth(menu: Menu): Int = if (menu == Menu.Closed) 0 else menuPath(menu).count()

fun menuToggled(current: Menu, target: Menu): Menu = if (menuRoot(current) == target) Menu.Closed else target

fun enter(menu: Menu.Browse, folder: String): Menu.Browse = menu.copy(folder = folder, expanded = false)
