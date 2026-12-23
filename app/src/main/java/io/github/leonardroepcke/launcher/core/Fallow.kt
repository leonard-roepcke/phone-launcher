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

fun fallowLines(reply: FallowReply): List<Line> = when (reply) {
    is FallowReply.Answer -> reply.lines.map(::output).ifEmpty { listOf(error(fallowFailed)) }
    FallowReply.NotInstalled -> listOf(error(fallowMissing))
    FallowReply.Denied -> listOf(error(fallowDenied))
    FallowReply.Failed -> listOf(error(fallowFailed))
}
