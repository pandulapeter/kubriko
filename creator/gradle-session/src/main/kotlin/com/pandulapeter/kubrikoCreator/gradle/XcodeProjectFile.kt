/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.gradle

import java.io.File
import java.io.IOException

/**
 * What Kubriko Creator reads of an Xcode project, from its files, which tell it at once and on every computer.
 *
 * @param directory The project (`iosApp.xcodeproj`), which is a folder.
 */
internal class XcodeProjectFile(val directory: File) {
    private val text = readOrNull(File(directory, "project.pbxproj")).orEmpty()

    /**
     * The path of the Gradle module whose [taskName] a script of the project runs, [ANY_MODULE] if it names none, which runs
     * that of every module that has it, or null if no script runs it.
     */
    fun modulePathOf(taskName: String): String? {
        // Xcode keeps a script in one line, with its line breaks written as \n.
        val named = Regex("""(?:\\[nt]|[\s"'])((?:[\w.-]*:)*)${Regex.escape(taskName)}""").find(text)?.groupValues?.get(1) ?: return null
        return if (named.isEmpty()) ANY_MODULE else ":" + named.trim(':')
    }

    /**
     * The schemes starting an app (not those of its extensions, such as a widget's, which name the app as their host), in the order of their names: those shared with everyone, then this computer's, and if there
     * is none, the app targets, since Xcode makes a scheme of each target's name for a project without any.
     */
    val appSchemes: List<String>
        get() = (listOf(File(directory, "xcshareddata")) + File(directory, "xcuserdata").listFiles().orEmpty().sorted())
            .flatMap { File(it, "xcschemes").listFiles().orEmpty().sorted() }
            .filter { it.extension == "xcscheme" && readOrNull(it)?.let(::startsApp) == true }
            .map { it.nameWithoutExtension }
            .distinct()
            .ifEmpty { appTargets }

    private fun startsApp(scheme: String) = launchAction.find(scheme)?.value?.contains(appProduct) == true && !scheme.contains(forExtension)

    private val appTargets
        get() = nativeTarget.findAll(text).map { it.value }.filter { APP_PRODUCT_TYPE in it }.mapNotNull { targetName.find(it)?.groupValues?.get(1) }.sorted().toList()

    companion object {
        /**
         * What [modulePathOf] answers for a task named without a module.
         */
        const val ANY_MODULE = ""
        private const val APP_PRODUCT_TYPE = "\"com.apple.product-type.application\""
        private val launchAction = Regex("""<LaunchAction\b.*?</LaunchAction>""", RegexOption.DOT_MATCHES_ALL)
        private val forExtension = Regex("""wasCreatedForAppExtension\s*=\s*"YES"""")
        private val appProduct = Regex("""BuildableName\s*=\s*"[^"]*\.app"""")
        private val nativeTarget = Regex("""isa = PBXNativeTarget;.*?\n\s*\};""", RegexOption.DOT_MATCHES_ALL)
        private val targetName = Regex("""\sname = "?([^";]+)"?;""")

        /**
         * The Xcode projects that may be built around the framework of the module in [module] of the Gradle project in [root]:
         * those in its folder or a folder of that, then those in the `iosApp` folder beside it or in the root.
         */
        fun near(module: File, root: File): List<XcodeProjectFile> {
            // What is beside the root isn't the project's.
            val beside = if (module == root) emptyList() else listOf(File(module.parentFile, FOLDER), File(root, FOLDER))
            val folders = listOf(module) + foldersIn(module) + beside
            return folders.distinct().flatMap(::foldersIn).filter { it.extension == "xcodeproj" }.map(::XcodeProjectFile)
        }

        private fun foldersIn(folder: File) = folder.listFiles { file -> file.isDirectory && !file.name.startsWith('.') }.orEmpty().sorted()

        private fun readOrNull(file: File) = try {
            file.readText()
        } catch (_: IOException) {
            null
        }

        private const val FOLDER = "iosApp"
    }
}
