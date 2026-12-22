/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.commands.actorTypes

import com.pandulapeter.kubrikoCreator.actors.ActorTypeDefinition
import com.pandulapeter.kubrikoCreator.actors.ActorTypeFamily
import com.pandulapeter.kubrikoCreator.actors.BlockTypeDefinition
import com.pandulapeter.kubrikoCreator.actors.PropertyKind
import com.pandulapeter.kubrikoCreator.commands.CommandContext
import com.pandulapeter.kubrikoCreator.commands.CommandProblem
import com.pandulapeter.kubrikoCreator.commands.Rejection
import com.pandulapeter.kubrikoCreator.commands.ReplaceFiles
import com.pandulapeter.kubrikoCreator.foundation.EditorMutation
import kotlinx.coroutines.withContext
import java.io.IOException

/**
 * Renames the Actor type or Manager type [oldName] to [newName] with the entries of every Scene whose type ID is its
 * name (an Actor type's Actors, or the values Scenes give a Manager type), the values of Actor type reference
 * Properties the Scenes keep naming it, and the files of its custom Blocks written in Kotlin
 * ([kotlinBodyFilesOfRenamedType]), putting the type's name back when the Scenes or the files can't be written.
 *
 * @param replacedScenes Gets what each Scene it changes held before, by the Scene's name.
 * @return Why nothing was renamed, when a Kotlin body can't move where its new name says.
 */
@OptIn(EditorMutation::class)
internal suspend fun CommandContext.renameTypeWithItsSceneEntries(oldName: String, newName: String, replacedScenes: MutableMap<String, String>): Rejection? {
    val files = when (val outcome = kotlinBodyFilesOfRenamedType(requireType(oldName), newName)) {
        is KotlinBodyFiles.Refused -> return outcome.rejection
        is KotlinBodyFiles.Changed -> outcome.contents
    }
    requireBlockTypes.rename(oldName, newName)
    try {
        val references = actorTypeReferenceProperties(requireBlockTypes.types.value)
        replacedScenes += withContext(ioDispatcher) { scenes.renameTypeId(oldName, newName, references) }
    } catch (exception: Exception) {
        // Exact, since validate refused a taken name: only references this rename made point to the new one.
        requireBlockTypes.rename(newName, oldName)
        throw exception
    }
    if (files.isEmpty()) return null
    return try {
        ReplaceFiles.apply(this, ReplaceFiles.Input(files))
        null
    } catch (exception: IOException) {
        withContext(ioDispatcher) { scenes.writeAllTexts(replacedScenes) }
        requireBlockTypes.rename(newName, oldName)
        Rejection(CommandProblem.KOTLIN_BODY_NOT_WRITTEN, files.keys.last(), exception.message ?: exception.toString())
    }
}

/**
 * The Actor type reference Properties each of [types] keeps in Scenes (an Actor type with its inherited ones), by the
 * type's name, for the types that have any.
 */
internal fun actorTypeReferenceProperties(types: List<BlockTypeDefinition>): Map<String, Set<String>> = referenceProperties(types, setOf(PropertyKind.ACTOR_TYPE))

/**
 * The sound and music Properties each of [types] keeps in Scenes, as [actorTypeReferenceProperties] finds those naming
 * Actor types: what a Scene saves for them names a file.
 */
internal fun audioReferenceProperties(types: List<BlockTypeDefinition>): Map<String, Set<String>> = referenceProperties(types, setOf(PropertyKind.SOUND, PropertyKind.MUSIC))

/**
 * The reference Properties each of [types] keeps in Scenes, of each of the kinds that name something (an Actor type, a
 * sound, or music), by the type's name, for the types that have any.
 */
internal fun referencePropertiesByKind(types: List<BlockTypeDefinition>): Map<String, Map<PropertyKind, Set<String>>> {
    val family = ActorTypeFamily(types.filterIsInstance<ActorTypeDefinition>())
    return types.associate { type ->
        val properties = if (type is ActorTypeDefinition) family.propertiesOf(type.name) else type.properties
        type.name to properties.filter { PropertyKind.of(it) in REFERENCE_KINDS }.groupBy(PropertyKind::of) { it.name }.mapValues { (_, names) -> names.toSet() }
    }.filterValues { it.isNotEmpty() }
}

private val REFERENCE_KINDS = setOf(PropertyKind.ACTOR_TYPE, PropertyKind.SOUND, PropertyKind.MUSIC)

private fun referenceProperties(types: List<BlockTypeDefinition>, kinds: Set<PropertyKind>): Map<String, Set<String>> {
    val family = ActorTypeFamily(types.filterIsInstance<ActorTypeDefinition>())
    return types.associate { type ->
        val properties = if (type is ActorTypeDefinition) family.propertiesOf(type.name) else type.properties
        type.name to properties.filter { PropertyKind.of(it) in kinds }.mapTo(HashSet()) { it.name }
    }.filterValues { it.isNotEmpty() }
}
