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

import com.pandulapeter.kubrikoCreator.actors.ActorTypeDefinition
import com.pandulapeter.kubrikoCreator.actors.BlockTypeDefinition
import com.pandulapeter.kubrikoCreator.actors.CustomBlockNaming
import com.pandulapeter.kubrikoCreator.actors.EventDefinition
import com.pandulapeter.kubrikoCreator.actors.ProjectCustomBlocks
import com.pandulapeter.kubrikoCreator.commands.CommandContext
import com.pandulapeter.kubrikoCreator.commands.Rejection
import com.pandulapeter.kubrikoCreator.commands.actorTypes.familyCustomBlockNames
import com.pandulapeter.kubrikoCreator.commands.actorTypes.requireType
import com.pandulapeter.kubrikoCreator.commands.actorTypes.scopeOf
import com.pandulapeter.kubrikoCreator.commands.actorTypes.validateEvent
import com.pandulapeter.kubrikoCreator.commands.actorTypes.whyNotTakingTimeSince
import com.pandulapeter.kubrikoCreator.myBlocks.MyBlock
import com.pandulapeter.kubrikoCreator.myBlocks.withProjectBlocksRenamed

/**
 * What copying one of the user's own Blocks into the project does.
 */
internal sealed interface MyBlockCopying {

    class Refused(val rejection: Rejection) : MyBlockCopying

    /**
     * @param name What the project's copy is called.
     * @param copied The project custom Blocks it adds or changes, each after those it calls; none if the project has them all.
     * @param shared What stands in for the project custom Blocks with them.
     */
    class Ready(val name: String, val copied: List<EventDefinition>, val shared: BlockTypeDefinition) : MyBlockCopying
}

/**
 * What copying [myBlock] does, in place of the project's own copy [updated] or, for null, as a new one unless the project has a
 * copy of it already, whichever version. Those it calls come with it unless the project has a copy it can call, and what is
 * new gets a free name where its own is taken, its calls following.
 */
internal fun CommandContext.copyingMyBlock(myBlock: String, updated: EventDefinition? = null): MyBlockCopying {
    val library = myBlocks.state.value
    val block = library[myBlock] ?: return MyBlockCopying.Refused(library.missing(myBlock))
    val shared = requireType(ProjectCustomBlocks.TYPE_NAME) as ActorTypeDefinition
    val copies = shared.events.filter { it.origin?.name == myBlock }
    if (updated == null) (copies.firstOrNull { it.origin == block.origin } ?: copies.firstOrNull())?.let { return MyBlockCopying.Ready(it.name.orEmpty(), copied = emptyList(), shared) }
    val needed = library.closureOf(myBlock) ?: return MyBlockCopying.Refused(Rejection(MyBlockProblem.CALLED_MISSING, myBlock))

    val taken = familyCustomBlockNames(ProjectCustomBlocks.TYPE_NAME).toMutableList()
    val names = LinkedHashMap<String, String>()
    val added = ArrayList<MyBlock>()
    needed.forEach { entry ->
        val existing = if (entry.name == myBlock) updated else shared.events.filter { it.origin?.name == entry.name && entry.isCalledLike(it) }.let { found -> found.firstOrNull { it.origin == entry.origin } ?: found.firstOrNull() }
        names[entry.name] = existing?.name ?: CustomBlockNaming.freeName(entry.name, taken).also { taken += it }
        if (existing == null || entry.name == myBlock) added += entry
    }
    val copied = added.map { it.definition.withProjectBlocksRenamed(names).copy(origin = it.origin) }
    val changed = shared.withEvents(shared.events.map { event -> if (event === updated) copied.last() else event } + if (updated == null) copied else copied.dropLast(1))
    val project = model.withType(changed)
    val scope = scopeOf(changed, project)
    copied.forEach { copy ->
        val others = taken.toMutableList().apply { remove(copy.name) }
        validateEvent(copy, scope, others)?.let { return MyBlockCopying.Refused(it) }
    }
    // One that starts taking time does so for the calls there are already too.
    if (updated != null) scope.whyNotTakingTimeSince(scopeOf(shared))?.let { return MyBlockCopying.Refused(it) }
    return MyBlockCopying.Ready(names.getValue(myBlock), copied, changed)
}
