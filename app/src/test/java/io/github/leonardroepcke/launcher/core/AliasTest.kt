package io.github.leonardroepcke.launcher.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AliasTest {
    private fun session(vararg inputs: String, start: State = visibleState): State =
        inputs.fold(start) { state, input -> reduce(reduce(state, Event.Typed(input)), Event.Submitted(testApps)) }

    private fun lastText(state: State): String = state.history.last().text

    @Test fun aliasWithoutArgumentsLists() = assertEquals(Command.Alias(null, null), parse("alias"))

    @Test fun aliasDefinitionKeepsWords() = assertEquals(Command.Alias("ll", "ls -l"), parse("alias LL=ls  -l"))

    @Test fun aliasNameOnlyShows() = assertEquals(Command.Alias("ll", null), parse("alias ll"))

    @Test fun aliasWithEmptyValueIsUsage() = assertTrue(parse("alias ll=") is Command.Usage)

    @Test fun aliasMayContainPipe() = assertEquals(Command.Alias("lg", "ls * | grep"), parse("alias lg=ls * | grep"))

    @Test fun unaliasParsed() = assertEquals(Command.Unalias(listOf("ll")), parse("unalias ll"))

    @Test fun unaliasWithoutNameIsUsage() = assertTrue(parse("unalias") is Command.Usage)

    @Test fun expandsFirstWord() = assertEquals("ls -l s*", expandAlias("ll s*", mapOf("ll" to "ls -l")))

    @Test fun leavesOtherWordsAlone() = assertEquals("open ll", expandAlias("open ll", mapOf("ll" to "ls -l")))

    @Test fun expandsChains() = assertEquals("open spotify", expandAlias("m", mapOf("m" to "music", "music" to "open spotify")))

    @Test fun selfReferenceStops() = assertEquals("ls -a", expandAlias("ls", mapOf("ls" to "ls -a")))

    @Test fun loopStops() = assertEquals("a", expandAlias("a", mapOf("a" to "b", "b" to "a")))

    @Test fun expandsBeforePipe() = assertEquals("ls *|grep x", expandAlias("la|grep x", mapOf("la" to "ls *")))

    @Test fun defineAndRun() {
        val state = session("alias m=open spotify", "m")
        assertEquals(mapOf("m" to "open spotify"), state.config.aliases)
        assertEquals(Effect.Launch(spotify), state.effect)
    }

    @Test fun echoShowsTypedInput() = assertEquals("~ $ m", session("alias m=open spotify", "m").history[2].text)

    @Test fun aliasArgumentsAreAppended() = assertEquals("signal  spotify", lastText(session("alias l=ls", "l s*")))

    @Test fun listShowsAliasesSorted() =
        assertEquals(listOf("a=ls", "b=help"), session("alias b=help", "alias a=ls", "alias").history.takeLast(2).map { it.text })

    @Test fun listWithoutAliases() = assertEquals("(no aliases)", lastText(session("alias")))

    @Test fun showOneAlias() = assertEquals("l=ls -a", lastText(session("alias l=ls -a", "alias l")))

    @Test fun unknownAliasIsError() = assertEquals(LineKind.Error, session("alias nope").history.last().kind)

    @Test fun invalidNameIsError() = assertEquals("alias: invalid name: a/b", lastText(session("alias a/b=ls")))

    @Test fun aliasCantBeRedefined() = assertEquals(LineKind.Error, session("alias alias=ls").history.last().kind)

    @Test fun unaliasRemoves() = assertEquals(emptyMap<String, String>(), session("alias l=ls", "unalias l").config.aliases)

    @Test fun unaliasUnknownIsError() = assertEquals("unalias: no such alias: x", lastText(session("unalias x")))

    @Test fun aliasesCompleteAsFirstWord() =
        assertEquals(Completion("music", emptyList()), complete("mus", testApps, visibleConfig.copy(aliases = mapOf("music" to "ls"))))
}
