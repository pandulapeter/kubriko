/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.session

import com.pandulapeter.kubrikoCreator.foundation.settingsDirectory
import com.pandulapeter.kubrikoCreator.foundation.writeBytesAtomically
import com.pandulapeter.kubrikoCreator.gradle.CompilationMode
import java.io.File
import java.security.MessageDigest

/**
 * The Gradle init script that adds Kubriko Creator's tasks to a project's build, copied out of the app's resources, since
 * Gradle only accepts init scripts as files. Its path and the classpath file's stay the same between builds and launches
 * of Kubriko Creator, because Gradle reuses a project's configuration cache only for the same init scripts and
 * properties.
 */
public object SessionInitScript {

    /**
     * The script's task that writes the project's classpath ([ProjectClasspath]).
     */
    public const val CLASSPATH_TASK_NAME: String = "kubrikoCreatorClasspath"

    /**
     * The script's task that compiles one generated file next to the module's code, so that Kotlin's compile daemon is
     * running and warm before the first change.
     */
    public const val WARM_UP_TASK_NAME: String = "kubrikoCreatorWarmUp"
    private const val RESOURCE_NAME = "kubriko-creator-session.init.gradle.kts"
    private const val PLAY_DIRECTORY_PREFIX = "play-"

    private val directory get() = File(settingsDirectory(), "session")

    /**
     * The script, named after its content, so that every version of Kubriko Creator has its own.
     */
    public val file: File by lazy {
        val content = SessionInitScript::class.java.classLoader.getResourceAsStream(RESOURCE_NAME)?.use { it.readBytes() }
            ?: error("$RESOURCE_NAME is missing from the app's resources.")
        File(directory, "session-${hashOf(content)}.init.gradle.kts").apply {
            if (!isFile || !readBytes().contentEquals(content)) writeBytesAtomically(content)
        }
    }

    /**
     * Where the classpath task writes the classpath of the project in [rootDirectory].
     */
    public fun classpathFileOf(rootDirectory: File): File = File(directory, "classpath-${hashOf(rootDirectory.absoluteFile.normalize().path.toByteArray())}.txt")
        .apply { parentFile.mkdirs() }

    /**
     * Where the classpath task writes the classpath of the project in [rootDirectory] for a build the AI asked for, which
     * keeps its path, like the others, so that Gradle reuses its configuration cache.
     */
    public fun buildClasspathFileOf(rootDirectory: File): File = File(directory, "build-classpath-${hashOf(rootDirectory.absoluteFile.normalize().path.toByteArray())}.txt")
        .apply { parentFile.mkdirs() }

    /**
     * Where the classpath task writes the classpath of the project in [rootDirectory] for a play session, which the Scene
     * editor's builds of it don't touch.
     */
    public fun playClasspathFileOf(rootDirectory: File): File = File(directory, "play-classpath-${hashOf(rootDirectory.absoluteFile.normalize().path.toByteArray())}.txt")
        .apply { parentFile.mkdirs() }

    /**
     * Where the classpath task writes how to start one of the project's own tools, for the project in [rootDirectory].
     */
    public fun toolClasspathFileOf(rootDirectory: File): File = File(directory, "tool-classpath-${hashOf(rootDirectory.absoluteFile.normalize().path.toByteArray())}.txt")
        .apply { parentFile.mkdirs() }

    /**
     * Where the classpath task writes the classpath of the project in [rootDirectory] for a build that brings the game
     * that plays up to date, which the Scene editor's builds, deleting theirs once read, don't touch.
     */
    public fun reloadClasspathFileOf(rootDirectory: File): File = File(directory, "reload-classpath-${hashOf(rootDirectory.absoluteFile.normalize().path.toByteArray())}.txt")
        .apply { parentFile.mkdirs() }

    /**
     * Where the games played from the project in [rootDirectory] keep their copies of its classes ([GameProcess]).
     */
    public fun playDirectoryOf(rootDirectory: File): File = File(directory, PLAY_DIRECTORY_PREFIX + hashOf(rootDirectory.absoluteFile.normalize().path.toByteArray()))

    /**
     * The folders of every project's games ([playDirectoryOf]) that exist.
     */
    public fun playDirectories(): List<File> = playDirectoriesIn(directory)

    internal fun playDirectoriesIn(directory: File): List<File> = directory.listFiles { file -> file.isDirectory && file.name.startsWith(PLAY_DIRECTORY_PREFIX) }.orEmpty().toList()

    private fun hashOf(content: ByteArray) = MessageDigest.getInstance("SHA-256").digest(content).take(8).joinToString("") { "%02x".format(it) }

    /**
     * The Kotlin property that makes common code compile incrementally ([com.pandulapeter.kubrikoCreator.gradle.IncrementalCompilationPolicy]).
     */
    public const val INCREMENTAL_COMMON_CODE_PROPERTY: String = "kotlin.internal.incremental.enableUnsafeOptimizationsForMultiplatform"

    /**
     * The arguments that run one of the script's tasks with Kubriko Creator's [properties], compiling as [mode] says.
     */
    public fun gradleArguments(properties: Map<String, String>, mode: CompilationMode): List<String> =
        listOf("--init-script", file.absolutePath) +
            (if (mode.isClean) listOf("--rerun-tasks") else emptyList()) +
            (properties + (INCREMENTAL_COMMON_CODE_PROPERTY to mode.isCommonCodeIncremental.toString())).map { (key, value) -> "-P$key=$value" }
}
