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

import org.gradle.tooling.model.GradleProject

/**
 * Finds what a project's build can start, by the tasks its modules have and the Xcode projects beside them, so that a project
 * laid out by hand is read as it is. They are asked from Gradle in the background, since that configures every task of the build, and only builds need them.
 */
public object EntryPointFinder {
    /**
     * The task that builds a web entry point's page and everything it loads, which exists only in a module built to be run.
     */
    public const val WEB_TASK_NAME: String = "wasmJsBrowserDevelopmentExecutableDistribution"

    /**
     * The task that runs a desktop entry point.
     */
    internal const val DESKTOP_TASK_NAME: String = "run"

    /**
     * The task an Xcode project runs to build the framework of an iOS app.
     */
    private const val IOS_FRAMEWORK_TASK_NAME = "embedAndSignAppleFrameworkForXcode"

    /**
     * The task that installs an Android app's debug build, named after its product flavor if it has any.
     */
    private val androidTask = Regex("install(.*)Debug")

    /**
     * The project's entry points, in Gradle's order (depth first, children by name), which are none for a library. Reads the
     * Xcode projects, so it is used off the main thread.
     */
    public suspend fun entryPointsOf(connection: GradleProjectConnection): List<EntryPoint> = entryPointsIn(ModuleNode.from(connection.model(GradleProject::class.java)))

    internal fun entryPointsIn(root: ModuleNode): List<EntryPoint> {
        val found = root.withDescendants().flatMap(::entryPointsOf).toList() + iosAppsIn(root)
        val gameModules = gameModulesOf(found)
        return found.map { if (it.kind == EntryPoint.Kind.DESKTOP) it.copy(isTool = it.modulePath !in gameModules) else it }
    }

    private fun entryPointsOf(module: ModuleNode): List<EntryPoint> = buildList {
        if (DESKTOP_TASK_NAME in module.taskNames) add(EntryPoint(EntryPoint.Kind.DESKTOP, module.path, module.directory))
        if (WEB_TASK_NAME in module.taskNames) add(EntryPoint(EntryPoint.Kind.WEB, module.path, module.directory))
        module.taskNames.mapNotNull { androidTask.matchEntire(it)?.groupValues?.get(1) }.sorted().forEach { flavor ->
            add(EntryPoint(EntryPoint.Kind.ANDROID, module.path, module.directory, variant = flavor.replaceFirstChar(Char::lowercaseChar).ifEmpty { null }))
        }
    }

    /**
     * The iOS apps of the Xcode projects in and beside the modules with a framework for one, a scheme each. The module is the
     * one whose framework the Xcode project asks Gradle for, whichever it was found beside, but for a project asking for that of
     * any module, which is the root's if it has one.
     */
    private fun iosAppsIn(root: ModuleNode): List<EntryPoint> {
        val modules = root.withDescendants().filter { IOS_FRAMEWORK_TASK_NAME in it.taskNames }.associateBy { it.path }
        return modules.values
            .flatMap { module -> XcodeProjectFile.near(module.directory, root.directory).map { module to it } }
            .distinctBy { (_, xcodeProject) -> xcodeProject.directory }
            .flatMap { (nearest, xcodeProject) ->
                val module = when (val path = xcodeProject.modulePathOf(IOS_FRAMEWORK_TASK_NAME)) {
                    null -> null
                    XcodeProjectFile.ANY_MODULE -> modules[root.path] ?: nearest
                    else -> modules[path]
                } ?: return@flatMap emptyList()
                xcodeProject.appSchemes.map { scheme -> EntryPoint(EntryPoint.Kind.IOS, module.path, module.directory, variant = scheme, xcodeProject = xcodeProject.directory) }
            }
    }

    /**
     * The modules whose desktop entry point is the game: those closest to where it is started on another platform (in the same
     * module, or else in the module that one is in, or else beside it, where one found the closer way leaves out the rest), or
     * the first desktop one if that tells of none. Any other desktop entry point is a tool made for the game, since those are
     * made for the desktop only.
     */
    private fun gameModulesOf(entryPoints: List<EntryPoint>): Set<String> {
        val (desktop, elsewhere) = entryPoints.partition { it.kind == EntryPoint.Kind.DESKTOP }
        val desktopModules = desktop.map { it.modulePath }
        val (holding, beside) = elsewhere.map { it.modulePath }.distinct().partition { it in desktopModules || parentOf(it) in desktopModules }
        val games = holding.mapNotNullTo(LinkedHashSet()) { path -> if (path in desktopModules) path else parentOf(path) }
        val gamesBeside = beside.flatMap { path ->
            val siblings = desktopModules.filter { parentOf(it) == parentOf(path) }
            if (siblings.any { it in games }) emptyList() else siblings
        }
        return (games + gamesBeside).ifEmpty { desktopModules.take(1).toSet() }
    }

    /**
     * The path of the module holding the one at [path], or null for the root.
     */
    private fun parentOf(path: String): String? = if (path == ":") null else path.substringBeforeLast(':').ifEmpty { ":" }
}
