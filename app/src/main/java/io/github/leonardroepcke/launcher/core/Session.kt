package io.github.leonardroepcke.launcher.core

data class Session(val history: List<Line>, val cwd: String?, val recall: List<String> = emptyList())

private const val separator = "\t"

fun encodeSession(session: Session): String {
    val cwd = "cwd$separator${session.cwd.orEmpty()}"
    val lines = session.history.map { "${it.kind.name}$separator${it.text.replace("\n", " ")}" }
    val recall = session.recall.map { "recall$separator$it" }
    return (listOf(cwd) + lines + recall).joinToString("\n")
}

fun decodeSession(text: String, config: Config): Session {
    val rows = text.lines().filter { it.isNotEmpty() }.map { it.split(separator, limit = 2) }
    val cwd = rows.firstOrNull { it.size == 2 && it[0] == "cwd" }?.get(1)?.takeIf { it in config.folders }
    val kinds = LineKind.entries.associateBy { it.name }
    val history = rows.mapNotNull { row -> kinds[row[0]]?.let { kind -> Line(row.getOrElse(1) { "" }, kind) } }
    val recall = rows.filter { it.size == 2 && it[0] == "recall" }.map { it[1] }
    return Session(history.takeLast(maxHistory), cwd, recall.takeLast(maxRecall))
}
