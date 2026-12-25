/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.ui

import com.pandulapeter.kubrikoCreator.project.ProjectResource
import com.pandulapeter.kubrikoCreator.project.ResourceScanner

/**
 * Where a new Kotlin file goes: [folder], from the project's root, and the package of the files in it.
 */
internal data class KotlinPlace(
    val folder: String,
    val packageName: String,
)

/**
 * Where a new Kotlin file goes that is made at the row [folderKey] of the tree of [resources] ([kotlinTreeRows]), or at its top,
 * in the shared code, for null: beside the files of that package or, where none is directly in it, in the folder the nearest
 * file below it is some folders into, since a project may leave the packages every file is in out of its folders. Null
 * for a row that isn't there, or without any Kotlin file to go by. Where a platform has several source sets, it is in the one its
 * others share.
 */
internal fun kotlinPlaceOf(folderKey: String?, resources: List<ProjectResource>, rootPackage: String): KotlinPlace? {
    val rows = kotlinTreeRows(resources, rootPackage, toggled = emptySet(), isEverythingOpen = true)
    val files = if (folderKey == null) {
        rows.sharedFiles().ifEmpty { resources }
    } else {
        val index = rows.indexOfFirst { it.key == folderKey }.takeIf { it >= 0 } ?: return null
        rows.drop(index + 1).takeWhile { it.depth > rows[index].depth }.files()
    }
    val packageName = listOf(rootPackage, folderKey?.substringAfter('/', "").orEmpty()).filter { it.isNotEmpty() }.joinToString(".")
    val nearest = files.minWithOrNull(compareBy({ ResourceScanner.sourceSetOf(it) !in PLATFORM_SOURCE_SETS }, { it.kotlinPackage.orEmpty().length }, { it.relativePath })) ?: return null
    val below = nearest.kotlinPackage.orEmpty().removePrefix(packageName).removePrefix(".").replace('.', '/')
    val folder = nearest.relativePath.substringBeforeLast('/', "")
    return KotlinPlace(if (below.isEmpty()) folder else folder.removeSuffix("/$below"), packageName)
}

/**
 * Where a new Kotlin file goes that is made at the row of [file]: beside it.
 */
internal fun kotlinPlaceBeside(file: ProjectResource) = KotlinPlace(file.relativePath.substringBeforeLast('/', ""), file.kotlinPackage.orEmpty())

/**
 * The files among these rows, of a whole tree, that are in no platform's or source set's container.
 */
private fun List<KotlinTreeRow>.sharedFiles(): List<ProjectResource> {
    var isShared = true
    return filter { row ->
        if (row.depth == 0) isShared = row !is KotlinTreeRow.Container
        isShared
    }.files()
}

private fun List<KotlinTreeRow>.files() = filterIsInstance<KotlinTreeRow.File>().map { it.resource }

/**
 * The source sets the others of their platform see the code of.
 */
private val PLATFORM_SOURCE_SETS = setOf("iosMain", "webMain")
