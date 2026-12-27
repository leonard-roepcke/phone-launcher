package io.github.leonardroepcke.launcher.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SortingTest {
    private fun current(state: State): App = unsortedApps(state.config, testApps).first()

    private fun file(state: State, folder: String): State =
        tapped(state, dropStep(DragItem.Apps(listOf(current(state))), DropTarget.Into(folder), state.menu, state.config)!!)

    private val sorting = choose(tapBar(State(), "mv"), "sort apps")

    @Test fun appsWithoutAFolderComeFirst() =
        assertEquals(listOf(fileApp, filesApp, maps, signal, spotify), unsortedApps(Config(), testApps))

    @Test fun everyAppIsShownOnce() {
        val done = List(testApps.size) { "work" }.fold(sorting, ::file)
        assertEquals(emptyList<App>(), unsortedApps(done.config, testApps))
        assertTrue(testApps.all { folderOf(done.config, it) == "work" })
        assertEquals(Menu.Sort(testApps.size), done.menu)
    }

    @Test fun filingIntoTheCurrentFolderAlsoAdvances() =
        assertEquals(filesApp, current(file(sorting, mainFolder)))

    @Test fun keepLeavesTheAppWhereItIs() {
        val kept = tapped(sorting, keepStep(Menu.Sort(), fileApp))
        assertEquals(mainFolder, folderOf(kept.config, fileApp))
        assertEquals(filesApp, current(kept))
    }

    @Test fun undoBringsTheAppBack() {
        val filed = file(file(sorting, "work"), "tools")
        val undone = tapped(filed, undoStep(filed.menu as Menu.Sort)!!)
        assertEquals(filesApp, current(undone))
        assertEquals(Menu.Sort(1), undone.menu)
        assertNull(undoStep(Menu.Sort()))
    }

    @Test fun newlyInstalledAppsShowUpAgain() {
        val done = List(testApps.size) { "work" }.fold(sorting, ::file)
        val fresh = App("Fresh", "x.fresh", "Main")
        assertEquals(listOf(fresh), unsortedApps(done.config, testApps + fresh))
    }

    @Test fun newFolderWhileSortingContinuesWithTheNextApp() {
        val naming = tapped(sorting, dropStep(DragItem.Apps(listOf(fileApp)), DropTarget.NewFolder, sorting.menu, sorting.config)!!)
        val done = tapped(naming, confirmNameStep((naming.menu as Menu.Naming).copy(text = "docs"), naming.config)!!)
        assertEquals("docs", folderOf(done.config, fileApp))
        assertEquals(Menu.Sort(1), done.menu)
        val undone = tapped(done, undoStep(Menu.Sort(1))!!)
        assertEquals(sorting.config, undone.config)
    }

    @Test fun undoKeepsLaunchesAndTheme() {
        val moved = ran(Command.MoveApps(listOf(signal), "work"))
        assertTrue(moved.undoOffered)
        val used = moved.copy(config = countLaunch(moved.config, signal).copy(theme = "nord"))
        val undone = ran(Command.Undo, used)
        assertEquals("social", folderOf(undone.config, signal))
        assertEquals("nord", undone.config.theme)
        assertEquals(1, launchesOf(undone.config, signal))
        assertEquals(LineKind.Error, ran(Command.Undo, undone).history.last().kind)
    }
}
