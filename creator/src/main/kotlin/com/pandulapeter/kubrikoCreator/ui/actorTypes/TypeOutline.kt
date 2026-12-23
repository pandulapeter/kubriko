/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.ui.actorTypes

import com.pandulapeter.kubrikoCreator.actors.ActorTypeDefinition
import com.pandulapeter.kubrikoCreator.actors.BlockTypeDefinition
import com.pandulapeter.kubrikoCreator.actors.BlockTypeKind
import com.pandulapeter.kubrikoCreator.actors.EventDefinition
import com.pandulapeter.kubrikoCreator.actors.ManagerTypeDefinition
import com.pandulapeter.kubrikoCreator.actors.PropertyDefinition
import com.pandulapeter.kubrikoCreator.actors.customBlocks
import com.pandulapeter.kubrikoCreator.actors.timerNames

/**
 * What a type's scope and family depend on: everything but its Events and Blocks, apart from the Timers they use and its
 * custom Blocks without their Blocks (what calls see of them).
 */
internal data class TypeOutline(
    val kind: BlockTypeKind,
    val name: String,
    val parent: String?,
    val isOnlyParent: Boolean,
    val isSolid: Boolean?,
    val properties: List<PropertyDefinition>,
    val timerNames: List<String>,
    val customBlocks: List<EventDefinition>,
) {
    /**
     * A definition of the type holding only its outline: no Events but its custom Blocks, and so no Blocks that could go
     * stale while it is kept.
     */
    fun toDefinition(): BlockTypeDefinition = when (kind) {
        BlockTypeKind.ACTOR -> ActorTypeDefinition(name = name, parent = parent, isOnlyParent = isOnlyParent, isSolid = isSolid, properties = properties, events = customBlocks)
        BlockTypeKind.MANAGER -> ManagerTypeDefinition(name = name, parent = parent, properties = properties, events = customBlocks)
    }

    companion object {
        fun of(definition: BlockTypeDefinition) = TypeOutline(
            kind = definition.kind,
            name = definition.name,
            parent = definition.parent,
            isOnlyParent = (definition as? ActorTypeDefinition)?.isOnlyParent == true,
            isSolid = (definition as? ActorTypeDefinition)?.isSolid,
            properties = definition.properties,
            timerNames = definition.timerNames,
            customBlocks = definition.customBlocks.map { it.copy(blocks = emptyList()) },
        )
    }
}
