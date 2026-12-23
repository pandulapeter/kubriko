/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.project

import java.io.File
import java.io.IOException

/**
 * How every walk through a project's files goes, and what it leaves out.
 */
public object ProjectTree {

    /**
     * The folders build tools and version control keep their own files in.
     */
    internal val ignoredDirectoryNames = setOf("build", ".gradle", ".git", ".idea", ".kotlin", "kotlin-js-store", "node_modules")

    /**
     * The folders IDEs and native builds keep their own files in, which a package or a resource folder may be called too.
     */
    private val toolDirectoryNames = setOf("out", ".fleet", ".vscode", ".cxx", "Pods", "DerivedData")

    /**
     * Every file and folder under [root], top down. Build, tool, and version control folders ([ignoredDirectoryNames] and
     * the IDEs' and native builds' own) are skipped outside source folders only, so a source package or a resource
     * folder may have any name.
     *
     * @param skipped The names of more folders to skip, inside source folders too.
     * @param hiddenDirectory A folder, relative to [root], to skip.
     * @param onUnlistable Called with why a folder still there can't be listed, whose files are left out otherwise.
     */
    public fun walk(
        root: File,
        skipped: Set<String> = emptySet(),
        hiddenDirectory: String? = null,
        onUnlistable: (IOException) -> Unit = {},
    ): Sequence<File> = root.walkTopDown().onFail { directory, exception -> if (directory.exists()) onUnlistable(exception) }.onEnter { directory ->
        directory == root || (
            directory.name !in skipped &&
                (hiddenDirectory == null || directory.relativeTo(root).invariantSeparatorsPath != hiddenDirectory) &&
                (isWithinSources(root, directory) || !isIgnored(directory))
            )
    }

    /**
     * Every file and folder under [folder], a folder inside a source folder (a `composeResources` folder's), top down,
     * skipping nothing, as [walk] skips nothing inside source folders: a resource folder may be called `build` too.
     */
    public fun walkWithinSources(folder: File): Sequence<File> = folder.walkTopDown()

    /**
     * Every file and folder under [folder], one of Kubriko Creator's own, top down, or nothing but it when it is missing.
     *
     * @throws IOException While walking, if a folder still there can't be listed: taken for an empty one, what is in it
     *   would count as deleted.
     */
    internal fun walkListable(folder: File): Sequence<File> = folder.walkTopDown().onFail { directory, exception -> if (directory.exists()) throw exception }

    /**
     * The files directly in [folder], one of Kubriko Creator's own, or none when it is missing.
     *
     * @throws IOException If it is there, but can't be listed ([walkListable]).
     */
    internal fun filesIn(folder: File): List<File> {
        val files = folder.listFiles() ?: if (folder.isDirectory) throw IOException("${folder.path} can't be listed.") else return emptyList()
        return files.filter { it.isFile }
    }

    /**
     * Whether [file] is inside the `src` folder of one of [root]'s modules, at any depth.
     */
    internal fun isWithinSources(root: File, file: File) = "src" in file.relativeTo(root).invariantSeparatorsPath.split('/').dropLast(1)

    /**
     * Whether a folder called [name] is left out of the walk outside source folders.
     */
    public fun isLeftOut(name: String): Boolean = name in ignoredDirectoryNames || name in toolDirectoryNames

    /**
     * Whether [walk] never reaches a file in [folders], those from the project's root down to it, however their names are
     * capitalized.
     */
    public fun leavesOut(folders: List<String>): Boolean =
        folders.takeWhile { it != "src" }.any { folder -> (ignoredDirectoryNames + toolDirectoryNames).any { it.equals(folder, ignoreCase = true) } }

    private fun isIgnored(directory: File) = isLeftOut(directory.name)
}
