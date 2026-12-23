package io.github.leonardroepcke.launcher.core

private const val separator = "\t"

fun encodeSession(history: List<Line>): String =
    history.joinToString("\n") { "${it.kind.name}$separator${it.text.replace("\n", " ")}" }

fun decodeSession(text: String): List<Line> {
    val kinds = LineKind.entries.associateBy { it.name }
    return text.lines()
        .map { it.split(separator, limit = 2) }
        .mapNotNull { row -> kinds[row[0]]?.let { kind -> Line(row.getOrElse(1) { "" }, kind) } }
        .takeLast(maxHistory)
}
