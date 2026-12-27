package io.github.leonardroepcke.launcher.core

const val maxSuggestions = 6

val letterRows: List<String> = listOf("qwertzuiop", "asdfghjklä", "yxcvbnmöü-")

private val folderIdeas: List<String> =
    builtInFolders.toList() + listOf("finance", "health", "shopping", "study", "sport", "photos", "system")

fun namingTitle(menu: Menu.Naming): String {
    val verb = if (menu.renamed == null) "new dir" else "rename ${leafOf(menu.renamed)}"
    return "$verb: ${childPath(menu.parent, menu.text)}█"
}

fun nameSuggestions(menu: Menu.Naming, config: Config): List<Choice> =
    folderIdeas.filter { isFreeFolderName(config, menu.parent, it) }
        .take(maxSuggestions)
        .map { Choice(it, namedStep(menu, it)) }

fun confirmNameStep(menu: Menu.Naming, config: Config): Step? =
    if (isFreeFolderName(config, menu.parent, menu.text)) namedStep(menu, menu.text) else null

fun letterStep(menu: Menu.Naming, letter: Char): Step =
    Step.Go(menu.copy(text = (menu.text + letter).take(maxFolderName)))

fun eraseStep(menu: Menu.Naming): Step = Step.Go(menu.copy(text = menu.text.dropLast(1)))

private fun namedStep(menu: Menu.Naming, name: String): Step {
    val path = childPath(menu.parent, name)
    val command = if (menu.renamed == null) Command.MakeFolder(path, menu.carried) else Command.MoveFolder(menu.renamed, path)
    return Step.Run(command, next = menu.origin?.let(::afterFiling) ?: actionsMenu)
}
