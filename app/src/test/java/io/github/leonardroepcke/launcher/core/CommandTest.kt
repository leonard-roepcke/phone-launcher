package io.github.leonardroepcke.launcher.core

import org.junit.Assert.assertEquals
import org.junit.Test

class CommandTest {
    @Test fun blankInputIsEmpty() = assertEquals(Command.Empty, parse("   "))

    @Test fun lsIsParsed() = assertEquals(Command.Ls, parse(" ls "))

    @Test fun lsWithArgumentsIsUnknown() = assertEquals(Command.Unknown("ls foo"), parse("ls foo"))

    @Test fun helpIsCaseInsensitive() = assertEquals(Command.Help, parse("HELP"))

    @Test fun clearIsParsed() = assertEquals(Command.Clear, parse("clear"))

    @Test fun openTakesTheRestAsQuery() = assertEquals(Command.Open("google maps"), parse("open  google   maps"))

    @Test fun openWithoutNameIsUnknown() = assertEquals(Command.Unknown("open"), parse("open "))

    @Test fun homeIsParsed() = assertEquals(Command.Home, parse("home"))

    @Test fun homeWithWordsIsAppName() = assertEquals(Command.Open("home assistant"), parse("home assistant"))

    @Test fun bareNameIsOpen() = assertEquals(Command.Open("signal"), parse("signal"))
}
