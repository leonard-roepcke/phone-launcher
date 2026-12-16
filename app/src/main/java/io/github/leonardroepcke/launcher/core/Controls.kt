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

private val switchWords = mapOf(
    "wifi" to Switch.Wifi,
    "bt" to Switch.Bluetooth,
    "bluetooth" to Switch.Bluetooth,
    "torch" to Switch.Torch,
    "dnd" to Switch.Dnd,
    "hotspot" to Switch.Hotspot,
)

private val levelWords = mapOf("bright" to Level.Brightness, "vol" to Level.Volume)

val controlWords: List<String> = switchWords.keys.toList() + levelWords.keys + "ctl"

fun parseControl(word: String, arguments: List<String>): Command? {
    switchWords[word]?.let { return parseSwitch(it, word, arguments) }
    levelWords[word]?.let { return parseLevel(it, word, arguments) }
    return null
}

private fun parseSwitch(switch: Switch, word: String, arguments: List<String>): Command {
    val on = when (arguments.singleOrNull()?.lowercase()) {
        null -> if (arguments.isEmpty()) null else return Command.Usage("usage: $word [on|off]")
        "on" -> true
        "off" -> false
        else -> return Command.Usage("usage: $word [on|off]")
    }
    return Command.Control(ControlAction.Flip(switch, on))
}

private fun parseLevel(level: Level, word: String, arguments: List<String>): Command {
    val usage = Command.Usage("usage: $word <0-100|+|->")
    val argument = arguments.singleOrNull() ?: return usage
    val action = when (argument) {
        "+" -> ControlAction.Step(level, levelStep)
        "-" -> ControlAction.Step(level, -levelStep)
        else -> argument.toIntOrNull()?.takeIf { it in 0..100 }?.let { ControlAction.Set(level, it) } ?: return usage
    }
    return Command.Control(action)
}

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

fun controlLines(controls: Controls): List<String> =
    Switch.entries.map { switchLine(it, controls.switches[it]) } +
        Level.entries.map { "${it.label.padEnd(6)} ${meter(controls.levels[it])}" }
