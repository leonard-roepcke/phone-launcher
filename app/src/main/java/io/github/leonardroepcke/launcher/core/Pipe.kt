package io.github.leonardroepcke.launcher.core

data class Filter(val pattern: String, val invert: Boolean)

const val pipeUsage = "usage: <command> | grep [-v] <pattern>"
const val pipeSourceError = "grep: only ls, help, notifs, alias and fallow commands print lines to filter"

fun parsePipe(input: String): Command {
    val segments = input.split('|')
    val source = parse(segments.first())
    if (source == Command.Empty) return Command.Usage(pipeUsage)
    val filters = segments.drop(1).map { parseFilter(it) ?: return Command.Usage(pipeUsage) }
    return Command.Pipe(source, filters)
}

private fun parseFilter(segment: String): Filter? {
    val words = segment.trim().split(Regex("\\s+")).filter { it.isNotEmpty() }
    if (words.firstOrNull()?.lowercase() != "grep") return null
    val flags = words.drop(1).takeWhile { it.startsWith("-") && it.length > 1 }
    val letters = flags.joinToString("") { it.drop(1) }
    if (letters.any { it != 'v' && it != 'i' }) return null
    val pattern = words.drop(1 + flags.size).joinToString(" ")
    if (pattern.isEmpty()) return null
    return Filter(pattern, invert = 'v' in letters)
}

fun pipeLines(pipe: Command.Pipe, apps: List<App>, state: State): List<Line> =
    pipe.filters.fold(sourceLines(pipe.source, apps, state)) { lines, filter -> applyFilter(lines, filter) }

private fun sourceLines(command: Command, apps: List<App>, state: State): List<Line> = when (command) {
    is Command.Ls -> splitColumns(execute(command, apps, state.config, state.cwd).lines, command.long)
    Command.Help -> helpLines.map(::output)
    Command.Notifs -> noticeSource(state)
    is Command.Alias -> if (command.value == null) execute(command, apps, state.config, state.cwd).lines else listOf(error(pipeSourceError))
    is Command.Usage -> listOf(error(command.text))
    else -> listOf(error(pipeSourceError))
}

private fun noticeSource(state: State): List<Line> {
    if (!state.noticeAccess) return listOf(error("notifs: no notification access, type notifs"))
    return noticeLines(state.notices).map(::output)
}

private fun splitColumns(lines: List<Line>, long: Boolean): List<Line> {
    if (long) return lines
    return lines.flatMap { line ->
        if (line.kind != LineKind.Output) listOf(line) else line.text.split("  ").map { Line(it, line.kind) }
    }
}

fun applyFilter(lines: List<Line>, filter: Filter): List<Line> =
    lines.filter { line ->
        line.kind != LineKind.Output || line.text.contains(filter.pattern, ignoreCase = true) != filter.invert
    }
