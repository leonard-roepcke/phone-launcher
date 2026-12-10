package io.github.leonardroepcke.launcher.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ShellTest {
    private fun typed(input: String, state: State): State =
        reduce(reduce(state, Event.Typed(input)), Event.Submitted(testApps))

    private fun session(vararg inputs: String, start: State = visibleState): State =
        inputs.fold(start) { state, input -> typed(input, state) }

    private fun hiddenSession(vararg inputs: String): State = session(*inputs, start = State())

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

    @Test fun mvIntoFolderWithSlash() = assertEquals("chat", session("mkdir chat", "mv signal chat/").config.placement[signal.key])

    @Test fun mvIntoFolderWithTildePath() = assertEquals("chat", session("mkdir chat", "mv signal ~/chat").config.placement[signal.key])

    @Test fun mvGlobMovesSeveral() = assertEquals("signal  spotify", lastText(session("mkdir s", "mv s* s", "ls s/")))

    @Test fun mvToMissingFolderFails() =
        assertEquals("mv: no such folder: nope (mkdir it first)", lastText(session("mv signal nope")))

    @Test fun mvBackToRoot() = assertNull(session("mkdir chat", "mv signal chat", "mv signal ~").config.placement[signal.key])

    @Test fun mvHiddenAppWithDot() =
        assertEquals("chat", hiddenSession("mkdir chat", "mv .signal chat").config.placement[signal.key])

    @Test fun mvHiddenAppWithoutDot() =
        assertEquals("chat", hiddenSession("mkdir chat", "mv signal chat").config.placement[signal.key])

    @Test fun mvHiddenGlobNeedsDot() {
        assertEquals("mv: not found: s*", lastText(hiddenSession("mkdir chat", "mv s* chat")))
        assertEquals(2, hiddenSession("mkdir chat", "mv .s* chat").config.placement.size)
    }

    @Test fun mvByFolderPath() =
        assertNull(session("mkdir chat", "mv signal chat", "mv chat/signal ~").config.placement[signal.key])

    @Test fun lsFolderFilters() = assertEquals("signal", lastText(session("mkdir chat", "mv signal chat", "ls chat")))

    @Test fun lsEmptyFolder() = assertEquals("(empty)", lastText(session("mkdir chat", "ls chat")))

    @Test fun lsAllHiddenGivesHint() = assertEquals("(all hidden: ls -a shows them, unhide <app>)", lastText(hiddenSession("ls")))

    @Test fun lsStarListsAllWithPaths() = assertEquals(
        "file  files  google-maps  chat/signal  spotify",
        lastText(session("mkdir chat", "mv signal chat", "ls *")),
    )

    @Test fun lsGlobFilters() = assertEquals("signal  spotify", lastText(session("ls s*")))

    @Test fun lsLongShowsPackages() {
        val lines = session("ls -l s*").history.takeLast(2).map { it.text }
        assertEquals(listOf("signal   org.thoughtcrime.securesms", "spotify  com.spotify.music"), lines)
    }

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

    @Test fun openInsideFolder() =
        assertEquals(Effect.Launch(signal), session("mkdir chat", "mv signal chat", "cd chat", "open signal").effect)

    @Test fun openInsideFolderPrefersLocalApp() =
        assertEquals(Effect.Launch(spotify), session("mkdir m", "mv spotify m", "cd m", "s").effect)

    @Test fun openOnlySeesCurrentFolder() {
        val state = session("mkdir chat", "mv signal chat", "signal")
        assertNull(state.effect)
        assertEquals("signal is in chat/: open chat/signal", lastText(state))
    }

    @Test fun openFromFolderDoesNotReachRoot() {
        val state = session("mkdir chat", "cd chat", "spotify")
        assertNull(state.effect)
        assertEquals("spotify is in ~: open ~/spotify", lastText(state))
    }

    @Test fun openWithPathReachesOtherFolder() =
        assertEquals(Effect.Launch(signal), session("mkdir chat", "mv signal chat", "open chat/signal").effect)

    @Test fun openWithRootPathFromFolder() =
        assertEquals(Effect.Launch(spotify), session("mkdir chat", "cd chat", "~/spotify").effect)

    @Test fun openHiddenInOtherFolderShowsDotPath() =
        assertEquals("signal is in chat/: open chat/.signal", lastText(hiddenSession("mkdir chat", "mv signal chat", "signal")))

    @Test fun tabOnlyCompletesCurrentFolder() {
        val state = session("mkdir chat", "mv signal chat")
        assertEquals("open spotify", reduce(state.copy(input = "open s"), Event.Completed(testApps)).input)
    }

    @Test fun tabCompletesPathIntoFolder() {
        val state = session("mkdir chat", "mv signal chat")
        assertEquals("open chat/signal", reduce(state.copy(input = "open chat/s"), Event.Completed(testApps)).input)
    }

    @Test fun pinAddsInOrder() =
        assertEquals(listOf(spotify.key, maps.key), session("pin spotify google-maps").config.pinned)

    @Test fun pinWorksForHiddenApps() =
        assertEquals(listOf(signal.key), hiddenSession("pin signal").config.pinned)

    @Test fun pinTwiceKeepsOne() = assertEquals(listOf(maps.key), session("pin google-maps", "pin google-maps").config.pinned)

    @Test fun unpinRemoves() = assertEquals(listOf(maps.key), session("pin spotify google-maps", "unpin spotify").config.pinned)

    @Test fun pinUnknownReportsError() = assertEquals("pin: not found: nope", lastText(session("pin nope")))

    @Test fun pinHasLimit() {
        val many = testApps + (1..maxPinned).map { App("app $it", "pkg.$it", "Main") }
        val config = Config(shown = many.map { it.key }.toSet())
        val state = reduce(reduce(State(config = config), Event.Typed("pin *")), Event.Submitted(many))
        assertEquals(emptyList<String>(), state.config.pinned)
        assertEquals("pin: at most $maxPinned apps, unpin one first", state.history.last().text)
    }

    @Test fun rmdirMovesAppsBackAndLeaves() {
        val state = session("mkdir chat", "mv signal chat", "cd chat", "rmdir chat")
        assertEquals("removed chat/, 1 apps moved to ~", lastText(state))
        assertNull(state.cwd)
        assertTrue(state.config.placement.isEmpty())
    }

    @Test fun hideRemovesFromLs() = assertEquals("file  files  google-maps  spotify", lastText(session("hide signal", "ls")))

    @Test fun lsAllShowsHiddenAsDotfile() =
        assertEquals("file  files  google-maps  .signal  spotify", lastText(session("hide signal", "ls -a")))

    @Test fun hiddenAppNotOpenedWithoutDot() {
        val state = hiddenSession("signal")
        assertNull(state.effect)
        assertEquals("signal is hidden: open .signal or unhide signal", lastText(state))
    }

    @Test fun hiddenAppOpenedWithDot() = assertEquals(Effect.Launch(signal), hiddenSession(".signal").effect)

    @Test fun unhideRestores() = assertEquals("signal", lastText(hiddenSession("unhide signal", "ls")))

    @Test fun unhideAcceptsDot() = assertEquals("signal", lastText(hiddenSession("unhide .signal", "ls")))

    @Test fun unhideStarShowsAll() =
        assertEquals("file  files  google-maps  signal  spotify", lastText(hiddenSession("unhide *", "ls")))

    @Test fun hideGlob() = assertEquals("google-maps  signal  spotify", lastText(session("hide fil*", "ls")))

    @Test fun hideMissing() = assertEquals("hide: not found: xyz", lastText(session("hide xyz")))

    @Test fun tabListsAmbiguousOptions() {
        val state = reduce(visibleState.copy(input = "open s"), Event.Completed(testApps))
        assertEquals("open s", state.input)
        assertEquals("signal  spotify", lastText(state))
    }
}
