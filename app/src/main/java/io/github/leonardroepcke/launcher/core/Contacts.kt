package io.github.leonardroepcke.launcher.core

data class ContactNumber(val name: String, val number: String, val primary: Boolean = false)

data class CallTarget(val name: String, val number: String, val choices: Int = 1, val primary: Boolean = false)

const val contactsHint = "call: allow contacts access to pick a contact"

private val numberCharacters = "+-()/#* ".toSet()

fun isPhoneNumber(query: String): Boolean =
    query.any { it.isDigit() } && query.all { it.isDigit() || it in numberCharacters }

fun normalizeName(name: String): String = name.trim().lowercase().split(Regex("\\s+")).joinToString(" ")

fun contactNames(numbers: List<ContactNumber>): List<String> =
    numbers.map { it.name.trim() }.filter { it.isNotEmpty() }.distinctBy(::normalizeName).sortedBy(::normalizeName)

private fun matchRank(name: String, query: String): Int? = when {
    name == query -> 0
    name.startsWith(query) -> 1
    name.split(' ', '-').any { it.startsWith(query) } -> 2
    else -> null
}

fun findCallTarget(query: String, numbers: List<ContactNumber>): CallTarget? {
    val wanted = normalizeName(query)
    if (wanted.isEmpty()) return null
    val byName = numbers.groupBy { normalizeName(it.name) }
    val best = byName.keys
        .mapNotNull { name -> matchRank(name, wanted)?.let { rank -> rank to name } }
        .minWithOrNull(compareBy({ it.first }, { it.second }))
        ?: return null
    val entries = byName.getValue(best.second).distinctBy { digitsOf(it.number) }
    val chosen = entries.firstOrNull { it.primary } ?: entries.first()
    return CallTarget(chosen.name, chosen.number, entries.size, chosen.primary)
}

private fun digitsOf(number: String): String = number.filter { it.isDigit() || it == '+' }

fun callMessage(target: CallTarget, direct: Boolean): String {
    val verb = if (direct) "calling" else "dialing"
    val base = if (target.name == target.number) "$verb ${target.number}" else "$verb ${target.name} ${target.number}"
    if (target.choices <= 1) return base
    val which = if (target.primary) "primary" else "first"
    return "$base ($which of ${target.choices} numbers)"
}

fun callNotFound(query: String): String = "call: no contact: $query"
