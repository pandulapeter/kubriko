/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.myBlocks

import com.pandulapeter.kubrikoCreator.actors.BlockScope
import com.pandulapeter.kubrikoCreator.actors.DefinitionKinds
import com.pandulapeter.kubrikoCreator.actors.DefinitionSets
import com.pandulapeter.kubrikoCreator.actors.ProjectCustomBlocks
import com.pandulapeter.kubrikoCreator.actors.ProjectModel
import com.pandulapeter.kubrikoCreator.actors.customBlocksTakingTime

/**
 * The user's own Blocks as last read, sorted by name.
 *
 * @param unreadable The files that couldn't be read, which are never written, and whose names stay taken.
 */
public data class MyBlocks(
    val blocks: List<MyBlock> = emptyList(),
    val unreadable: List<Unreadable> = emptyList(),
) {
    /**
     * @param name What the Block in the file is called, as the file is.
     * @param isNewer Whether a newer Kubriko Creator wrote it, rather than its content being broken or out of reach.
     */
    public data class Unreadable(val name: String, val path: String, val isNewer: Boolean)

    /**
     * The names of those that take time, which can be called only where something waits for them.
     */
    public val takingTime: Set<String> by lazy { customBlocksTakingTime(listOf(ProjectCustomBlocks.standIn(blocks.map { it.definition })), timeWords = emptySet()) }

    /**
     * What each of them can refer to, which is only the others.
     */
    public val scope: BlockScope by lazy {
        val definitions = blocks.map { it.definition }
        ProjectModel.EMPTY.copy(definitions = DefinitionSets.EMPTY.with(DefinitionKinds.PROJECT_BLOCKS, definitions)).scopeOf(ProjectCustomBlocks.standIn(definitions), sceneNames = null, audioFiles = null)
    }

    /**
     * With each of [added] in place of the one of its name, or beside the others.
     */
    public fun with(added: List<MyBlock>): MyBlocks = added.mapTo(HashSet()) { it.name }.let { names -> copy(blocks = (blocks.filter { it.name !in names } + added).sortedBy { it.name }) }

    public operator fun get(name: String): MyBlock? = blocks.firstOrNull { it.name == name }

    /**
     * Those that call [name], directly.
     */
    public fun callersOf(name: String): List<MyBlock> = blocks.filter { name in it.calledNames }

    /**
     * The one called [name] and every other it needs, each after those it calls, or null if one of them isn't there.
     */
    public fun closureOf(name: String): List<MyBlock>? {
        val reached = LinkedHashMap<String, MyBlock>()
        val entered = HashSet<String>()
        fun reach(name: String): Boolean {
            if (!entered.add(name)) return true
            val block = this[name] ?: return false
            return block.calledNames.all(::reach).also { reached[name] = block }
        }
        return if (reach(name)) reached.values.toList() else null
    }
}
