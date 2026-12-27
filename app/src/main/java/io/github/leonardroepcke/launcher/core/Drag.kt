package io.github.leonardroepcke.launcher.core

const val dockEnd = Int.MAX_VALUE

sealed interface DragItem {
    data class Apps(val apps: List<App>, val fromDock: Boolean = false) : DragItem
    data class Folder(val path: String) : DragItem
}

sealed interface DropTarget {
    data class Into(val folder: String) : DropTarget
    data class DockSlot(val index: Int) : DropTarget
    data object NewFolder : DropTarget
    data object OffDock : DropTarget
    data object Rename : DropTarget
    data object Delete : DropTarget
}

fun draggedApps(menu: Menu, app: App, apps: List<App>): DragItem.Apps {
    val selected = (menu as? Menu.Browse)?.selected.orEmpty()
    if (app.key !in selected) return DragItem.Apps(listOf(app))
    return DragItem.Apps(sortedByName(apps.filter { it.key in selected }))
}

fun dragLabel(item: DragItem): String = when (item) {
    is DragItem.Apps -> item.apps.singleOrNull()?.name ?: appCount(item.apps.size)
    is DragItem.Folder -> folderLabel(leafOf(item.path))
}

fun dropFolders(item: DragItem, config: Config): List<String> = when (item) {
    is DragItem.Apps -> listOf(mainFolder) + sortedFolders(config)
    is DragItem.Folder -> parentsFor(item.path, config)
}

fun dropStep(item: DragItem, target: DropTarget, menu: Menu, config: Config, apps: List<App>): Step? = when (item) {
    is DragItem.Apps -> dropApps(item, target, menu, config, apps)
    is DragItem.Folder -> dropFolder(item.path, target, menu)
}

private fun dropApps(item: DragItem.Apps, target: DropTarget, menu: Menu, config: Config, apps: List<App>): Step? = when (target) {
    is DropTarget.Into -> fileApps(item.apps, target.folder, menu, config)
    is DropTarget.DockSlot -> item.apps.singleOrNull()?.let { dockStep(it, target.index, menu, dockApps(config, apps)) }
    DropTarget.NewFolder -> Step.Go(Menu.Naming(topLevel, carried = item.apps, origin = menu))
    DropTarget.OffDock -> item.apps.singleOrNull()
        ?.takeIf { item.fromDock && it.key in config.pinned }
        ?.let { Step.Run(Command.Unpin(it), next = menu) }
    DropTarget.Rename, DropTarget.Delete -> null
}

private fun dockStep(app: App, slot: Int, menu: Menu, dock: List<App>): Step? {
    val sorting = menu as? Menu.Sort
    if (app in dock && slot == dockEnd) return sorting?.let { keepStep(it, app) }
    if (app !in dock && dock.size >= maxPinned) return null
    return Step.Run(Command.Pin(app, slot, filed = sorting != null), next = afterFiling(menu))
}

private fun fileApps(apps: List<App>, folder: String, menu: Menu, config: Config): Step? {
    if (menu !is Menu.Sort && apps.all { folderOf(config, it) == folder }) return null
    return Step.Run(Command.MoveApps(apps, folder), next = afterFiling(menu))
}

private fun dropFolder(path: String, target: DropTarget, menu: Menu): Step? = when (target) {
    is DropTarget.Into -> Step.Run(Command.MoveFolder(path, childPath(target.folder, leafOf(path))), next = menu)
    DropTarget.Rename -> Step.Go(Menu.Naming(parentOf(path), path, leafOf(path), origin = menu))
    DropTarget.Delete -> Step.Go(Menu.ConfirmDelete(path, origin = menu))
    is DropTarget.DockSlot, DropTarget.NewFolder, DropTarget.OffDock -> null
}

fun afterFiling(menu: Menu): Menu = when (menu) {
    is Menu.Sort -> menu.copy(done = menu.done + 1)
    is Menu.Browse -> menu.copy(selected = emptySet())
    else -> menu
}

fun dockPreview(dock: List<App>, item: DragItem?, target: DropTarget?): List<App> {
    val app = (item as? DragItem.Apps)?.apps?.singleOrNull() ?: return dock
    if (target !is DropTarget.DockSlot || (app !in dock && dock.size >= maxPinned)) return dock
    return insertedAt(dock, app, target.index)
}

fun <T> insertedAt(items: List<T>, item: T, index: Int): List<T> {
    val others = items - item
    val slot = index.coerceIn(0, others.size)
    return others.take(slot) + item + others.drop(slot)
}

fun dockSlotAt(fraction: Float, dock: List<App>, item: DragItem?): Int {
    val dragged = (item as? DragItem.Apps)?.apps.orEmpty()
    val slots = (dock - dragged.toSet()).size + 1
    return (fraction * slots).toInt().coerceIn(0, slots - 1)
}
