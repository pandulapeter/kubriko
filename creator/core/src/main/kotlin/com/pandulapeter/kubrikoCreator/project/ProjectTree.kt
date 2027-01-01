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
import java.nio.file.FileSystemLoopException
import java.nio.file.FileVisitOption
import java.nio.file.FileVisitResult
import java.nio.file.Files
import java.nio.file.LinkOption
import java.nio.file.NoSuchFileException
import java.nio.file.Path
import java.nio.file.SimpleFileVisitor
import java.nio.file.attribute.BasicFileAttributes

/**
 * How every walk through a project's files goes, and what it leaves out.
 */
public object ProjectTree {

    /**
     * The folders build tools and version control keep their own files in.
     */
    internal val ignoredDirectoryNames = setOf("build", ".gradle", ".git", ".idea", ".kotlin", "kotlin-js-store", "node_modules")

    /**
     * The folders IDEs, native builds, and coding agents (whole checkouts of other branches, in `.claude/worktrees`) keep their
     * own files in, which a package or a resource folder may be called too.
     */
    private val toolDirectoryNames = setOf("out", ".fleet", ".vscode", ".cxx", "Pods", "DerivedData", "xcuserdata", "worktrees")

    /**
     * The files the systems' file managers leave behind in the folders they show.
     */
    private val systemFileNames = setOf(".DS_Store", "Thumbs.db", "desktop.ini")

    /**
     * Whether a file called [name] is one a system leaves behind by itself, which nothing of a project counts.
     */
    public fun isSystemFile(name: String): Boolean = name in systemFileNames

    /**
     * Deletes [folder], with the folders in it, unless it holds a file: what every deleted folder of a project's goes through.
     * What a system left behind in it ([isSystemFile]) goes with it. Blocks.
     *
     * @return Whether it was there and is gone.
     */
    public fun deleteIfEmpty(folder: File): Boolean =
        folder.isDirectory && folder.walkTopDown().none { it.isFile && !isSystemFile(it.name) } && folder.deleteRecursively()

    /**
     * Every file and folder under [root], top down. Build, tool, and version control folders ([ignoredDirectoryNames] and
     * the IDEs' and native builds' own) are skipped outside source folders only, so a source package or a resource
     * folder may have any name.
     *
     * @param skipped The names of more folders to skip, inside source folders too.
     * @param hiddenDirectory A folder, relative to [root], to skip.
     */
    public fun walk(root: File, skipped: Set<String> = emptySet(), hiddenDirectory: String? = null): Sequence<File> = root.walkTopDown().onEnter { directory ->
        directory == root || (
            directory.name !in skipped &&
                (hiddenDirectory == null || directory.relativeTo(root).invariantSeparatorsPath != hiddenDirectory) &&
                (isWithinSources(root, directory) || !isIgnored(directory))
            )
    }

    /**
     * Calls [onFile] with each file [walk] reaches under [root] by its path from it, with the stamp the walk itself read: one
     * look at the disk a file rather than several, for the walks through a whole project made every second or every AI turn.
     * A link that leads back to a folder it is in isn't followed.
     *
     * @param onUnread Called with the path of each folder that can't be listed, and of what is in one that can be listed but
     *   not searched, which may be a file or a folder, and why. They are left out otherwise.
     * @param onVanished Called with the path of each file or folder that was listed but gone once it was reached: deleted, or
     *   renamed.
     */
    internal fun walkWithStamps(
        root: File,
        hiddenDirectory: String? = null,
        onUnread: (path: String, exception: IOException) -> Unit = { _, _ -> },
        onVanished: (path: String) -> Unit = {},
        onFile: (path: String, stamp: FileStamp) -> Unit,
    ) {
        Files.walkFileTree(root.toPath(), setOf(FileVisitOption.FOLLOW_LINKS), Int.MAX_VALUE, StampVisitor(root.toPath(), hiddenDirectory, onUnread, onVanished, onFile))
    }

    private class StampVisitor(
        private val root: Path,
        private val hiddenDirectory: String?,
        private val onUnread: (path: String, exception: IOException) -> Unit,
        private val onVanished: (path: String) -> Unit,
        private val onFile: (path: String, stamp: FileStamp) -> Unit,
    ) : SimpleFileVisitor<Path>() {

        /**
         * The path of the folder walked now from the root, ending in a slash but at the root, and how many source folders it
         * is in, itself included.
         */
        private var prefix = ""
        private var sourceDepth = 0

        override fun preVisitDirectory(directory: Path, attributes: BasicFileAttributes): FileVisitResult {
            if (directory == root) return FileVisitResult.CONTINUE
            if (isSkipped(directory)) return FileVisitResult.SKIP_SUBTREE
            val name = directory.fileName.toString()
            prefix = "$prefix$name/"
            if (name == "src") sourceDepth++
            return FileVisitResult.CONTINUE
        }

        override fun visitFile(file: Path, attributes: BasicFileAttributes): FileVisitResult {
            if (attributes.isRegularFile) onFile(prefix + file.fileName, FileStamp(attributes.size(), attributes.lastModifiedTime().toMillis()))
            return FileVisitResult.CONTINUE
        }

        override fun visitFileFailed(file: Path, exception: IOException): FileVisitResult {
            if (exception is FileSystemLoopException || (file != root && isSkipped(file))) return FileVisitResult.CONTINUE
            val path = if (file == root) "" else prefix + file.fileName
            when {
                exception !is NoSuchFileException -> onUnread(path, exception)
                // A link to a missing file is there itself.
                !Files.exists(file, LinkOption.NOFOLLOW_LINKS) -> onVanished(path)
            }
            return FileVisitResult.CONTINUE
        }

        override fun postVisitDirectory(directory: Path, exception: IOException?): FileVisitResult {
            if (exception != null) prefix.removeSuffix("/").let { path -> if (Files.isDirectory(directory)) onUnread(path, exception) else onVanished(path) }
            if (directory != root) {
                val name = directory.fileName.toString()
                prefix = prefix.dropLast(name.length + 1)
                if (name == "src") sourceDepth--
            }
            return FileVisitResult.CONTINUE
        }

        private fun isSkipped(directory: Path) = directory.fileName.toString().let { name -> (sourceDepth == 0 && isLeftOut(name)) || prefix + name == hiddenDirectory }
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
