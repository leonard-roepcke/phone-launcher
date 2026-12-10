package io.github.leonardroepcke.launcher.core

data class Notice(val key: String, val app: String, val title: String, val text: String)

data class NowPlaying(val title: String, val artist: String, val playing: Boolean)

enum class MediaAction { Previous, Toggle, Next }

const val noticeAccessHint = "notifications off: type notifs"

private fun noticeBody(notice: Notice): String =
    listOf(notice.title, notice.text).filter { it.isNotBlank() }.joinToString(" - ")

fun noticeSummary(notices: List<Notice>, access: Boolean): String? {
    if (!access) return noticeAccessHint
    val latest = notices.firstOrNull() ?: return null
    return "[${notices.size}] ${latest.app}: ${noticeBody(latest)}"
}

fun noticeLines(notices: List<Notice>): List<String> =
    if (notices.isEmpty()) listOf("(no notifications)") else notices.map { "${it.app}: ${noticeBody(it)}" }

fun nowPlayingLine(nowPlaying: NowPlaying): String {
    val track = listOf(nowPlaying.artist, nowPlaying.title).filter { it.isNotBlank() }.joinToString(" - ")
    return "♪ ${track.ifEmpty { "unknown" }}"
}

fun pinnedApps(config: Config, apps: List<App>): List<App> {
    val byKey = apps.associateBy { it.key }
    return config.pinned.mapNotNull { byKey[it] }
}
