package io.github.leonardroepcke.launcher.core

data class Category(val name: String, val top: List<App>, val all: List<App>)

const val otherCategory = "other"
const val topAppCount = 5

val builtInCategories: List<String> =
    listOf("games", "work", "social", "media", "web", "travel", "news", "tools", otherCategory)

private val packageKeywords = listOf(
    "social" to listOf("whatsapp", "telegram", "securesms", "signal", "discord", "instagram", "snapchat", "messag", "reddit", "threema", ".mms"),
    "media" to listOf("youtube", "spotify", "music", "video", "gallery", "photo", "netflix", "podcast", "camera", "twitch"),
    "travel" to listOf("maps", "navigat", "bahn", "transit", "uber", "komoot"),
    "work" to listOf("calendar", ".gm", "mail", "docs", "office", "outlook", "teams", "slack", "notion", "obsidian", "github", "moodle", "keep", "notepad", "claude", "chatgpt"),
    "web" to listOf("browser", "chrome", "firefox", "fennec", "duckduckgo"),
    "news" to listOf("news", "tagesschau"),
    "tools" to listOf("settings", "clock", "calculator", "files", "contacts", "dialer", "weather", "soundrecorder", "vending", "compass"),
)

fun guessCategory(systemCategory: String?, packageName: String): String {
    if (systemCategory != null) return systemCategory
    val searched = packageName.lowercase()
    return packageKeywords.firstOrNull { (_, keywords) -> keywords.any { it in searched } }?.first ?: otherCategory
}

fun categoryOf(config: Config, app: App): String = folderOf(config, app) ?: app.category

fun categoriesOf(apps: List<App>, config: Config): List<Category> {
    val groups = sortedByName(apps).groupBy { categoryOf(config, it) }
    val ownFolders = (groups.keys - builtInCategories.toSet()).sorted()
    return (ownFolders + builtInCategories).mapNotNull { name ->
        groups[name]?.let { Category(name, topApps(it, config), it) }
    }
}

fun topApps(apps: List<App>, config: Config): List<App> {
    val ranked = apps.sortedWith(compareBy({ -launchesOf(config, it) }, { isHidden(config, it) }, { it.name }))
    return sortedByName(ranked.take(topAppCount))
}

fun launchesOf(config: Config, app: App): Int = config.launches[app.key] ?: 0

fun countLaunch(config: Config, app: App): Config =
    config.copy(launches = config.launches + (app.key to launchesOf(config, app) + 1))

fun dockApps(config: Config, apps: List<App>): List<App> =
    pinnedApps(config, apps).ifEmpty { topApps(apps.filter { launchesOf(config, it) > 0 }, config) }
