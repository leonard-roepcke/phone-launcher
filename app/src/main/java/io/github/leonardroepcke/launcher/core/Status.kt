package io.github.leonardroepcke.launcher.core

import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale

private val timeFormat = DateTimeFormatter.ofPattern("HH:mm", Locale.ENGLISH)
private val dateFormat = DateTimeFormatter.ofPattern("EEE dd.MM.yyyy", Locale.ENGLISH)

fun statusLine(now: LocalDateTime, batteryPercent: Int?): String {
    val battery = if (batteryPercent == null) "bat ?" else "bat $batteryPercent%"
    return "${now.format(timeFormat)}  ${now.format(dateFormat)}  $battery"
}
