package io.github.leonardroepcke.launcher.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PipeTest {
    private fun outputOf(input: String, start: State = visibleState): List<String> {
        val state = reduce(reduce(start, Event.Typed(input)), Event.Submitted(testApps))
        return state.history.drop(start.history.size + 1).map { it.text }
    }

    @Test fun pipeIsParsed() = assertEquals(
        Command.Pipe(Command.Ls(showHidden = false, targets = emptyList()), listOf(Filter("sp", invert = false))),
        parse("ls | grep sp"),
    )

    @Test fun invertFlagIsParsed() = assertEquals(
        Command.Pipe(Command.Help, listOf(Filter("ls", invert = true))),
        parse("help|grep -v ls"),
    )

    @Test fun chainedGreps() = assertEquals(2, (parse("ls | grep s | grep -v x") as Command.Pipe).filters.size)

    @Test fun grepWithoutPatternIsUsage() = assertEquals(Command.Usage(pipeUsage), parse("ls | grep"))

    @Test fun nonGrepRightSideIsUsage() = assertEquals(Command.Usage(pipeUsage), parse("ls | open"))

    @Test fun unknownGrepFlagIsUsage() = assertEquals(Command.Usage(pipeUsage), parse("ls | grep -x a"))

    @Test fun emptyLeftSideIsUsage() = assertEquals(Command.Usage(pipeUsage), parse("| grep a"))

    @Test fun lsGrepKeepsMatchingApps() = assertEquals(listOf("spotify"), outputOf("ls | grep sp"))

    @Test fun grepIsCaseInsensitive() = assertEquals(listOf("spotify"), outputOf("ls | grep SP"))

    @Test fun grepVDropsMatches() = assertEquals(listOf("file", "files", "signal", "spotify"), outputOf("ls * | grep -v google"))

    @Test fun chainedFilters() = assertEquals(listOf("google-maps", "signal"), outputOf("ls | grep s | grep -v spot | grep -v file"))

    @Test fun helpGrep() = assertEquals(helpLines.filter { "pin" in it }, outputOf("help | grep pin"))

    @Test fun lsLongKeepsWholeLines() = assertEquals(1, outputOf("ls -l | grep signal").size)

    @Test fun errorsPassThrough() = assertEquals(listOf("ls: nope: no such app or folder"), outputOf("ls nope | grep x"))

    @Test fun commandsWithoutOutputAreErrors() = assertEquals(listOf(pipeSourceError), outputOf("open signal | grep x"))

    @Test fun pipedOpenDoesNotLaunch() {
        val state = reduce(reduce(visibleState, Event.Typed("open signal | grep x")), Event.Submitted(testApps))
        assertEquals(null, state.effect)
    }

    @Test fun aliasListGrep() {
        val start = visibleState.copy(config = visibleConfig.copy(aliases = mapOf("a" to "ls", "b" to "help")))
        assertEquals(listOf("b=help"), outputOf("alias | grep help", start))
    }

    @Test fun notifsWithoutAccessIsError() = assertTrue(outputOf("notifs | grep x").single().startsWith("notifs:"))

    @Test fun notifsGrep() {
        val notices = listOf(Notice("1", "signal", "anna", "hi"), Notice("2", "mail", "bob", "invoice"))
        val start = visibleState.copy(notices = notices, noticeAccess = true)
        assertEquals(listOf("mail: bob - invoice"), outputOf("notifs | grep bob", start))
    }

    @Test fun filterKeepsNonOutputLines() {
        val lines = listOf(output("abc"), error("abc fail"), output("xyz"))
        assertEquals(listOf(error("abc fail"), output("xyz")), applyFilter(lines, Filter("abc", invert = true)))
    }
}
