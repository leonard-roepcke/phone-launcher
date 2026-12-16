package io.github.leonardroepcke.launcher.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CommandTest {
    @Test fun blankInputIsEmpty() = assertEquals(Command.Empty, parse("   "))

    @Test fun lsIsParsed() = assertEquals(Command.Ls(showHidden = false, targets = emptyList()), parse(" ls "))

    @Test fun lsAllFlag() = assertEquals(Command.Ls(showHidden = true, targets = emptyList()), parse("ls -a"))

    @Test fun lsCombinedFlagsAndTargets() =
        assertEquals(Command.Ls(showHidden = true, targets = listOf("games", "s*"), long = true), parse("ls -la games s*"))

    @Test fun lsUnknownFlagIsUsage() = assertTrue(parse("ls -x") is Command.Usage)

    @Test fun lsDotAndStarAreTargets() =
        assertEquals(Command.Ls(showHidden = false, targets = listOf(".", "*")), parse("ls . *"))

    @Test fun helpIsCaseInsensitive() = assertEquals(Command.Help, parse("HELP"))

    @Test fun clearIsParsed() = assertEquals(Command.Clear, parse("clear"))

    @Test fun openTakesTheRestAsQuery() = assertEquals(Command.Open("google maps"), parse("open  google   maps"))

    @Test fun openWithoutNameIsUsage() = assertTrue(parse("open ") is Command.Usage)

    @Test fun homeIsParsed() = assertEquals(Command.Home, parse("home"))

    @Test fun homeWithWordsIsAppName() = assertEquals(Command.Open("home assistant"), parse("home assistant"))

    @Test fun bareNameIsOpen() = assertEquals(Command.Open("signal"), parse("signal"))

    @Test fun cdWithoutTargetGoesHome() = assertEquals(Command.Cd(null), parse("cd"))

    @Test fun cdTarget() = assertEquals(Command.Cd("games"), parse("cd games"))

    @Test fun mkdirSeveral() = assertEquals(Command.Mkdir(listOf("a", "b")), parse("mkdir a b"))

    @Test fun mkdirWithoutNameIsUsage() = assertTrue(parse("mkdir") is Command.Usage)

    @Test fun rmdirParsed() = assertEquals(Command.Rmdir(listOf("games")), parse("rmdir games"))

    @Test fun mvLastWordIsDestination() =
        assertEquals(Command.Mv(listOf("signal", "sp*"), "chat"), parse("mv signal sp* chat"))

    @Test fun mvNeedsTwoArguments() = assertTrue(parse("mv signal") is Command.Usage)

    @Test fun hideParsed() = assertEquals(Command.Hide(listOf("f*")), parse("hide f*"))

    @Test fun unhideParsed() = assertEquals(Command.Unhide(listOf("files")), parse("unhide files"))

    @Test fun oIsOpen() = assertEquals(Command.Open("google maps"), parse("o google maps"))

    @Test fun oWithoutNameIsUsage() = assertEquals(Command.Usage("usage: open <name>"), parse("o"))

    @Test fun oIsACommandName() = assertTrue("o" in commandNames)
}
