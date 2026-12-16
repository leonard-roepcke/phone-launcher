package io.github.leonardroepcke.launcher.core

data class Recall(val entries: List<String> = emptyList(), val position: Int? = null, val draft: String = "")

data class Recalled(val recall: Recall, val input: String)

const val maxRecall = 100

fun remember(recall: Recall, input: String): Recall {
    val entry = input.trim()
    val skip = entry.isEmpty() || entry == recall.entries.lastOrNull()
    val entries = if (skip) recall.entries else (recall.entries + entry).takeLast(maxRecall)
    return Recall(entries)
}

fun recallUp(recall: Recall, input: String): Recalled {
    if (recall.entries.isEmpty()) return Recalled(recall, input)
    val position = recall.position
    if (position == null) {
        val index = recall.entries.lastIndex
        return Recalled(recall.copy(position = index, draft = input), recall.entries[index])
    }
    val index = (position - 1).coerceAtLeast(0)
    return Recalled(recall.copy(position = index), recall.entries[index])
}

fun recallDown(recall: Recall, input: String): Recalled {
    val position = recall.position ?: return Recalled(recall, input)
    if (position >= recall.entries.lastIndex) return Recalled(recall.copy(position = null, draft = ""), recall.draft)
    return Recalled(recall.copy(position = position + 1), recall.entries[position + 1])
}
