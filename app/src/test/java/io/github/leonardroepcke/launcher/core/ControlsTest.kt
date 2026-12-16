package io.github.leonardroepcke.launcher.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ControlsTest {
    private fun typed(input: String, state: State = visibleState): State =
        reduce(reduce(state, Event.Typed(input)), Event.Submitted(testApps))

    @Test fun btToggles() = assertEquals(Command.Control(ControlAction.Flip(Switch.Bluetooth, null)), parse("bt"))

    @Test fun btOn() = assertEquals(Command.Control(ControlAction.Flip(Switch.Bluetooth, true)), parse("bt on"))

    @Test fun torchOff() = assertEquals(Command.Control(ControlAction.Flip(Switch.Torch, false)), parse("TORCH off"))

    @Test fun switchRejectsJunk() = assertEquals(Command.Usage("usage: dnd [on|off]"), parse("dnd maybe"))

    @Test fun brightSets() = assertEquals(Command.Control(ControlAction.Set(Level.Brightness, 40)), parse("bright 40"))

    @Test fun volSteps() = assertEquals(Command.Control(ControlAction.Step(Level.Volume, -levelStep)), parse("vol -"))

    @Test fun levelRejectsOutOfRange() = assertEquals(Command.Usage("usage: vol <0-100|+|->"), parse("vol 150"))

    @Test fun levelNeedsArgument() = assertEquals(Command.Usage("usage: bright <0-100|+|->"), parse("bright"))

    @Test fun ctlParses() = assertEquals(Command.Ctl, parse("ctl"))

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

    @Test fun commandBecomesEffect() =
        assertEquals(Effect.Control(ControlAction.Flip(Switch.Dnd, true)), typed("dnd on").effect)

    @Test fun ctlTogglesPanel() {
        val opened = typed("ctl")
        assertTrue(opened.panelOpen)
        assertFalse(typed("ctl", opened).panelOpen)
    }

    @Test fun swipeOpensPanel() = assertTrue(reduce(visibleState, Event.PanelShown(true)).panelOpen)

    @Test fun controlResultIsLogged() {
        val state = reduce(typed("torch"), Event.ControlDone("torch: on"))
        assertNull(state.effect)
        assertEquals("torch: on", state.history.last().text)
    }

    @Test fun tapInPanelRunsControl() {
        val action = ControlAction.Step(Level.Brightness, levelStep)
        assertEquals(Effect.Control(action), reduce(visibleState, Event.ControlTapped(action)).effect)
    }

    @Test fun tabCompletesOnOff() = assertEquals("bt off", complete("bt of", testApps, visibleConfig).input)

    @Test fun hotspotParses() = assertEquals(Command.Control(ControlAction.Flip(Switch.Hotspot, null)), parse("hotspot"))

    @Test fun hotspotRejectsJunk() = assertEquals(Command.Usage("usage: hotspot [on|off]"), parse("hotspot now"))

    @Test fun hotspotBox() = assertEquals("[-] hotspot", switchLine(Switch.Hotspot, null))

    @Test fun hotspotInPanel() = assertTrue("[x] hotspot" in controlLines(Controls(switches = mapOf(Switch.Hotspot to true))))

    @Test fun hotspotIsCommand() = assertTrue("hotspot" in commandNames)
}
