package io.github.leonardroepcke.launcher.core

fun isGlob(pattern: String): Boolean = pattern.any { it == '*' || it == '?' }

fun globMatches(pattern: String, name: String): Boolean {
    val regex = pattern.lowercase().map { char ->
        when (char) {
            '*' -> ".*"
            '?' -> "."
            else -> Regex.escape(char.toString())
        }
    }.joinToString("")
    return Regex(regex).matches(name)
}
