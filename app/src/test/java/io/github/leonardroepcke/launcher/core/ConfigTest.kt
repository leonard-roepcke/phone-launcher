package io.github.leonardroepcke.launcher.core

import org.junit.Assert.assertEquals
import org.junit.Test

class ConfigTest {
    private val config = Config(
        folders = setOf("chat", "music", "music/live"),
        placement = mapOf(signal.key to "chat", spotify.key to "music/live", maps.key to mainFolder),
        pinned = listOf(spotify.key, maps.key),
        launches = mapOf(signal.key to 3),
        sorted = setOf(signal.key, maps.key),
    )

    @Test fun roundTrips() = assertEquals(config, decodeConfig(encodeConfig(config)))

    @Test fun deletingEveryFolderIsRemembered() {
        val empty = Config(folders = emptySet())
        assertEquals(empty, decodeConfig(encodeConfig(empty)))
    }

    @Test fun emptyTextIsDefaultConfig() = assertEquals(Config(), decodeConfig(""))

    @Test fun oldConfigGetsTheCategoriesAsFolders() = assertEquals(
        Config(folders = builtInFolders + "rare", placement = mapOf("a/b" to "rare"), pinned = listOf("a/b")),
        decodeConfig("folder\trare\nshown\ta/b\nplace\ta/b\trare\npin\ta/b\nalias\tx\tls"),
    )

    @Test fun garbageLinesAreIgnored() = assertEquals(Config(), decodeConfig("x\nplace\tk\tmissing"))
}
