package io.github.leonardroepcke.launcher.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ShellTest {
    private fun typed(input: String, state: State = State()): State =
        reduce(reduce(state, Event.Typed(input)), Event.Submitted(testApps))

    private fun session(vararg inputs: String): State = inputs.fold(State()) { state, input -> typed(input, state) }

    private fun lastText(state: State): String = state.history.last().text

    @Test fun mkdirShowsFolderFirstInLs() =
        assertEquals("chat/  file  files  google-maps  signal  spotify", lastText(session("mkdir chat", "ls")))

    @Test fun mkdirTwiceFails() = assertEquals("mkdir: chat/ exists", lastText(session("mkdir chat", "mkdir chat")))

    @Test fun mkdirInvalidName() = assertEquals(LineKind.Error, session("mkdir a/b").history.last().kind)

    @Test fun mvMovesAppIntoFolder() {
        val state = session("mkdir chat", "mv sig chat", "ls")
        assertEquals("chat/  file  files  google-maps  spotify", lastText(state))
        assertEquals("chat", state.config.placement[signal.key])
    }

    @Test fun mvGlobMovesSeveral() =
        assertEquals("signal  spotify", lastText(session("mkdir s", "mv s* s", "ls s/")))

    @Test fun mvToMissingFolderFails() =
        assertEquals("mv: no such folder: nope (mkdir it first)", lastText(session("mv signal nope")))

    @Test fun mvBackToRoot() =
        assertNull(session("mkdir chat", "mv signal chat", "mv signal ~").config.placement[signal.key])

    @Test fun lsFolderFilters() = assertEquals("signal", lastText(session("mkdir chat", "mv signal chat", "ls chat")))

    @Test fun lsEmptyFolder() = assertEquals("(empty)", lastText(session("mkdir chat", "ls chat")))

    @Test fun lsStarListsAllWithPaths() = assertEquals(
        "file  files  google-maps  chat/signal  spotify",
        lastText(session("mkdir chat", "mv signal chat", "ls *")),
    )

    @Test fun lsGlobFilters() = assertEquals("signal  spotify", lastText(session("ls s*")))

    @Test fun lsDotIsCurrentFolder() =
        assertEquals("signal", lastText(session("mkdir chat", "mv signal chat", "cd chat", "ls .")))

    @Test fun lsMissing() = assertEquals("ls: xyz: no such app or folder", lastText(session("ls xyz")))

    @Test fun cdChangesPrompt() {
        val state = session("mkdir chat", "cd chat", "ls")
        assertEquals("chat", state.cwd)
        assertEquals("~/chat $ ls", state.history[state.history.size - 2].text)
    }

    @Test fun cdDotDotGoesBack() = assertNull(session("mkdir chat", "cd chat", "cd ..").cwd)

    @Test fun cdMissingFolder() = assertEquals("cd: no such folder: nope", lastText(session("cd nope")))

    @Test fun rmdirMovesAppsBackAndLeaves() {
        val state = session("mkdir chat", "mv signal chat", "cd chat", "rmdir chat")
        assertEquals("removed chat/, 1 apps moved to ~", lastText(state))
        assertNull(state.cwd)
        assertTrue(state.config.placement.isEmpty())
    }

    @Test fun hideRemovesFromLs() = assertEquals("file  files  google-maps  spotify", lastText(session("hide signal", "ls")))

    @Test fun lsAllShowsHiddenAsDotfile() =
        assertEquals("file  files  google-maps  .signal  spotify", lastText(session("hide signal", "ls -a")))

    @Test fun hiddenAppNotOpenedByPrefix() =
        assertEquals(Effect.Launch(spotify), session("hide signal", "s").effect)

    @Test fun hiddenAppOpenedByExactName() =
        assertEquals(Effect.Launch(signal), session("hide signal", "signal").effect)

    @Test fun unhideRestores() =
        assertEquals("file  files  google-maps  signal  spotify", lastText(session("hide signal", "unhide signal", "ls")))

    @Test fun hideGlob() = assertEquals("google-maps  signal  spotify", lastText(session("hide fil*", "ls")))

    @Test fun hideMissing() = assertEquals("hide: not found: xyz", lastText(session("hide xyz")))

    @Test fun tabCompletesFolderForCd() = assertEquals("cd chat", reduce(session("mkdir chat").copy(input = "cd ch"), Event.Completed(testApps)).input)

    @Test fun tabCompletesHiddenForUnhide() =
        assertEquals("unhide signal", reduce(session("hide signal").copy(input = "unhide s"), Event.Completed(testApps)).input)

    @Test fun tabCompletesCommandName() = assertEquals("mkdir", reduce(State(input = "mk"), Event.Completed(testApps)).input)
}
