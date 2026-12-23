package io.github.leonardroepcke.launcher.core

enum class Switch(val label: String) { Wifi("wifi"), Bluetooth("bluetooth"), Torch("torch"), Dnd("dnd"), Hotspot("hotspot") }

enum class Level(val label: String) { Brightness("bright"), Volume("vol") }

data class Controls(
    val switches: Map<Switch, Boolean?> = emptyMap(),
    val levels: Map<Level, Int?> = emptyMap(),
)

sealed interface ControlAction {
    data class Flip(val switch: Switch, val on: Boolean?) : ControlAction
    data class Set(override val level: Level, val percent: Int) : LevelAction
    data class Step(override val level: Level, val delta: Int) : LevelAction
}

sealed interface LevelAction : ControlAction {
    val level: Level
}

const val levelStep = 10
private const val meterWidth = 10

fun targetPercent(action: LevelAction, current: Int?): Int? = when (action) {
    is ControlAction.Set -> action.percent
    is ControlAction.Step -> current?.let { (it + action.delta).coerceIn(0, 100) }
}

fun targetSwitch(action: ControlAction.Flip, current: Boolean?): Boolean = action.on ?: (current != true)

fun meter(percent: Int?): String {
    if (percent == null) return "n/a"
    val filled = (percent.coerceIn(0, 100) * meterWidth + 50) / 100
    return "█".repeat(filled) + "░".repeat(meterWidth - filled) + " ${percent.toString().padStart(3)}%"
}

fun switchLine(switch: Switch, value: Boolean?): String {
    val box = when (value) {
        true -> "[x]"
        false -> "[ ]"
        null -> "[-]"
    }
    return "$box ${switch.label}"
}
