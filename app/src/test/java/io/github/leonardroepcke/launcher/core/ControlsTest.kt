package io.github.leonardroepcke.launcher.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ControlsTest {
    @Test fun sliderSnapsAndIsClamped() = assertEquals(listOf(0, 45, 100), listOf(-0.2f, 0.46f, 1.4f).map(::percentAt))

    @Test fun flipWithoutValueInverts() {
        assertTrue(targetSwitch(ControlAction.Flip(Switch.Torch, null), false))
        assertFalse(targetSwitch(ControlAction.Flip(Switch.Torch, null), true))
        assertTrue(targetSwitch(ControlAction.Flip(Switch.Torch, null), null))
    }

    @Test fun unknownValuesAreNotAvailable() {
        assertEquals("n/a", stateText(null))
        assertEquals("n/a", percentText(null))
    }

    @Test fun barButtonFlipsTheSwitch() =
        assertEquals(Effect.Control(ControlAction.Flip(Switch.Torch, null)), tapBar(State(), "torch").effect)

    @Test fun ctlTogglesPanel() {
        val opened = tapBar(State(), "ctl")
        assertTrue(opened.panelOpen)
        assertFalse(tapBar(opened, "ctl").panelOpen)
    }

    @Test fun controlResultIsLogged() {
        val state = reduce(tapBar(State(), "torch"), Event.ControlDone("torch: on"))
        assertNull(state.effect)
        assertEquals("torch: on", state.history.last().text)
    }

    @Test fun tapInPanelRunsControl() {
        val action = ControlAction.Set(Level.Brightness, 40)
        assertEquals(Effect.Control(action), reduce(State(), Event.ControlTapped(action)).effect)
    }
}
