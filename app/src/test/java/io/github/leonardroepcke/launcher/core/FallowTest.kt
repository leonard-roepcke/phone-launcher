package io.github.leonardroepcke.launcher.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class FallowTest {
    private fun submitted(input: String, start: State = visibleState): State =
        reduce(reduce(start, Event.Typed(input)), Event.Submitted(testApps))

    private fun answered(input: String, reply: FallowReply): List<Line> {
        val asked = submitted(input)
        val filters = (asked.effect as Effect.AskFallow).filters
        val done = reduce(asked.copy(effect = null), Event.FallowAnswered(reply, filters))
        return done.history.drop(asked.history.size)
    }

    private fun tab(input: String, config: Config = visibleConfig): Completion = complete(input, testApps, config)

    @Test fun everyWordIsForwarded() =
        fallowWords.forEach { assertEquals(Command.Fallow(it), parse(it)) }

    @Test fun fullLineIsForwarded() = assertEquals(Command.Fallow("limit Spotify 30"), parse(" LIMIT  Spotify 30 "))

    @Test fun wordsAreCommandNames() = assertTrue(commandNames.containsAll(fallowWords))

    @Test fun openStillReachesAppsNamedLikeACommand() = assertEquals(Command.Open("focus"), parse("open focus"))

    @Test fun submitEchoesAndAsks() {
        val state = submitted("block spotify 2h")
        assertEquals(Effect.AskFallow("block spotify 2h"), state.effect)
        assertEquals(listOf(Line("~ $ block spotify 2h", LineKind.Prompt)), state.history)
    }

    @Test fun aliasIsExpandedBeforeForwarding() {
        val start = visibleState.copy(config = visibleConfig.copy(aliases = mapOf("f" to "focus 25m")))
        assertEquals(Effect.AskFallow("focus 25m"), submitted("f", start).effect)
    }


    @Test fun answerKeepsInputAndEffectOfTheMeantime() {
        val busy = visibleState.copy(input = "op", effect = Effect.RequestHome)
        val state = reduce(busy, Event.FallowAnswered(FallowReply.Answer(listOf("5 days")), emptyList()))
        assertEquals("op", state.input)
        assertEquals(Effect.RequestHome, state.effect)
    }

    @Test fun answerIsPrinted() =
        assertEquals(listOf(output("a 1h"), output("b 2h")), answered("usage", FallowReply.Answer(listOf("a 1h", "b 2h"))))

    @Test fun answerIsFiltered() =
        assertEquals(listOf(output("Bob 2h")), answered("usage | grep h | grep -v a", FallowReply.Answer(listOf("a 1h", "Bob 2h"))))

    @Test fun missingFallowIsOneErrorEvenPiped() =
        assertEquals(listOf(error(fallowMissing)), answered("usage | grep x", FallowReply.NotInstalled))

    @Test fun failuresAreOneError() {
        assertEquals(listOf(error(fallowDenied)), answered("usage", FallowReply.Denied))
        assertEquals(listOf(error(fallowFailed)), answered("usage", FallowReply.Failed))
        assertEquals(listOf(error(fallowFailed)), answered("usage", FallowReply.Answer(emptyList())))
    }

    @Test fun commandNameCompletes() = assertEquals("streak", tab("str").input)

    @Test fun appNamesComplete() =
        listOf("usage", "limit", "block").forEach { assertEquals("$it spotify", tab("$it sp").input) }

    @Test fun hiddenAppsCompleteWithoutDot() = assertEquals("limit google-maps", tab("limit g", Config()).input)

    @Test fun keywordsComplete() {
        assertEquals("usage week", tab("usage w").input)
        assertEquals("limit spotify off", tab("limit spotify o").input)
        assertEquals("focus status", tab("focus sta").input)
    }

    @Test fun durationDoesNotCompleteToApps() = assertEquals("block spotify s", tab("block spotify s").input)
}
