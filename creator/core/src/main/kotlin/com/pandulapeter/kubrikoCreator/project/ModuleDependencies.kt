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

/**
 * What the Gradle modules of the project in [rootDirectory] hand on to each other, read from their build files rather than asked
 * from Gradle, since it is needed after every change. A module is its folder, relative to the root and empty for the root
 * project. What a build file says in any other way (a convention plugin that adds dependencies, a module whose folder isn't
 * where its Gradle path says) isn't found.
 *
 * @param read Reads a build file, or returns null for one that is to be taken for having no dependencies.
 */
internal class ModuleDependencies(
    private val rootDirectory: File,
    private val read: (File) -> String? = { it.readText() },
) {

    /**
     * The modules the code of [module] in [sourceSet] can use, itself first: those it depends on, and those they hand on.
     */
    fun modulesOf(module: String, sourceSet: String): List<String> = listOf(module) + handedOnTo(module, sourceSet, ANY_CONFIGURATION).map { it.module }

    /**
     * Whether the code of [module] in [sourceSet] can use a library with one of [accessors], when it runs too, because a module
     * it depends on hands it on.
     */
    fun isHandedOn(module: String, sourceSet: String, accessors: Collection<String>): Boolean =
        handedOnTo(module, sourceSet, RUNTIME_CONFIGURATIONS).any { source -> source.lines.any { line -> accessors.any { line == "api($it)" } } }

    /**
     * The modules that [module] depends on in [sourceSet] through one of [configurations], and those that they hand on (`api`) in turn.
     */
    private fun handedOnTo(module: String, sourceSet: String, configurations: Set<String>): List<ModuleBuild> {
        val found = LinkedHashMap<String, ModuleBuild>()
        val unread = ArrayDeque(buildOf(module, sourceSet)?.dependencies(configurations).orEmpty())
        while (unread.isNotEmpty()) {
            val next = unread.removeFirst()
            if (next == module || next in found) continue
            val build = buildOf(next, sourceSet) ?: continue
            found[next] = build
            unread += build.dependencies(HANDED_ON)
        }
        return found.values.toList()
    }

    private fun buildOf(module: String, sourceSet: String): ModuleBuild? {
        val text = File(File(rootDirectory, module), KubrikoBuildFiles.BUILD_FILE).takeIf { it.isFile }?.let(read)?.withUnixLineBreaks() ?: return null
        val lines = text.lines()
        val blocks = setOf(KubrikoBuildFiles.COMMON_SOURCE_SET, sourceSet).mapNotNull { BuildScript.dependenciesOf(lines, it) }
            .ifEmpty { listOfNotNull(BuildScript.dependenciesOf(lines, BuildScript.MAIN_SOURCE_SET)) }
        return ModuleBuild(module, blocks.flatMap { lines.subList(it.first, it.last + 1) }.map { it.substringBefore("//").trim() })
    }

    private fun ModuleBuild.dependencies(configurations: Set<String>): List<String> = lines.mapNotNull { line ->
        val match = moduleDependency.matchEntire(line)?.takeIf { it.groupValues[1] in configurations } ?: return@mapNotNull null
        val (_, path, accessor) = match.destructured
        if (path.isNotEmpty()) path.trim(':').replace(':', '/') else folderOf(accessor.split('.').filter { it.isNotEmpty() })
    }

    /**
     * The folder of the module whose type-safe accessor is `projects.` with [segments], which Gradle makes of the folders' names
     * in camel case.
     */
    private fun folderOf(segments: List<String>): String? = segments.fold("" as String?) { folder, segment ->
        folder ?: return null
        val name = File(rootDirectory, folder).listFiles { file -> file.isDirectory && !file.name.startsWith(".") }?.map { it.name }?.sorted()?.firstOrNull { accessorNameOf(it) == segment } ?: return null
        if (folder.isEmpty()) name else "$folder/$name"
    }

    private fun accessorNameOf(name: String) = name.split('-', '_', '.').filter { it.isNotEmpty() }
        .mapIndexed { index, word -> if (index == 0) word.replaceFirstChar(Char::lowercase) else word.replaceFirstChar(Char::uppercase) }.joinToString("")

    /**
     * The [lines] of [module]'s build file that add to its main code.
     */
    private class ModuleBuild(val module: String, val lines: List<String>)

    private companion object {
        val HANDED_ON = setOf("api")
        val RUNTIME_CONFIGURATIONS = HANDED_ON + "implementation"
        val ANY_CONFIGURATION = RUNTIME_CONFIGURATIONS + "compileOnly"

        /**
         * A line that does nothing but depend on another module, by its path or its accessor.
         */
        val moduleDependency = Regex("""(api|implementation|compileOnly)\((?:project\(\s*"([^"]+)"\s*\)|projects((?:\.\w+)+))\)""")
    }
}
