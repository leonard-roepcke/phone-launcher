package io.github.leonardroepcke.launcher.core

import org.junit.Assert.assertEquals
import org.junit.Test

class FallowTest {
    private fun answered(reply: FallowReply): List<Line> = reduce(State(), Event.FallowAnswered(reply)).history

    @Test fun usageAsksFallow() {
        val state = choose(choose(tapBar(State(), "more"), "usage"), "week")
        assertEquals(Effect.AskFallow("usage week"), state.effect)
        assertEquals(listOf(Line("~ $ usage week", LineKind.Prompt)), state.history)
    }

    @Test fun limitAndBlockNameTheApp() {
        assertEquals(Effect.AskFallow("limit spotify 30"), picked(Goal.Limit, "30"))
        assertEquals(Effect.AskFallow("limit spotify off"), picked(Goal.Limit, "off"))
        assertEquals(Effect.AskFallow("block spotify 2h"), picked(Goal.Block, "2h"))
    }

    private fun picked(goal: Goal, value: String): Effect? =
        choose(tapped(State(), appStep(Menu.Browse(goal), spotify, Config())), value).effect

    @Test fun answerKeepsTheEffectOfTheMeantime() {
        val state = reduce(State(effect = Effect.RequestHome), Event.FallowAnswered(FallowReply.Answer(listOf("5 days"))))
        assertEquals(Effect.RequestHome, state.effect)
    }

    @Test fun answerIsPrinted() =
        assertEquals(listOf(output("a 1h"), output("b 2h")), answered(FallowReply.Answer(listOf("a 1h", "b 2h"))))

    @Test fun failuresAreOneError() {
        assertEquals(listOf(error(fallowMissing)), answered(FallowReply.NotInstalled))
        assertEquals(listOf(error(fallowDenied)), answered(FallowReply.Denied))
        assertEquals(listOf(error(fallowFailed)), answered(FallowReply.Failed))
        assertEquals(listOf(error(fallowFailed)), answered(FallowReply.Answer(emptyList())))
    }
}
