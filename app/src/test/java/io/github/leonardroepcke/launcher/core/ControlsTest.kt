package io.github.leonardroepcke.launcher.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ControlsTest {
    @Test fun stepIsClamped() = assertEquals(100, targetPercent(ControlAction.Step(Level.Volume, 10), 95))

    @Test fun stepUnknownStaysUnknown() = assertNull(targetPercent(ControlAction.Step(Level.Volume, 10), null))

    @Test fun flipWithoutValueInverts() {
        assertTrue(targetSwitch(ControlAction.Flip(Switch.Torch, null), false))
        assertFalse(targetSwitch(ControlAction.Flip(Switch.Torch, null), true))
        assertTrue(targetSwitch(ControlAction.Flip(Switch.Torch, null), null))
    }

    @Test fun meterDrawsBar() = assertEquals("████░░░░░░  40%", meter(40))

    @Test fun meterUnknown() = assertEquals("n/a", meter(null))

    @Test fun switchBoxes() {
        assertEquals("[x] bluetooth", switchLine(Switch.Bluetooth, true))
        assertEquals("[ ] torch", switchLine(Switch.Torch, false))
        assertEquals("[-] dnd", switchLine(Switch.Dnd, null))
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
        val action = ControlAction.Step(Level.Brightness, levelStep)
        assertEquals(Effect.Control(action), reduce(State(), Event.ControlTapped(action)).effect)
    }

    @Test fun hotspotBox() = assertEquals("[-] hotspot", switchLine(Switch.Hotspot, null))
}
