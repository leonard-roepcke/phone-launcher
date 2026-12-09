package io.github.leonardroepcke.launcher.core

import org.junit.Assert.assertEquals
import org.junit.Test

val signal = App("Signal", "org.thoughtcrime.securesms", "Main")
val spotify = App("Spotify", "com.spotify.music", "Main")
val maps = App("Google Maps", "com.google.maps", "Main")
val fileApp = App("File", "com.files", "Main")
val filesApp = App("Files", "com.files.go", "Main")
val testApps = listOf(spotify, signal, maps, filesApp, fileApp)
val visibleConfig = Config(shown = testApps.map { it.key }.toSet())
val visibleState = State(config = visibleConfig)

class ResolveTest {
    private fun resolve(query: String, config: Config = visibleConfig, cwd: String? = null) =
        resolveApp(query, testApps, config, cwd)

    @Test fun labelBecomesLowercaseDashedName() = assertEquals("google-maps", maps.name)

    @Test fun exactNameIsFound() = assertEquals(Resolution.Found(spotify), resolve("spotify"))

    @Test fun uniquePrefixIsFound() = assertEquals(Resolution.Found(spotify), resolve("sp"))

    @Test fun ambiguousPrefixPicksAlphabeticallyFirst() = assertEquals(Resolution.Found(signal), resolve("s"))

    @Test fun exactMatchBeatsLongerPrefixMatch() = assertEquals(Resolution.Found(fileApp), resolve("file"))

    @Test fun queryWithSpacesMatchesDashedName() = assertEquals(Resolution.Found(maps), resolve("Google Maps"))

    @Test fun unknownIsNotFound() = assertEquals(Resolution.NotFound, resolve("xyz"))

    @Test fun emptyQueryIsNotFound() = assertEquals(Resolution.NotFound, resolve(" "))

    @Test fun hiddenAppNeedsDot() = assertEquals(Resolution.NotFound, resolve("signal", Config()))

    @Test fun hiddenAppWithDot() = assertEquals(Resolution.Found(signal), resolve(".signal", Config()))

    @Test fun dotOnlyMatchesHidden() = assertEquals(Resolution.NotFound, resolve(".signal"))

    @Test fun currentFolderWinsPrefix() {
        val config = visibleConfig.copy(folders = setOf("music"), placement = mapOf(spotify.key to "music"))
        assertEquals(Resolution.Found(spotify), resolve("s", config, cwd = "music"))
    }

    @Test fun folderPathRestrictsSearch() {
        val config = visibleConfig.copy(folders = setOf("music"), placement = mapOf(spotify.key to "music"))
        assertEquals(Resolution.NotFound, resolve("music/signal", config))
        assertEquals(Resolution.Found(spotify), resolve("music/sp", config))
        assertEquals(Resolution.Found(spotify), resolve("~/music/spotify", config))
        assertEquals(Resolution.Found(spotify), resolve("music/.spotify", config.copy(shown = emptySet())))
    }

    @Test fun dotSlashMeansCurrentFolder() {
        val config = visibleConfig.copy(folders = setOf("music"), placement = mapOf(spotify.key to "music"))
        assertEquals(Resolution.NotFound, resolve("./signal", config, cwd = "music"))
    }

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
}
