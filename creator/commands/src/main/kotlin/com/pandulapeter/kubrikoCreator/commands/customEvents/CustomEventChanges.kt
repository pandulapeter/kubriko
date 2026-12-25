/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.commands.customEvents

import com.pandulapeter.kubrikoCreator.actors.BlockTypeDefinition
import com.pandulapeter.kubrikoCreator.actors.CustomEventDefinition
import com.pandulapeter.kubrikoCreator.actors.DefinitionKinds
import com.pandulapeter.kubrikoCreator.actors.DefinitionSets
import com.pandulapeter.kubrikoCreator.commands.Applied
import com.pandulapeter.kubrikoCreator.commands.CommandContext
import com.pandulapeter.kubrikoCreator.commands.CompositeCommand
import com.pandulapeter.kubrikoCreator.commands.Invocation
import com.pandulapeter.kubrikoCreator.commands.ReplaceDefinitions
import com.pandulapeter.kubrikoCreator.commands.ReplaceTypes

/**
 * Puts [customEvent] in place of the custom Event [replacedName] (itself, unless it is renamed), and every type, the
 * project's custom Blocks among them, as [change] makes it, as one step.
 */
internal suspend fun CommandContext.changeCustomEvent(
    customEvent: CustomEventDefinition,
    replacedName: String = customEvent.name,
    change: (BlockTypeDefinition) -> BlockTypeDefinition = { it },
): Applied {
    val changed = model.typesWithStandIns.mapNotNull { type -> change(type).takeIf { it != type } }
    val parts = listOfNotNull(
        Invocation(
            ReplaceDefinitions,
            ReplaceDefinitions.Input(
                put = DefinitionSets.EMPTY.with(DefinitionKinds.CUSTOM_EVENTS, listOf(customEvent)),
                delete = mapOf(DefinitionKinds.CUSTOM_EVENTS to listOf(replacedName).filter { it != customEvent.name }),
            ),
        ),
        changed.ifEmpty { null }?.let { Invocation(ReplaceTypes, ReplaceTypes.Input(it)) },
    )
    return parts.singleOrNull()?.apply(this) ?: CompositeCommand.apply(this, CompositeCommand.Input(parts))
}

/**
 * What takes the custom Event [name] away, leaving what refers to it.
 */
internal fun customEventDelete(name: String): Invocation<*> = Invocation(ReplaceDefinitions, ReplaceDefinitions.Input(delete = mapOf(DefinitionKinds.CUSTOM_EVENTS to listOf(name))))
