package io.github.leonardroepcke.launcher.core

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ThemeTest {
    private fun typed(input: String, state: State): State =
        reduce(reduce(state, Event.Typed(input)), Event.Submitted(testApps))

    private fun session(vararg inputs: String): State = inputs.fold(State()) { state, input -> typed(input, state) }

    @Test fun defaultIsMossNight() = assertEquals(0xFFA3B57E, themeOf(Config()).palette.prompt)

    @Test fun shipsAtLeastSixThemes() = assertTrue(themes.size >= 6)

    @Test fun namesAreUnique() = assertEquals(themeNames.size, themeNames.toSet().size)

    @Test fun parsesBareTheme() = assertEquals(Command.Theme(null), parse("theme"))

    @Test fun parsesThemeName() = assertEquals(Command.Theme("nord"), parse("theme nord"))

    @Test fun tooManyArgumentsIsUsage() = assertEquals(Command.Usage("usage: theme [name]"), parse("theme a b"))

    @Test fun listMarksCurrent() {
        val lines = session("theme nord", "theme").history.takeLast(themes.size).map { it.text }
        assertTrue("* nord" in lines)
        assertTrue("  green" in lines)
    }

    @Test fun switchChangesConfig() = assertEquals("gruvbox", session("theme gruvbox").config.theme)

    @Test fun switchIgnoresCase() = assertEquals("amber", session("theme AMBER").config.theme)

    @Test fun unknownThemeKeepsConfig() {
        val state = session("theme amber", "theme nope")
        assertEquals("amber", state.config.theme)
        assertEquals(LineKind.Error, state.history.last().kind)
    }

    @Test fun unknownStoredThemeFallsBack() = assertEquals(defaultThemeName, themeOf(Config(theme = "gone")).name)

    @Test fun themeRoundTrips() = assertEquals("nord", decodeConfig(encodeConfig(Config(theme = "nord"))).theme)

    @Test fun oldConfigLoadsDefaultTheme() = assertEquals(defaultThemeName, decodeConfig("folder\ta").theme)

    @Test fun themeSavedBeforeMossNightIsReplaced() = assertEquals("moss-night", decodeConfig("theme\tgreen").theme)

    @Test fun choosingGreenIsKept() = assertEquals("green", decodeConfig(encodeConfig(Config(theme = "green"))).theme)

    @Test fun completesThemeNames() =
        assertEquals(Completion("theme tokyo-night", emptyList()), complete("theme to", testApps, Config()))

    @Test fun completesThemeCommand() = assertEquals(Completion("theme", emptyList()), complete("the", emptyList(), Config()))

    @Test fun solarizedIsLight() = assertTrue(isLight(themeNamed("solarized-light")!!.palette))

    @Test fun mossNightIsDark() = assertFalse(isLight(themeOf(Config()).palette))

    @Test fun greenTintMatchesOriginalMatrix() {
        val original = floatArrayOf(
            0.087f, 0.170f, 0.033f, 0f, 0f,
            0.289f, 0.566f, 0.110f, 0f, 0f,
            0.045f, 0.088f, 0.017f, 0f, 0f,
            0f, 0f, 0f, 1f, 0f,
        )
        assertArrayEquals(original, tintMatrix(0xFF4AF626), 0.002f)
    }
}
