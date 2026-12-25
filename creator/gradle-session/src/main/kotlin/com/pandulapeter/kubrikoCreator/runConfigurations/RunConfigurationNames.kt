/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.runConfigurations

import com.pandulapeter.kubrikoCreator.gradle.EntryPoint
import com.pandulapeter.kubrikoCreator.gradle.EntryPointFinder
import java.io.File

/**
 * What the user calls the project's entry points in IntelliJ, which is what Kubriko Creator calls them too, so that the same thing
 * has one name in both.
 */
public object RunConfigurationNames {

    /**
     * The name of each of [entryPoints] the run configurations of the project in [rootDirectory] have one for, by its ID. The first
     * configuration starting an entry point names it, and no two get the same name. Reads the disk.
     */
    public fun read(rootDirectory: File, entryPoints: List<EntryPoint>): Map<String, String> = namesOf(entryPoints, RunConfigurationFiles(rootDirectory).read())

    internal fun namesOf(entryPoints: List<EntryPoint>, configurations: List<RunConfiguration>): Map<String, String> {
        val names = LinkedHashMap<String, String>()
        configurations.forEach { configuration ->
            val started = startedBy(configuration, entryPoints)
            if (started != null && started.id !in names && configuration.name !in names.values) names[started.id] = configuration.name
        }
        return names
    }

    private fun startedBy(configuration: RunConfiguration, entryPoints: List<EntryPoint>): EntryPoint? = when (configuration) {
        is RunConfiguration.Gradle -> entryPoints.firstOrNull { entryPoint -> taskNamesOf(entryPoint).any { entryPoint.taskPathOf(it) == configuration.taskPath } }
        // Which of an app's flavors IntelliJ installs isn't part of the configuration, so it names only an app without any.
        is RunConfiguration.Android -> entryPoints.filter { it.kind == EntryPoint.Kind.ANDROID && isModule(configuration.module, it.modulePath) }.singleOrNull()
        is RunConfiguration.Ios -> entryPoints.firstOrNull {
            it.kind == EntryPoint.Kind.IOS && it.variant == configuration.scheme && it.xcodeProject?.nameWithoutExtension == configuration.project
        }
    }

    /**
     * The tasks that start [entryPoint] the way Kubriko Creator does, none for an iOS app, which Gradle doesn't start.
     */
    private fun taskNamesOf(entryPoint: EntryPoint) = when (entryPoint.kind) {
        EntryPoint.Kind.DESKTOP -> listOf(EntryPointFinder.DESKTOP_TASK_NAME)
        EntryPoint.Kind.WEB -> listOf("wasmJsBrowserDevelopmentRun", "wasmJsBrowserRun")
        EntryPoint.Kind.ANDROID -> listOf("install${entryPoint.variant.orEmpty().replaceFirstChar(Char::uppercaseChar)}Debug")
        EntryPoint.Kind.IOS -> emptyList()
    }

    /**
     * Whether IntelliJ calls the module at [modulePath] [name]: the project's name, then the path with dots, then for some the source set.
     */
    private fun isModule(name: String, modulePath: String): Boolean {
        val path = modulePath.replace(':', '.').trimEnd('.')
        val module = SOURCE_SETS.firstNotNullOfOrNull { suffix -> name.removeSuffix(suffix).takeIf { it != name } } ?: name
        return if (path.isEmpty()) '.' !in module else module.endsWith(path) && module.length > path.length
    }

    private val SOURCE_SETS = listOf(".main", ".androidMain")
}
