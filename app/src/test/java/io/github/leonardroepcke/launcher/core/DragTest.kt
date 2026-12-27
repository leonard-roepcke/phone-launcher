package io.github.leonardroepcke.launcher.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class DragTest {
    private val browsing = Menu.Browse(Goal.Open, "social")

    private fun drop(item: DragItem, target: DropTarget, state: State): State =
        tapped(state, checkNotNull(dropStep(item, target, state.menu, state.config)))

    private fun one(app: App, fromDock: Boolean = false) = DragItem.Apps(listOf(app), fromDock)

    @Test fun appDroppedOnAFolderMovesAndTheMenuStays() {
        val state = drop(one(signal), DropTarget.Into("work"), State(menu = browsing))
        assertEquals("work", folderOf(state.config, signal))
        assertEquals(browsing, state.menu)
        assertEquals("~ $ mv signal work/", state.history.last().text)
    }

    @Test fun droppingWhereItAlreadyIsDoesNothing() =
        assertNull(dropStep(one(signal), DropTarget.Into("social"), browsing, Config()))

    @Test fun draggingASelectedAppTakesTheWholeSelection() {
        val picking = Menu.Browse(Goal.Move, mainFolder, selected = setOf(fileApp.key, filesApp.key))
        val item = draggedApps(picking, filesApp, testApps)
        assertEquals("2 apps", dragLabel(item))
        val state = drop(item, DropTarget.Into("tools"), State(menu = picking))
        assertEquals(listOf("tools", "tools"), listOf(fileApp, filesApp).map { folderOf(state.config, it) })
        assertEquals(emptySet<String>(), (state.menu as Menu.Browse).selected)
        assertEquals(one(maps), draggedApps(picking, maps, testApps))
    }

    @Test fun appDroppedOnNewFolderLandsInIt() {
        val naming = drop(one(signal), DropTarget.NewFolder, State(menu = browsing))
        val done = tapped(naming, confirmNameStep((naming.menu as Menu.Naming).copy(text = "chat"), naming.config)!!)
        assertEquals("chat", folderOf(done.config, signal))
        assertEquals("~ $ mkdir chat/ && mv signal chat/", done.history.last().text)
        assertEquals(browsing, done.menu)
        assertEquals(browsing, reduce(naming, Event.BackPressed).menu)
    }

    @Test fun folderDroppedOnAFolderMovesInside() {
        val state = drop(DragItem.Folder("media"), DropTarget.Into("work"), State(menu = openMenu))
        assertEquals("work/media", folderOf(state.config, spotify))
        assertEquals(false, "media" in dropFolders(DragItem.Folder("media"), Config()))
    }

    @Test fun folderCanBeRenamedAndDeletedByDropping() {
        val item = DragItem.Folder("media")
        val deleted = choose(drop(item, DropTarget.Delete, State(menu = openMenu)), "delete")
        assertEquals(mainFolder, folderOf(deleted.config, spotify))
        assertEquals(openMenu, deleted.menu)
        assertEquals("media", (drop(item, DropTarget.Rename, State()).menu as Menu.Naming).text)
    }

    @Test fun dockReordersAndTakesNewApps() {
        val pinned = State(config = Config(pinned = listOf(maps.key, "gone/app", spotify.key)))
        val swapped = drop(one(maps, fromDock = true), DropTarget.DockSlot(1), pinned)
        assertEquals(listOf(spotify, maps), dockApps(swapped.config, testApps))
        val added = drop(one(signal), DropTarget.DockSlot(1), swapped)
        assertEquals(listOf(spotify, signal, maps), dockApps(added.config, testApps))
        assertEquals(true, "gone/app" in added.config.pinned)
    }

    @Test fun pinningIntoTheAutomaticDockKeepsItsApps() {
        val state = State(config = countLaunch(Config(), spotify))
        assertEquals(listOf(signal, spotify), dockApps(drop(one(signal), DropTarget.DockSlot(0), state).config, testApps))
    }

    @Test fun droppingADockAppBackInItsSlotChangesNothing() {
        val automatic = State(config = countLaunch(countLaunch(Config(), maps), spotify))
        assertEquals(automatic, drop(one(maps, true), DropTarget.DockSlot(0), automatic))
        val pinned = State(config = Config(pinned = listOf("gone/app", maps.key)))
        assertEquals(pinned, drop(one(maps, true), DropTarget.DockSlot(0), pinned))
    }

    @Test fun draggingOutOfTheDockUnpins() {
        val config = Config(pinned = listOf(maps.key))
        assertEquals(emptyList<String>(), drop(one(maps, true), DropTarget.OffDock, State(config = config)).config.pinned)
        assertNull(dropStep(one(maps, true), DropTarget.OffDock, Menu.Closed, Config()))
        assertNull(dropStep(one(maps), DropTarget.OffDock, Menu.Closed, config))
    }

    @Test fun dockPreviewShowsTheGap() {
        val dock = listOf(maps, spotify)
        assertEquals(listOf(maps, signal, spotify), dockPreview(dock, one(signal), DropTarget.DockSlot(1)))
        assertEquals(dock, dockPreview(dock, one(signal), DropTarget.Into("work")))
    }

    @Test fun dockSlotsCoverTheWholeWidth() {
        val dock = listOf(maps, spotify)
        assertEquals(listOf(0, 1, 2), listOf(0f, 0.5f, 1f).map { dockSlotAt(it, dock, one(signal)) })
        assertEquals(1, dockSlotAt(1f, dock, one(maps)))
    }
}
