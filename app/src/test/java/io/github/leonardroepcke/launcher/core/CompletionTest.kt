package io.github.leonardroepcke.launcher.core

import org.junit.Assert.assertEquals
import org.junit.Test

class CompletionTest {
    private fun tab(input: String, config: Config = visibleConfig) = complete(input, testApps, config)

    @Test fun uniqueMatchCompletesFully() = assertEquals(Completion("open google-maps", emptyList()), tab("open go"))

    @Test fun ambiguousStopsAtDifference() = assertEquals(Completion("open s", listOf("signal", "spotify")), tab("open s"))

    @Test fun sharedPrefixIsExtended() = assertEquals(Completion("open file", emptyList()), tab("open fi"))

    @Test fun noProgressListsOptions() = assertEquals(Completion("open file", listOf("file", "files")), tab("open file"))

    @Test fun singleExactMatchStaysQuiet() = assertEquals(Completion("open spotify", emptyList()), tab("open spotify"))

    @Test fun noMatchKeepsInput() = assertEquals(Completion("open xy", emptyList()), tab("open xy"))

    @Test fun firstWordCompletesCommands() = assertEquals(Completion("mkdir", emptyList()), tab("mk"))

    @Test fun dotCompletesHiddenApps() = assertEquals(Completion("open .google-maps", emptyList()), tab("open .g", Config()))

    @Test fun plainDoesNotCompleteHidden() = assertEquals(Completion("open g", emptyList()), tab("open g", Config()))

    @Test fun unhideCompletesHiddenWithoutDot() = assertEquals(Completion("unhide google-maps", emptyList()), tab("unhide g", Config()))

    @Test fun cdCompletesFolders() =
        assertEquals(Completion("cd music/", emptyList()), tab("cd m", visibleConfig.copy(folders = setOf("music"))))

    @Test fun oCompletesApps() = assertEquals(Completion("o google-maps", emptyList()), tab("o go"))
}
