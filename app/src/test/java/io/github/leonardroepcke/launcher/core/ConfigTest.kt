package io.github.leonardroepcke.launcher.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ConfigTest {
    private val config = Config(
        folders = setOf("chat", "music"),
        shown = setOf(maps.key),
        placement = mapOf(signal.key to "chat", spotify.key to "music"),
        pinned = listOf(spotify.key, maps.key),
        aliases = mapOf("ll" to "ls -l", "lg" to "ls * | grep"),
        launches = mapOf(signal.key to 3),
    )

    @Test fun roundTrips() = assertEquals(config, decodeConfig(encodeConfig(config)))

    @Test fun emptyTextIsEmptyConfig() = assertEquals(Config(), decodeConfig(""))

    @Test fun garbageLinesAreIgnored() = assertEquals(Config(folders = setOf("a")), decodeConfig("x\nfolder\ta\nplace\tk\tmissing"))

    @Test fun oldConfigWithoutAliasesLoads() = assertEquals(
        Config(folders = setOf("chat"), pinned = listOf("a/b")),
        decodeConfig("folder\tchat\npin\ta/b"),
    )

    @Test fun globStar() = assertTrue(globMatches("s*", "spotify"))

    @Test fun globQuestionMark() = assertTrue(globMatches("fil?", "file"))

    @Test fun globIsAnchored() = assertFalse(globMatches("pot", "spotify"))

    @Test fun globEscapesRegexCharacters() = assertFalse(globMatches("a.c", "abc"))

    @Test fun folderNamesAllowUmlauts() = assertTrue(isValidFolderName("spiele-ä"))

    @Test fun folderNamesRejectSlash() = assertFalse(isValidFolderName("a/b"))
}
