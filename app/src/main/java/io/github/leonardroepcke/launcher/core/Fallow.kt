package io.github.leonardroepcke.launcher.core

sealed interface FallowReply {
    data class Answer(val lines: List<String>) : FallowReply
    data object NotInstalled : FallowReply
    data object Denied : FallowReply
    data object Failed : FallowReply
}

const val fallowMissing = "fallow is not installed"
const val fallowDenied = "fallow refused access: both apps need the same signing key"
const val fallowFailed = "fallow did not answer, open it once and retry"

val fallowWords = listOf("block", "focus", "limit", "streak", "usage")

fun parseFallow(word: String, arguments: List<String>): Command? {
    if (word !in fallowWords) return null
    return Command.Fallow((listOf(word) + arguments).joinToString(" "))
}

fun fallowLines(reply: FallowReply): List<Line> = when (reply) {
    is FallowReply.Answer -> reply.lines.map(::output).ifEmpty { listOf(error(fallowFailed)) }
    FallowReply.NotInstalled -> listOf(error(fallowMissing))
    FallowReply.Denied -> listOf(error(fallowDenied))
    FallowReply.Failed -> listOf(error(fallowFailed))
}

fun fallowCandidates(words: List<String>, apps: List<App>): List<String> {
    val names = apps.map { it.name }
    return when (words.first().lowercase() to words.size) {
        "usage" to 2 -> names + "week"
        "limit" to 2, "block" to 2 -> names
        "limit" to 3 -> listOf("off")
        "focus" to 2, "focus" to 3 -> listOf("status", "stop")
        else -> emptyList()
    }
}
