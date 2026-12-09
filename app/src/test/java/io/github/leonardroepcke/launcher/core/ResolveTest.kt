package io.github.leonardroepcke.launcher.core

import org.junit.Assert.assertEquals
import org.junit.Test

val signal = App("Signal", "org.thoughtcrime.securesms", "Main")
val spotify = App("Spotify", "com.spotify.music", "Main")
val maps = App("Google Maps", "com.google.maps", "Main")
val fileApp = App("File", "com.files", "Main")
val filesApp = App("Files", "com.files.go", "Main")
val testApps = listOf(spotify, signal, maps, filesApp, fileApp)

class ResolveTest {
    @Test fun labelBecomesLowercaseDashedName() = assertEquals("google-maps", maps.name)

    @Test fun exactNameIsFound() = assertEquals(Resolution.Found(spotify), resolveApp("spotify", testApps))

    @Test fun uniquePrefixIsFound() = assertEquals(Resolution.Found(spotify), resolveApp("sp", testApps))

    @Test fun ambiguousPrefixPicksAlphabeticallyFirst() =
        assertEquals(Resolution.Found(signal), resolveApp("s", testApps))

    @Test fun exactMatchBeatsLongerPrefixMatch() = assertEquals(Resolution.Found(fileApp), resolveApp("file", testApps))

    @Test fun queryWithSpacesMatchesDashedName() =
        assertEquals(Resolution.Found(maps), resolveApp("Google Maps", testApps))

    @Test fun unknownIsNotFound() = assertEquals(Resolution.NotFound, resolveApp("xyz", testApps))

    @Test fun emptyQueryIsNotFound() = assertEquals(Resolution.NotFound, resolveApp(" ", testApps))

    @Test fun completeBareName() = assertEquals("signal", complete("si", testApps))

    @Test fun completeKeepsOpen() = assertEquals("open spotify", complete("open sp", testApps))

    @Test fun completeWithoutMatchKeepsInput() = assertEquals("open xy", complete("open xy", testApps))
}
