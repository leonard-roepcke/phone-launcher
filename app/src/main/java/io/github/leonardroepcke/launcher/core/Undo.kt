package io.github.leonardroepcke.launcher.core

const val maxUndo = 200

data class Layout(
    val folders: Set<String>,
    val placement: Map<String, String>,
    val pinned: List<String>,
    val sorted: Set<String>,
)

fun layoutOf(config: Config): Layout = Layout(config.folders, config.placement, config.pinned, config.sorted)

fun withLayout(config: Config, layout: Layout): Config = config.copy(
    folders = layout.folders,
    placement = layout.placement,
    pinned = layout.pinned,
    sorted = layout.sorted,
)

fun remembered(undo: List<Layout>, before: Config, after: Config): List<Layout> =
    if (layoutOf(before) == layoutOf(after)) undo else (undo + layoutOf(before)).takeLast(maxUndo)
