package io.github.leonardroepcke.launcher.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test

class QuickTest {
    private fun own(name: String) = App(name, "io.github.leonardroepcke.$name", "Main")

    private val apps = listOf(own("clock"), own("cards"), own("fallow"))

    private fun stepOf(label: String): Step = quickChoices(apps).first { it.label == label }.step

    private fun bar(apps: List<App>): List<String> = barRows(apps).first().map { it.label }

    @Test fun onlyInstalledAppsAreOffered() =
        assertEquals(listOf("timer", "alarm", "learn", "focus"), quickChoices(apps).map { it.label })

    @Test fun theButtonNeedsAMossApp() {
        assertFalse("do" in bar(testApps))
        assertEquals(listOf("open", "do", "mv", "ctl"), bar(apps))
    }

    @Test fun aLinkIsOpenedAndLogged() {
        val state = tapped(State(menu = quickMenu), stepOf("timer"))
        assertEquals(Effect.OpenLink(QuickLink("clock", "timer")), state.effect)
        assertEquals(listOf(Line("~ $ clock timer", LineKind.Prompt)), state.history)
        assertEquals(Menu.Closed, state.menu)
        assertEquals("moss://clock/timer", QuickLink("clock", "timer").uri)
    }

    @Test fun learnStartsTheCardsAppAndFocusAsksForALength() {
        assertEquals(Effect.Launch(own("cards")), tapped(State(), stepOf("learn")).effect)
        assertEquals(Menu.Topics(Topic.Focus), tapped(State(), stepOf("focus")).menu)
    }

    @Test fun anOldAppGivesOneError() {
        val link = QuickLink("notes", "new")
        assertEquals(listOf(error(quickFailed(link))), reduce(State(), Event.LinkFailed(link)).history)
    }
}
