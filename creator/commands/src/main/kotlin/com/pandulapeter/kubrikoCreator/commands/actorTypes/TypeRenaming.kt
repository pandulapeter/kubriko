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
import com.pandulapeter.kubrikoCreator.actors.DefinitionSets
import com.pandulapeter.kubrikoCreator.actors.ManagerTypeDefinition
import com.pandulapeter.kubrikoCreator.actors.NamedKind
import com.pandulapeter.kubrikoCreator.actors.PropertyKind
import com.pandulapeter.kubrikoCreator.actors.SavedNames
import com.pandulapeter.kubrikoCreator.actors.renaming
import com.pandulapeter.kubrikoCreator.actors.withManagerRenamed
import com.pandulapeter.kubrikoCreator.actors.withOtherActorTypeRenamed
import com.pandulapeter.kubrikoCreator.commands.Applied
import com.pandulapeter.kubrikoCreator.commands.CommandContext
import com.pandulapeter.kubrikoCreator.commands.CommandProblem
import com.pandulapeter.kubrikoCreator.commands.FollowedPlaces
import com.pandulapeter.kubrikoCreator.commands.Invocation
import com.pandulapeter.kubrikoCreator.commands.Rejection
import com.pandulapeter.kubrikoCreator.commands.RenameInSavedGames
import com.pandulapeter.kubrikoCreator.commands.ReplaceFiles
import com.pandulapeter.kubrikoCreator.commands.ReplaceScenes
import com.pandulapeter.kubrikoCreator.commands.definitionsChangedBy
import com.pandulapeter.kubrikoCreator.commands.followedBySavedGames
import com.pandulapeter.kubrikoCreator.commands.following
import com.pandulapeter.kubrikoCreator.commands.putDefinitions
import com.pandulapeter.kubrikoCreator.commands.replacing
import com.pandulapeter.kubrikoCreator.commands.scenes.scenesChangedBy
import com.pandulapeter.kubrikoCreator.commands.screenplay.markdownFollowing
import com.pandulapeter.kubrikoCreator.commands.screenplay.typeMoves
import com.pandulapeter.kubrikoCreator.commands.screenplay.withMentionsFollowed
import com.pandulapeter.kubrikoCreator.commands.thenRestoring
import com.pandulapeter.kubrikoCreator.commands.typesChangedBy
import com.pandulapeter.kubrikoCreator.commands.undoneByFollowing
import com.pandulapeter.kubrikoCreator.foundation.EditorMutation
import com.pandulapeter.kubrikoCreator.scenes.SceneDocument
import kotlinx.coroutines.withContext
import java.io.IOException

/**
 * Renames the Actor type or Manager type [oldName] to [newName] with everything that names it: the other types and the
 * project-wide definitions, the entries of every Scene whose type ID is its name (an Actor type's Actors, or the values
 * Scenes give a Manager type), the values of Actor type reference Properties the Scenes keep naming it, the files of its
 * custom Blocks written in Kotlin ([kotlinBodyFilesOfRenamedType]), and the pages' mentions. The types and definitions are
 * put back as they were when the Scenes or the files can't be written.
 *
 * @param movingBack What renames it back ([moveType]).
 */
@EditorMutation
internal suspend fun CommandContext.renameType(oldName: String, newName: String, movingBack: Invocation<*>): Applied =
    undoneByFollowing(following(oldName, newName) { from, to -> placesNamingType(from, to) }) {
        followedBySavedGames(RenameInSavedGames.Input(SavedNames.Kind.TYPE, oldName, newName)) { renameTypeFollowed(oldName, newName, movingBack) }
    }

/**
 * What names the type [from], as it is once it names [to], the type's name now.
 */
private fun CommandContext.placesNamingType(from: String, to: String): FollowedPlaces {
    val type = requireBlockTypes[to] ?: return FollowedPlaces()
    val isManagerType = type is ManagerTypeDefinition
    val references = actorTypeReferenceProperties(requireBlockTypes.types.value)
    val moves = typeMoves(to, newName = from).map { it.reversed() }
    return FollowedPlaces(
        types = typesChangedBy { if (isManagerType) it.withManagerRenamed(from, to) else it.withOtherActorTypeRenamed(from, to) },
        definitions = if (isManagerType) DefinitionSets.EMPTY else definitionsChangedBy(renaming(NamedKind.TYPE, from, to)),
        onDisk = {
            FollowedPlaces(
                scenes = scenesChangedBy { SceneDocument.withTypeRenamed(it, from, to, references) },
                markdown = markdownFollowing(moves),
            )
        },
    )
}

@EditorMutation
private suspend fun CommandContext.renameTypeFollowed(oldName: String, newName: String, movingBack: Invocation<*>): Applied {
    val files = when (val outcome = kotlinBodyFilesOfRenamedType(requireType(oldName), newName)) {
        is KotlinBodyFiles.Refused -> return Applied.failed(outcome.rejection)
        is KotlinBodyFiles.Changed -> outcome.contents
    }
    val moves = typeMoves(oldName, newName = newName)
    val types = model.typesWithStandIns
    val definitions = model.definitionsBesideTypes
    requireBlockTypes.rename(oldName, newName)
    fun undoInTypes() {
        moveType(newName, oldName)
        putBack(types, definitions)
    }
    val replacedScenes = try {
        val references = actorTypeReferenceProperties(requireBlockTypes.types.value)
        withContext(ioDispatcher) { scenes.renameTypeId(oldName, newName, references) }
    } catch (exception: Exception) {
        undoInTypes()
        throw exception
    }
    val replacedFiles = try {
        if (files.isEmpty()) null else ReplaceFiles.apply(this, ReplaceFiles.Input(files)).inverse
    } catch (exception: IOException) {
        undoInTypes()
        withContext(ioDispatcher) { scenes.writeAllTexts(replacedScenes) }
        return Applied.failed(Rejection(CommandProblem.KOTLIN_BODY_NOT_WRITTEN, files.keys.last(), exception.message ?: exception.toString()))
    }
    val replacedTypes = types.filter { it != requireType(if (it.name == oldName) newName else it.name).withName(it.name) }
    val restoring = replacing(replacedTypes, definitions - model.definitionsBesideTypes) +
        listOfNotNull(replacedScenes.takeIf { it.isNotEmpty() }?.let { Invocation(ReplaceScenes, ReplaceScenes.Input(it)) }, replacedFiles)
    return withMentionsFollowed(moves, Applied(inverse = movingBack.thenRestoring(restoring)))
}

/**
 * Renames only the type itself, leaving everything that names it, or named [newName] before, as it is.
 */
@EditorMutation
internal fun CommandContext.moveType(oldName: String, newName: String) {
    val types = model.typesWithStandIns.map { if (it.name == oldName) it.withName(newName) else it }
    val definitions = model.definitionsBesideTypes
    requireBlockTypes.rename(oldName, newName)
    putBack(types, definitions)
}

@EditorMutation
private fun CommandContext.putBack(types: List<BlockTypeDefinition>, definitions: DefinitionSets) {
    requireBlockTypes.putAll(types.filter { it != requireType(it.name) })
    requireBlockTypes.putDefinitions(definitions - model.definitionsBesideTypes)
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
