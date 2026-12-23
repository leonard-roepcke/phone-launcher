package io.github.leonardroepcke.launcher.core

const val otherCategory = "other"
const val topLevel = ""
const val mainFolder = "main"
const val maxFolderName = 20

val builtInFolders: Set<String> = setOf("games", "work", "social", "media", "web", "travel", "news", "tools")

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

fun parentOf(path: String): String = path.substringBeforeLast('/', topLevel)

fun leafOf(path: String): String = path.substringAfterLast('/')

fun heirOf(path: String): String = parentOf(path).ifEmpty { mainFolder }

fun childPath(parent: String, name: String): String = if (parent == topLevel) name else "$parent/$name"

fun isInside(path: String, folder: String): Boolean =
    folder == topLevel || path == folder || path.startsWith("$folder/")

fun folderLabel(path: String): String = if (path == topLevel) "~/" else "$path/"

fun folderOf(config: Config, app: App): String {
    val placed = config.placement[app.key] ?: app.category
    return if (placed in config.folders) placed else mainFolder
}

fun sortedFolders(config: Config): List<String> = config.folders.sortedBy { it.replace('/', '\u0000') }

fun subfoldersOf(config: Config, parent: String): List<String> {
    val children = sortedFolders(config).filter { parentOf(it) == parent }
    return if (parent == topLevel) children + mainFolder else children
}

fun filledSubfolders(config: Config, apps: List<App>, parent: String): List<String> {
    val used = apps.map { folderOf(config, it) }.toSet()
    return subfoldersOf(config, parent).filter { folder -> used.any { isInside(it, folder) } }
}

fun appsIn(config: Config, apps: List<App>, folder: String): List<App> =
    sortedByName(apps.filter { folderOf(config, it) == folder })

fun isFreeFolderName(config: Config, parent: String, name: String): Boolean =
    name.length <= maxFolderName &&
        Regex("[\\p{L}\\p{N}_-]+").matches(name) &&
        name != mainFolder &&
        childPath(parent, name) !in config.folders

fun addFolder(config: Config, path: String): Config = config.copy(folders = config.folders + path)

fun placeApps(config: Config, apps: List<App>, folder: String): Config =
    config.copy(placement = config.placement + apps.associate { it.key to folder })

fun moveFolder(config: Config, apps: List<App>, source: String, target: String): Config =
    remapFolders(config, apps) { if (isInside(it, source)) target + it.removePrefix(source) else it }

fun removeFolder(config: Config, apps: List<App>, path: String): Config {
    val parent = parentOf(path)
    return remapFolders(config, apps) { folder ->
        when {
            folder == path -> heirOf(path)
            isInside(folder, path) -> childPath(parent, folder.removePrefix("$path/"))
            else -> folder
        }
    }
}

private fun remapFolders(config: Config, apps: List<App>, rename: (String) -> String): Config {
    val affected = apps
        .map { it.key to folderOf(config, it) }
        .filter { (_, folder) -> rename(folder) != folder }
        .associate { (key, folder) -> key to rename(folder) }
    return config.copy(
        folders = config.folders.map(rename).toSet() - mainFolder,
        placement = config.placement.mapValues { rename(it.value) } + affected,
    )
}
