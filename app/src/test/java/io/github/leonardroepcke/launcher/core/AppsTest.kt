package io.github.leonardroepcke.launcher.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

val signal = App("Signal", "org.thoughtcrime.securesms", "Main", category = "social")
val spotify = App("Spotify", "com.spotify.music", "Main", category = "media")
val maps = App("Google Maps", "com.google.maps", "Main", category = "travel")
val fileApp = App("File", "com.files", "Main")
val filesApp = App("Files", "com.files.go", "Main")
val testApps = listOf(spotify, signal, maps, filesApp, fileApp)

fun tapped(state: State, vararg steps: Step): State =
    steps.fold(state) { current, step -> reduce(current, Event.StepTapped(step, testApps)) }

fun ran(command: Command, state: State = State()): State = tapped(state, Step.Run(command))

fun choose(state: State, label: String): State {
    val page = checkNotNull(pageOf(state.menu, state.config, testApps)) { "no page for ${state.menu}" }
    val choice = checkNotNull(page.choices.find { it.label == label }) { "$label not in ${page.choices.map { it.label }}" }
    return tapped(state, choice.step)
}

fun tapBar(state: State, label: String): State =
    tapped(state, barRows.flatten().first { it.label == label }.step)

class AppsTest {
    private val games = ('a'..'g').map { App("Game $it", "games.$it", "Main", category = "games") }

    @Test fun labelBecomesLowercaseDashedName() = assertEquals("google-maps", maps.name)

    @Test fun duplicateLabelsGetNumberedNames() {
        val first = App("Clock", "com.a.clock", "Main")
        val second = App("Clock", "com.b.clock", "Main")
        val names = withUniqueNames(listOf(second, first)).associate { it.packageName to it.name }
        assertEquals(mapOf("com.a.clock" to "clock", "com.b.clock" to "clock-2"), names)
    }

    @Test fun uniqueNamesAvoidRealCollisions() {
        val apps = listOf(App("Clock", "a", "M"), App("Clock", "b", "M"), App("Clock-2", "c", "M"))
        assertEquals(3, withUniqueNames(apps).map { it.name }.toSet().size)
    }

    @Test fun mostLaunchedAppsMakeTheTopFive() {
        assertEquals(games.take(topAppCount), topApps(games, Config()))
        assertTrue(games.last() in topApps(games, Config(launches = mapOf(games.last().key to 2))))
    }

    @Test fun dockFallsBackToMostLaunched() {
        assertEquals(emptyList<App>(), dockApps(Config(), testApps))
        assertEquals(listOf(signal), dockApps(countLaunch(Config(), signal), testApps))
        assertEquals(listOf(maps), dockApps(countLaunch(Config(pinned = listOf(maps.key)), signal), testApps))
    }

    @Test fun pinnedAppsKeepPinOrderAndSkipUninstalled() {
        val config = Config(pinned = listOf(maps.key, "gone/app", spotify.key))
        assertEquals(listOf(maps, spotify), pinnedApps(config, testApps))
    }
}
