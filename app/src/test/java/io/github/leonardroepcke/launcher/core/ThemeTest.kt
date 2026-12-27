package io.github.leonardroepcke.launcher.core

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ThemeTest {
    @Test fun defaultIsMossNight() = assertEquals(0xFFA3B57E, themeOf(Config()).palette.prompt)

    @Test fun shipsAtLeastSixThemes() = assertTrue(themes.size >= 6)

    @Test fun namesAreUnique() = assertEquals(themeNames.size, themeNames.toSet().size)

    @Test fun pickingAThemeSwitchesAndMarksIt() {
        val state = choose(choose(tapBar(State(), "more"), "theme"), "nord")
        assertEquals("nord", state.config.theme)
        assertTrue(pageOf(state.menu, state.config, testApps)!!.choices.any { it.label == "nord" && it.selected })
    }

    @Test fun unknownStoredThemeFallsBack() = assertEquals(defaultThemeName, themeOf(Config(theme = "gone")).name)

    @Test fun themeRoundTrips() = assertEquals("nord", decodeConfig(encodeConfig(Config(theme = "nord"))).theme)

    @Test fun oldConfigLoadsDefaultTheme() = assertEquals(defaultThemeName, decodeConfig("folder\ta").theme)

    @Test fun themeSavedBeforeMossNightIsReplaced() = assertEquals("moss-night", decodeConfig("theme\tgreen").theme)

    @Test fun choosingGreenIsKept() = assertEquals("green", decodeConfig(encodeConfig(Config(theme = "green"))).theme)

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
