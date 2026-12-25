/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.workspace

import com.pandulapeter.kubrikoCreator.gradle.EntryPoint
import java.io.File

/**
 * An entry point in the module at [modulePath] of the project in [root], in the folder Gradle gives a module by default.
 */
public fun entryPoint(
    kind: EntryPoint.Kind,
    modulePath: String,
    root: File = File("/projects/game"),
    variant: String? = null,
    xcodeProject: File? = null,
    isTool: Boolean = false,
): EntryPoint = EntryPoint(
    kind = kind,
    modulePath = modulePath,
    directory = if (modulePath == ":") root else File(root, modulePath.removePrefix(":").replace(':', File.separatorChar)),
    variant = variant,
    xcodeProject = xcodeProject,
    isTool = isTool,
)

/**
 * The desktop entry points in the modules at [modulePaths], the first of which is the game's.
 */
public fun desktopEntryPoints(vararg modulePaths: String, root: File = File("/projects/game")): List<EntryPoint> =
    modulePaths.mapIndexed { index, path -> entryPoint(EntryPoint.Kind.DESKTOP, path, root, isTool = index > 0) }

/**
 * What a project made from the template in [root] can start with every platform turned on.
 */
public fun templateEntryPoints(root: File): List<EntryPoint> = listOf(
    entryPoint(EntryPoint.Kind.DESKTOP, ":", root),
    entryPoint(EntryPoint.Kind.WEB, ":", root),
    entryPoint(EntryPoint.Kind.ANDROID, ":androidApp", root),
    entryPoint(EntryPoint.Kind.IOS, ":", root, variant = "iosApp", xcodeProject = File(root, "iosApp/iosApp.xcodeproj")),
)

/**
 * [available] with the first of each kind used, or [desktop] of the desktop's.
 */
public fun entryPointsOf(available: List<EntryPoint>, desktop: EntryPoint? = available.firstOrNull { it.kind == EntryPoint.Kind.DESKTOP }): EntryPoints =
    EntryPoints(available, available.reversed().associateBy { it.kind } + listOfNotNull(desktop).associateBy { it.kind })
