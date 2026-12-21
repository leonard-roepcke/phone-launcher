package io.github.leonardroepcke.launcher.core

data class Config(
    val folders: Set<String> = emptySet(),
    val shown: Set<String> = emptySet(),
    val placement: Map<String, String> = emptyMap(),
    val pinned: List<String> = emptyList(),
    val theme: String = defaultThemeName,
    val aliases: Map<String, String> = emptyMap(),
    val launches: Map<String, Int> = emptyMap(),
)

private const val separator = "\t"
private const val themeRow = "theme-v2"

fun encodeConfig(config: Config): String {
    val folders = config.folders.sorted().map { "folder$separator$it" }
    val shown = config.shown.sorted().map { "shown$separator$it" }
    val placement = config.placement.toSortedMap().map { (key, folder) -> "place$separator$key$separator$folder" }
    val pinned = config.pinned.map { "pin$separator$it" }
    val theme = listOf("$themeRow$separator${config.theme}")
    val aliases = config.aliases.toSortedMap().map { (name, value) -> "alias$separator$name$separator$value" }
    val launches = config.launches.toSortedMap().map { (key, count) -> "launches$separator$key$separator$count" }
    return (folders + shown + placement + pinned + theme + aliases + launches).joinToString("\n")
}

fun decodeConfig(text: String): Config {
    val rows = text.lines().map { it.split(separator) }
    val folders = rows.filter { it.size == 2 && it[0] == "folder" }.map { it[1] }.toSet()
    val shown = rows.filter { it.size == 2 && it[0] == "shown" }.map { it[1] }.toSet()
    val placement = rows.filter { it.size == 3 && it[0] == "place" && it[2] in folders }.associate { it[1] to it[2] }
    val pinned = rows.filter { it.size == 2 && it[0] == "pin" }.map { it[1] }.distinct()
    val theme = rows.lastOrNull { it.size == 2 && it[0] == themeRow }?.get(1) ?: defaultThemeName
    val aliases = rows.filter { it.size == 3 && it[0] == "alias" }.associate { it[1] to it[2] }
    val launches = rows.filter { it.size == 3 && it[0] == "launches" }
        .mapNotNull { row -> row[2].toIntOrNull()?.let { row[1] to it } }
        .toMap()
    return Config(folders, shown, placement, pinned, theme = theme, aliases = aliases, launches = launches)
}

enum class Visibility { Visible, Hidden }

fun isHidden(config: Config, app: App): Boolean = app.key !in config.shown

fun visibilityOf(config: Config, app: App): Visibility = if (isHidden(config, app)) Visibility.Hidden else Visibility.Visible

fun folderOf(config: Config, app: App): String? = config.placement[app.key]

fun isValidFolderName(name: String): Boolean = Regex("[\\p{L}\\p{N}_-]+").matches(name)

data class FolderRef(val name: String?)

private val rootNames = setOf("~", "/", "..", "~/")

fun resolveFolder(target: String, config: Config, cwd: String?): FolderRef? {
    val trimmed = target.lowercase().removeSuffix("/").removePrefix("~/")
    return when {
        target == "." || target == "./" -> FolderRef(cwd)
        target in rootNames -> FolderRef(null)
        trimmed in config.folders -> FolderRef(trimmed)
        else -> null
    }
}
