/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.commands.myBlocks

import com.pandulapeter.kubrikoCreator.actors.EventDefinition
import com.pandulapeter.kubrikoCreator.actors.ProjectModel
import com.pandulapeter.kubrikoCreator.commands.CommandContext
import com.pandulapeter.kubrikoCreator.myBlocks.MyBlock
import com.pandulapeter.kubrikoCreator.myBlocks.MyBlocks

/**
 * How a project custom Block and the one of the user's own Blocks it is a copy of differ.
 *
 * @param here The project's, as it would be in the library.
 * @param there The library's, or null if it isn't a copy of one there.
 * @param isChangedHere Whether the project's was changed since it was copied.
 * @param isChangedThere Whether the library's was.
 */
public data class MyBlockStatus(
    val here: MyBlock,
    val there: MyBlock?,
    val isChangedHere: Boolean,
    val isChangedThere: Boolean,
)

/**
 * The [MyBlockStatus] of the project custom Block called [customBlock], or null if there is none.
 */
public fun CommandContext.myBlockStatusOf(customBlock: String): MyBlockStatus? = model.projectBlocks.firstOrNull { it.name == customBlock }?.let { model.myBlockStatusOf(it, myBlocks.state.value) }

internal fun ProjectModel.myBlockStatusOf(definition: EventDefinition, library: MyBlocks): MyBlockStatus {
    val here = MyBlock.of(definition, namesInMyBlocks)
    val there = definition.origin?.let { library[it.name] }
    val isSame = there == null || here == there
    return MyBlockStatus(here, there, isChangedHere = !isSame && here.version != definition.origin?.version, isChangedThere = !isSame && there?.version != definition.origin?.version)
}

/**
 * What each project custom Block that is a copy of one of the user's own Blocks is called there, by its name here.
 */
internal val ProjectModel.namesInMyBlocks: Map<String, String>
    get() = projectBlocks.mapNotNull { block -> block.name?.let { name -> block.origin?.let { name to it.name } } }.toMap()
