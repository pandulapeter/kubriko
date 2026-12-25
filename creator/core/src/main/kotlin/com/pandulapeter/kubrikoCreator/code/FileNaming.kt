/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.code

import com.pandulapeter.kubrikoCreator.actors.KotlinIdentifiers
import com.pandulapeter.kubrikoCreator.actors.KotlinScanner.Companion.isIdentifierPart
import com.pandulapeter.kubrikoCreator.actors.KotlinScanner.Companion.isIdentifierStart
import com.pandulapeter.kubrikoCreator.actors.NameProblem
import com.pandulapeter.kubrikoCreator.project.ResourceGroup
import com.pandulapeter.kubrikoCreator.project.ResourceScanner
import com.pandulapeter.kubrikoCreator.screenplay.DocumentNaming

/**
 * How the Kotlin files and the others without a list of their own that Kubriko Creator makes or renames are named, by their
 * paths from the project's root. The user names theirs as they like outside it.
 */
public object FileNaming {
    private const val KOTLIN_EXTENSION = ".kt"

    /**
     * Why no file may be put at [path], with the arguments of the message, or null if one may: its name and folders are
     * ones a document's could be (a name may start with a dot too, as `.gitignore`), and it would be listed among the
     * Kotlin files or the others, since what has a list of its own is made there.
     *
     * @param existingFolder The folder of [path] that is there already, whatever it is called, or an empty string for none.
     */
    public fun validate(path: String, existingFolder: String = ""): Pair<NameProblem, List<String>>? {
        if (path.length > DocumentNaming.MAXIMUM_LENGTH) return NameProblem.FILE_PATH_TOO_LONG to listOf(DocumentNaming.MAXIMUM_LENGTH.toString())
        val added = if (existingFolder.isEmpty()) path else path.removePrefix("$existingFolder/")
        if (added.startsWith('/') || added.substringAfterLast('/') == KOTLIN_EXTENSION) return NameProblem.PATH_PART_EMPTY to emptyList()
        val problem = DocumentNaming.partsProblemOf(pathOf(folderOf(added), added.substringAfterLast('/').removePrefix(".")))
            ?: NameProblem.FILE_OF_A_LIST.takeIf { ResourceScanner.classify(path).let { it != ResourceGroup.KOTLIN && it != ResourceGroup.OTHER } }
        return problem?.let { it to emptyList() }
    }

    /**
     * Why no new file may be made at [path] ([validate]), which also has to be one the code editor opens, as the file is
     * empty at first.
     */
    public fun validateNew(path: String, existingFolder: String = ""): Pair<NameProblem, List<String>>? =
        validate(path, existingFolder) ?: if (CodeLanguage.of(path) == null) NameProblem.FILE_NOT_TEXT to emptyList() else null

    /**
     * Why a new Kotlin file can't be called [name], which may put it in folders below the one it is made in, by those folders,
     * or null if it can.
     */
    public fun kotlinFolderProblemOf(name: String): NameProblem? =
        if (foldersIn(name).all { folder -> folder.isEmpty() || (folder.first().isIdentifierStart() && folder.all { it.isIdentifierPart() }) }) null else NameProblem.KOTLIN_FOLDER

    /**
     * The path of the file called [name] in [folder] (an empty string for the project's root).
     */
    public fun pathOf(folder: String, name: String): String = if (folder.isEmpty()) name else "$folder/$name"

    /**
     * The path of the Kotlin file called [name] in [folder], with `.kt` added unless [name] already ends with it.
     */
    public fun kotlinPathOf(folder: String, name: String): String = pathOf(folder, if (name.endsWith(KOTLIN_EXTENSION)) name else name + KOTLIN_EXTENSION)

    /**
     * The path of the file at [path] once it is called [newName], staying in its folder, and a Kotlin file one.
     */
    public fun renamedPathOf(path: String, newName: String): String = folderOf(path).let { folder -> if (path.endsWith(KOTLIN_EXTENSION)) kotlinPathOf(folder, newName) else pathOf(folder, newName) }

    /**
     * What a new Kotlin file called [name] holds that is made in a folder of [packageName]: its package, that of the folders
     * in [name] too.
     */
    public fun kotlinTextOf(packageName: String, name: String): String {
        val segments = packageName.split('.').filter { it.isNotEmpty() } + foldersIn(name)
        return if (segments.isEmpty()) "" else "package ${segments.joinToString(".") { if (it in KotlinIdentifiers.hardKeywords) "`$it`" else it }}\n\n"
    }

    private fun folderOf(path: String) = path.substringBeforeLast('/', "")

    private fun foldersIn(name: String) = name.split('/').dropLast(1)
}
