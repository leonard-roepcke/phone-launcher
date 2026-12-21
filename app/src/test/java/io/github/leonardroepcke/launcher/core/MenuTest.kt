package io.github.leonardroepcke.launcher.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MenuTest {
    private val games = ('a'..'g').map { App("Game $it", "games.$it", "Main", category = "games") }

    private fun after(vararg events: Event, state: State = visibleState): State = events.fold(state, ::reduce)

    private val openTapped = Event.CommandTapped("open", testApps)

    @Test fun threeTapsLaunchAnApp() {
        val state = after(openTapped, Event.CategoryTapped("social"), Event.AppTapped(signal))
        assertEquals(Effect.Launch(signal), state.effect)
        assertEquals(Menu.Closed, state.menu)
    }

    @Test fun openTogglesTheMenu() {
        assertEquals(Menu.Categories, after(openTapped).menu)
        assertEquals(Menu.Closed, after(openTapped, openTapped).menu)
    }

    @Test fun openClosesTheControlPanel() = assertFalse(after(Event.PanelShown(true), openTapped).panelOpen)

    @Test fun backWalksUpOneLevel() {
        val inCategory = after(openTapped, Event.CategoryTapped("games"))
        assertEquals(Menu.Categories, reduce(inCategory, Event.BackPressed).menu)
        assertEquals(Menu.Closed, after(Event.BackPressed, Event.BackPressed, state = inCategory).menu)
    }

    @Test fun backClosesTheControlPanel() = assertFalse(after(Event.PanelShown(true), Event.BackPressed).panelOpen)

    @Test fun homeClosesEverything() {
        val state = after(Event.PanelShown(true), Event.HomePressed)
        assertFalse(state.panelOpen)
        assertEquals(Menu.Closed, after(openTapped, Event.HomePressed).menu)
    }

    @Test fun moreExpandsTheCategory() =
        assertEquals(Menu.Apps("games", expanded = true), after(Event.CategoryTapped("games"), Event.MoreTapped).menu)

    @Test fun barCommandRunsAndKeepsTheDraft() {
        val state = after(Event.Typed("mkdir ga"), Event.CommandTapped("ctl", testApps))
        assertTrue(state.panelOpen)
        assertEquals("mkdir ga", state.input)
        assertEquals(visibleState.recall, state.recall)
    }

    @Test fun everyBarCommandIsKnown() = assertTrue(commandNames.containsAll(barCommands))

    @Test fun categoryShowsFiveAppsAndKeepsAll() {
        val category = categoriesOf(games, Config()).single()
        assertEquals(games.take(topAppCount), category.top)
        assertEquals(games, category.all)
    }

    @Test fun mostLaunchedAppsMakeTheTopFive() {
        val config = Config(launches = mapOf(games.last().key to 2))
        assertTrue(games.last() in topApps(games, config))
    }

    @Test fun visibleAppsBeatHiddenOnes() =
        assertTrue(games.last() in topApps(games, Config(shown = setOf(games.last().key))))

    @Test fun ownFolderReplacesTheGuessedCategory() {
        val config = Config(folders = setOf("uni"), placement = mapOf(games.first().key to "uni"))
        assertEquals(listOf("uni", "games"), categoriesOf(games, config).map { it.name })
    }

    @Test fun launchesAreCountedOnlyOnSuccess() {
        val launched = after(Event.LaunchFinished(signal, succeeded = true))
        assertEquals(1, launchesOf(launched.config, signal))
        assertEquals(0, launchesOf(after(Event.LaunchFinished(signal, succeeded = false)).config, signal))
    }

    @Test fun dockFallsBackToMostLaunched() {
        assertEquals(emptyList<App>(), dockApps(Config(), testApps))
        assertEquals(listOf(signal), dockApps(countLaunch(Config(), signal), testApps))
        assertEquals(listOf(maps), dockApps(countLaunch(Config(pinned = listOf(maps.key)), signal), testApps))
    }

    @Test fun systemCategoryWinsOverTheGuess() {
        assertEquals("games", guessCategory("games", "com.example.mail"))
        assertEquals("social", guessCategory(null, "org.thoughtcrime.securesms"))
        assertEquals(otherCategory, guessCategory(null, "x.y"))
    }

    @Test fun openTapHasNoEffect() = assertNull(after(openTapped).effect)
}
