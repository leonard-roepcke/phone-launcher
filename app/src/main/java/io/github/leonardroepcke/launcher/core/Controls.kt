package io.github.leonardroepcke.launcher.core

import kotlin.math.roundToInt

enum class Switch(val label: String) { Wifi("wifi"), Bluetooth("bluetooth"), Torch("torch"), Dnd("dnd"), Hotspot("hotspot") }

enum class Level(val label: String) { Brightness("bright"), Volume("vol") }

data class Controls(
    val switches: Map<Switch, Boolean?> = emptyMap(),
    val levels: Map<Level, Int?> = emptyMap(),
)

sealed interface ControlAction {
    data class Flip(val switch: Switch, val on: Boolean?) : ControlAction
    data class Set(val level: Level, val percent: Int) : ControlAction
}

private const val sliderStep = 5

fun targetSwitch(action: ControlAction.Flip, current: Boolean?): Boolean = action.on ?: (current != true)

fun percentAt(fraction: Float): Int = ((fraction * 100 / sliderStep).roundToInt() * sliderStep).coerceIn(0, 100)

fun stateText(value: Boolean?): String = when (value) {
    true -> "on"
    false -> "off"
    null -> "n/a"
}

fun percentText(percent: Int?): String = if (percent == null) "n/a" else "$percent%"
