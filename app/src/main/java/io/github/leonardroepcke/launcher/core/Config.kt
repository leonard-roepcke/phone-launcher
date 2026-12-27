package io.github.leonardroepcke.launcher.core

data class Config(
    val folders: Set<String> = builtInFolders,
    val placement: Map<String, String> = emptyMap(),
    val pinned: List<String> = emptyList(),
    val theme: String = defaultThemeName,
    val launches: Map<String, Int> = emptyMap(),
    val sorted: Set<String> = emptySet(),
)

private const val separator = "\t"
private const val themeRow = "theme-v2"
private const val nestedFoldersRow = "folders-v2"

fun encodeConfig(config: Config): String {
    val folders = config.folders.sorted().map { "folder$separator$it" }
    val placement = config.placement.toSortedMap().map { (key, folder) -> "place$separator$key$separator$folder" }
    val pinned = config.pinned.map { "pin$separator$it" }
    val theme = listOf("$themeRow$separator${config.theme}")
    val launches = config.launches.toSortedMap().map { (key, count) -> "launches$separator$key$separator$count" }
    val sorted = config.sorted.sorted().map { "sorted$separator$it" }
    return (listOf(nestedFoldersRow) + folders + placement + pinned + theme + launches + sorted).joinToString("\n")
}

fun decodeConfig(text: String): Config {
    val rows = text.lines().map { it.split(separator) }
    val stored = rows.filter { it.size == 2 && it[0] == "folder" }.map { it[1] }.toSet() - mainFolder
    val folders = if (rows.any { it[0] == nestedFoldersRow }) stored else stored + builtInFolders
    val placement = rows.filter { it.size == 3 && it[0] == "place" && (it[2] in folders || it[2] == mainFolder) }.associate { it[1] to it[2] }
    val pinned = rows.filter { it.size == 2 && it[0] == "pin" }.map { it[1] }.distinct()
    val theme = rows.lastOrNull { it.size == 2 && it[0] == themeRow }?.get(1) ?: defaultThemeName
    val launches = rows.filter { it.size == 3 && it[0] == "launches" }
        .mapNotNull { row -> row[2].toIntOrNull()?.let { row[1] to it } }
        .toMap()
    val sorted = rows.filter { it.size == 2 && it[0] == "sorted" }.map { it[1] }.toSet()
    return Config(folders, placement, pinned, theme, launches, sorted)
}
