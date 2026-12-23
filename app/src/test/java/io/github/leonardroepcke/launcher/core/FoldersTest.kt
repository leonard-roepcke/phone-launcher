package io.github.leonardroepcke.launcher.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class FoldersTest {
    private val nested = Config(folders = setOf("media", "media/music", "media/music/live", "work"))

    private fun folder(config: Config, app: App): String = folderOf(config, app)

    @Test fun appsStartInTheirGuessedFolder() = assertEquals("social", folder(Config(), signal))

    @Test fun appsWithoutFolderAreInMain() {
        assertEquals(mainFolder, folder(Config(), fileApp))
        assertEquals(mainFolder, folder(Config(folders = emptySet()), signal))
    }

    @Test fun mainIsListedLastAtTheTop() = assertEquals(listOf("media", "work", "main"), subfoldersOf(nested, topLevel))

    @Test fun subfoldersAreDirectChildren() = assertEquals(listOf("media/music"), subfoldersOf(nested, "media"))

    @Test fun childrenSortRightAfterTheirParent() =
        assertEquals(listOf("a", "a/x", "a-b"), sortedFolders(Config(folders = setOf("a-b", "a/x", "a"))))

    @Test fun parentOfFilledSubfolderCountsAsFilled() {
        val config = placeApps(nested, listOf(signal), "media/music/live")
        assertEquals(listOf("media", "main"), filledSubfolders(config, testApps, topLevel))
    }

    @Test fun placedAppMovesAndCanGoBackToMain() {
        val placed = placeApps(Config(), listOf(signal), "work")
        assertEquals("work", folder(placed, signal))
        assertEquals(mainFolder, folder(placeApps(placed, listOf(signal), mainFolder), signal))
    }

    @Test fun renameTakesSubfoldersAndGuessedAppsAlong() {
        val config = placeApps(nested, listOf(signal), "media/music")
        val renamed = moveFolder(config, testApps, "media", "sound")
        assertEquals(setOf("sound", "sound/music", "sound/music/live", "work"), renamed.folders)
        assertEquals("sound/music", folder(renamed, signal))
        assertEquals("sound", folder(renamed, spotify))
    }

    @Test fun renameLeavesFoldersWithTheSamePrefixAlone() {
        val config = Config(folders = setOf("web", "web-dev"))
        assertEquals(setOf("net", "web-dev"), moveFolder(config, testApps, "web", "net").folders)
    }

    @Test fun removeMovesAppsAndSubfoldersUp() {
        val config = placeApps(nested, listOf(signal), "media/music")
        val removed = removeFolder(config, testApps, "media/music")
        assertEquals(setOf("media", "media/live", "work"), removed.folders)
        assertEquals("media", folder(removed, signal))
    }

    @Test fun removeAtTheTopMovesAppsToMain() {
        val removed = removeFolder(nested, testApps, "media")
        assertEquals(setOf("music", "music/live", "work"), removed.folders)
        assertEquals(mainFolder, folder(removed, spotify))
        assertEquals(mainFolder, folder(addFolder(removed, "media"), spotify))
    }

    @Test fun placementOfUninstalledAppsSurvivesRename() {
        val config = nested.copy(placement = mapOf("gone/app" to "media/music"))
        assertEquals("a/music", moveFolder(config, testApps, "media", "a").placement["gone/app"])
    }

    @Test fun folderNames() {
        assertTrue(isFreeFolderName(nested, topLevel, "spiele-ä"))
        assertTrue(isFreeFolderName(nested, "work", "media"))
        listOf("", "a/b", "a b", mainFolder, "media", "x".repeat(maxFolderName + 1))
            .forEach { assertFalse(it, isFreeFolderName(nested, topLevel, it)) }
    }

    @Test fun systemCategoryWinsOverTheGuess() {
        assertEquals("games", guessCategory("games", "com.example.mail"))
        assertEquals("social", guessCategory(null, "org.thoughtcrime.securesms"))
        assertEquals(otherCategory, guessCategory(null, "x.y"))
    }
}
