package io.github.leonardroepcke.launcher.core

data class Notice(val key: String, val app: String, val title: String, val text: String)

private fun noticeBody(notice: Notice): String =
    listOf(notice.title, notice.text).filter { it.isNotBlank() }.joinToString(" - ")

fun noticeLines(notices: List<Notice>): List<String> =
    if (notices.isEmpty()) listOf("(no notifications)") else notices.map { "${it.app}: ${noticeBody(it)}" }

fun pinnedApps(config: Config, apps: List<App>): List<App> {
    val byKey = apps.associateBy { it.key }
    return config.pinned.mapNotNull { byKey[it] }
}
