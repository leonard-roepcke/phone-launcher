package io.github.leonardroepcke.launcher.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MenuTest {
    private val everyMenu: List<Menu> =
        Topic.entries.map { Menu.Topics(it) } +
            Goal.entries.map { Menu.Browse(it, "media/music") } +
            listOf(FolderUse.NewIn, FolderUse.Rename, FolderUse.Move, FolderUse.Delete, FolderUse.MoveInto("media"))
                .map { Menu.PickFolder(it) } +
            Menu.PickFolder(FolderUse.AppsInto(Menu.Browse(Goal.Move, "media"))) +
            Menu.ConfirmDelete("media") + Menu.Naming("media") + Menu.Naming("media", "media/music") +
            Menu.PickLimit(Menu.Browse(Goal.Limit), signal) + Menu.PickBlock(Menu.Browse(Goal.Block), signal) +
            Menu.Contacts(listOf("Anna"), "A")

    private fun browse(state: State): Menu.Browse = state.menu as Menu.Browse

    private fun enterFolder(state: State, folder: String): State = tapped(state, Step.Go(enter(browse(state), folder)))

    private fun tapApp(state: State, app: App): State = tapped(state, appStep(browse(state), app, state.config))

    @Test fun threeTapsLaunchAnApp() {
        val state = tapApp(enterFolder(tapBar(State(), "open"), "social"), signal)
        assertEquals(Effect.Launch(signal), state.effect)
        assertEquals(Menu.Closed, state.menu)
        assertEquals("starting signal", state.history.last().text)
    }

    @Test fun barButtonsToggleTheirMenu() {
        val opened = tapBar(State(panelOpen = true), "open")
        assertFalse(opened.panelOpen)
        assertEquals(Menu.Closed, tapBar(enterFolder(opened, "social"), "open").menu)
        assertEquals(actionsMenu, tapBar(opened, "mv").menu)
        assertEquals(Menu.Closed, tapBar(choose(tapBar(opened, "mv"), "new dir"), "mv").menu)
    }

    @Test fun openHidesEmptyFolders() =
        assertEquals(listOf("media", "social", "travel", "main"), listingOf(Menu.Browse(Goal.Open), Config(), testApps).folders)

    @Test fun openShowsTwoRowsThenAll() {
        val games = ('a'..'j').map { App("Game $it", "games.$it", "Main", category = "games") }
        val menu = Menu.Browse(Goal.Open, "games")
        assertEquals(3, listingOf(menu, Config(), games).remaining)
        assertEquals(0, listingOf(menu, Config(), games.take(gridApps)).remaining)
        assertEquals(games, listingOf(menu.copy(expanded = true), Config(), games).apps)
        assertEquals(games, listingOf(menu.copy(goal = Goal.Move), Config(), games).apps)
    }

    @Test fun movesSeveralAppsWithButtonsOnly() {
        val picking = enterFolder(choose(tapBar(State(), "mv"), "move app"), mainFolder)
        assertNull(moveChoice(browse(picking)))
        val selected = tapApp(tapApp(picking, fileApp), filesApp)
        val moved = choose(tapped(selected, moveChoice(browse(selected))!!.step), "tools/")
        assertEquals(listOf("tools", "tools"), listOf(fileApp, filesApp).map { folderOf(moved.config, it) })
        assertEquals("~ $ mv file files tools/", moved.history.last().text)
        assertEquals(Menu.Browse(Goal.Move, mainFolder), moved.menu)
    }

    @Test fun tappingASelectedAppDeselectsIt() {
        val picking = tapped(State(), Step.Go(Menu.Browse(Goal.Move, mainFolder)))
        assertEquals(emptySet<String>(), browse(tapApp(tapApp(picking, fileApp), fileApp)).selected)
    }

    @Test fun createsASubfolderBySpelling() {
        val naming = choose(choose(tapBar(State(), "mv"), "new dir"), "media/")
        val typed = "livex".fold(naming) { state, letter -> tapped(state, letterStep(state.menu as Menu.Naming, letter)) }
        val erased = tapped(typed, eraseStep(typed.menu as Menu.Naming))
        val done = tapped(erased, confirmNameStep(erased.menu as Menu.Naming, erased.config)!!)
        assertTrue("media/live" in done.config.folders)
        assertEquals("~ $ mkdir media/live/", done.history.last().text)
        assertEquals(actionsMenu, done.menu)
    }

    @Test fun takenOrEmptyNamesCannotBeConfirmed() {
        assertNull(confirmNameStep(Menu.Naming(topLevel, text = "media"), Config()))
        assertNull(confirmNameStep(Menu.Naming(topLevel), Config()))
    }

    @Test fun suggestionsAreFreeNames() {
        val labels = nameSuggestions(Menu.Naming(topLevel), Config()).map { it.label }
        assertEquals(maxSuggestions, labels.size)
        assertTrue(labels.none { it in builtInFolders })
    }

    @Test fun renamesAFolder() {
        val naming = choose(choose(tapBar(State(), "mv"), "rename dir"), "media/").menu as Menu.Naming
        assertEquals("media", naming.text)
        val state = tapped(State(), confirmNameStep(naming.copy(text = "sound"), Config())!!)
        assertEquals("sound", folderOf(state.config, spotify))
    }

    @Test fun movesAFolderIntoAnother() {
        val state = choose(choose(choose(tapBar(State(), "mv"), "move dir"), "media/"), "work/")
        assertEquals("work/media", folderOf(state.config, spotify))
    }

    @Test fun folderCannotMoveIntoItselfOrWhereItIs() {
        val config = Config(folders = setOf("a", "a/b", "c", "c/b"))
        fun targets(source: String) =
            pageOf(Menu.PickFolder(FolderUse.MoveInto(source)), config, testApps)!!.choices.map { it.label }
        assertEquals(listOf("c/", "c/b/"), targets("a"))
        assertEquals(listOf("~/"), targets("a/b").filter { it != "c/b/" })
    }

    @Test fun deleteAsksFirst() {
        val asking = choose(choose(tapBar(State(), "mv"), "delete dir"), "media/")
        assertTrue("media" in asking.config.folders)
        val deleted = choose(asking, "delete")
        assertFalse("media" in deleted.config.folders)
        assertEquals("1 app moved to main/", deleted.history.last().text)
    }

    @Test fun pinTogglesAndStaysOpen() {
        val picking = enterFolder(choose(tapBar(State(), "mv"), "dock apps"), "media")
        val pinned = tapApp(picking, spotify)
        assertEquals(listOf(spotify.key), pinned.config.pinned)
        assertEquals(picking.menu, pinned.menu)
        assertEquals(emptyList<String>(), tapApp(pinned, spotify).config.pinned)
    }

    @Test fun pinHasLimit() {
        val many = List(maxPinned) { App("Many $it", "many.$it", "Main") }
        val full = State(config = Config(pinned = many.map { it.key }))
        val state = reduce(full, Event.StepTapped(Step.Run(Command.Pin(signal)), testApps + many))
        assertEquals(full.config.pinned, state.config.pinned)
        assertEquals(LineKind.Error, state.history.last().kind)
    }

    @Test fun everyMenuLeadsBackToTheBar() {
        val roots = setOf(openMenu, actionsMenu, quickMenu, moreMenu)
        everyMenu.forEach { assertTrue("$it", menuRoot(it) in roots) }
    }

    @Test fun backWalksUpTheFolders() {
        val state = State(menu = Menu.Browse(Goal.Open, "media/music", expanded = true))
        assertEquals(Menu.Browse(Goal.Open, "media"), reduce(state, Event.BackPressed).menu)
        assertEquals(Menu.Closed, List(3) { Event.BackPressed }.fold(state, ::reduce).menu)
    }

    @Test fun backAndHomeCloseTheControlPanel() {
        assertFalse(reduce(State(panelOpen = true), Event.BackPressed).panelOpen)
        val home = reduce(State(panelOpen = true, menu = moreMenu), Event.HomePressed)
        assertFalse(home.panelOpen)
        assertEquals(Menu.Closed, home.menu)
    }

    @Test fun launchesAreCountedOnlyOnSuccess() {
        assertEquals(1, launchesOf(reduce(State(), Event.LaunchFinished(signal, succeeded = true)).config, signal))
        assertEquals(0, launchesOf(reduce(State(), Event.LaunchFinished(signal, succeeded = false)).config, signal))
    }
}
