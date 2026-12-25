/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.commands.scenes

import com.pandulapeter.kubrikoCreator.actors.ActorTypeDefinition
import com.pandulapeter.kubrikoCreator.actors.ProjectModel
import com.pandulapeter.kubrikoCreator.actors.codegen.SceneMarkerCode
import com.pandulapeter.kubrikoCreator.actors.codegen.SceneSettingsCodeGenerator
import com.pandulapeter.kubrikoCreator.commands.ActorsBroughtBack
import com.pandulapeter.kubrikoCreator.commands.CommandContext
import com.pandulapeter.kubrikoCreator.commands.CommandProblem
import com.pandulapeter.kubrikoCreator.commands.LookupProblem
import com.pandulapeter.kubrikoCreator.commands.Rejection
import com.pandulapeter.kubrikoCreator.commands.SimilarNames
import com.pandulapeter.kubrikoCreator.commands.actorTypes.appearanceOf
import com.pandulapeter.kubrikoCreator.commands.actorTypes.validateActorType
import com.pandulapeter.kubrikoCreator.scenes.SceneActorEntry
import com.pandulapeter.kubrikoCreator.scenes.SceneDocument
import kotlinx.coroutines.withContext

/**
 * Why [placements] can't be placed in the Scene [scene].
 */
internal fun CommandContext.validatePlacements(scene: String, placements: List<PlaceActors.Placement>): Rejection? = validateScene(scene)
    ?: validateActorList(placements.map { it.actorId })
    ?: run {
        val ids = readScene(scene).mapTo(HashSet()) { it.id }
        val handWritten = handWrittenActorTypeIds()
        val members = readScene(scene).mapNotNullTo(HashSet()) { SceneDocument.castMemberOf(it.state) }
        placements.firstNotNullOfOrNull { placement ->
            validatePlacedType(placement.actorType, handWritten)
                ?: validateHasActors(placement.actorType)
                ?: Rejection(CommandProblem.CAST_MEMBER_PLACED_ALREADY, placement.actorType).takeIf { placement.actorType in model.family.cast && !members.add(placement.actorType) }
                ?: (if (placement.x.isFinite() && placement.y.isFinite()) null else Rejection(CommandProblem.NUMBER_INVALID))
                ?: placement.actorId?.let { id -> validateNewActorId(id) { it in ids } }
        }
    }

/**
 * Why an Actor of [actorType] can't be placed: a type that isn't there, or a Marker in a project without generated code,
 * whose game has no Marker class.
 */
private fun CommandContext.validatePlacedType(actorType: String, handWritten: Set<String>) = when {
    actorType == SceneMarkerCode.NAME -> if (blockTypes == null) Rejection(CommandProblem.SCENE_MARKER_WITHOUT_GENERATED_CODE) else null
    actorType in handWritten || actorType in model.family.cast -> null
    else -> validateActorType(actorType)
}

private fun CommandContext.validateHasActors(actorType: String): Rejection? = model.actorType(actorType)?.let(::validateNotOnlyParent)

/**
 * Why an Actor of [typeId] in a Scene can't say it is the member of the cast called [member]: there is none, it is of another
 * type, or, if the name [isTaken], another Actor of the Scene is it.
 */
internal fun ProjectModel.validateMemberInScene(member: String, typeId: String, isTaken: Boolean): Rejection? {
    val definition = castMember(member)
    return when {
        definition == null -> SimilarNames.rejection(LookupProblem.CAST_MEMBER_UNKNOWN, LookupProblem.CAST_MEMBER_UNKNOWN_SIMILAR, member, cast.map { it.name }, member)
        definition.actorType != typeId && definition.actorType.isNotEmpty() -> Rejection(CommandProblem.CAST_MEMBER_OF_OTHER_TYPE, member, definition.actorType)
        isTaken -> Rejection(CommandProblem.CAST_MEMBER_PLACED_ALREADY, member)
        else -> null
    }
}

/**
 * Why a Scene can't have Actors of [actorType]: it is only there to be inherited from.
 */
internal fun validateNotOnlyParent(actorType: ActorTypeDefinition): Rejection? = if (actorType.isOnlyParent) Rejection(CommandProblem.ACTOR_TYPE_ONLY_PARENT, actorType.name) else null

/**
 * The Actor types written by hand that the project's loaded classes register, which can be placed like block-built ones,
 * without any that share a block-built type's name or the Scene settings' or Markers'.
 */
internal fun CommandContext.handWrittenActorTypeIds(): Set<String> {
    val registered = handWrittenActorTypes.typeIds
    if (registered.isEmpty()) return registered
    val blockBuilt = model.types.mapTo(HashSet()) { it.name }
    return registered.filterTo(HashSet()) { it !in blockBuilt && it != SceneSettingsCodeGenerator.SETTINGS_NAME && it != SceneMarkerCode.NAME }
}

/**
 * Adds the Actors of [placements], which [validatePlacements] accepted, to the end of the Scene [scene]: those of
 * block-built types, and the members of the cast, at the size their types give them, Markers where they are, and those of types written by hand as their
 * metadata creates them.
 *
 * @return The placed Actors, each with its ID (the one given, or a new one), or why they weren't placed: a class written by
 *   hand that couldn't create one, which leaves the Scene as it was.
 */
internal suspend fun CommandContext.placeActors(scene: String, placements: List<PlaceActors.Placement>): Placed {
    val actors = readScene(scene)
    val ids = actors.mapTo(HashSet()) { it.id }
    placements.forEach { placement -> placement.actorId?.let(ids::add) }
    val placed = placements.map { placement ->
        val member = model.family.cast[placement.actorType]
        val typeId = member?.actorType ?: placement.actorType
        val definition = model.actorType(typeId)
        val id = placement.actorId ?: SceneDocument.newId(ids).also(ids::add)
        val state = if (definition != null) {
            val appearance = appearanceOf(definition.name)
            SceneDocument.blockBuiltState(placement.x, placement.y, appearance.width, appearance.height).let { if (member == null) it else SceneDocument.withCastMember(it, member.name) }
        } else if (placement.actorType == SceneMarkerCode.NAME) {
            SceneDocument.markerState(placement.x, placement.y)
        } else {
            withContext(ioDispatcher) { handWrittenActorTypes.newState(placement.actorType, placement.x, placement.y) }
                ?.takeIf { SceneDocument.stateObject(it) != null }
                ?: return Placed.Failed(Rejection(CommandProblem.SCENE_ACTOR_NOT_CREATED, placement.actorType))
        }
        SceneActorEntry(typeId, state, id)
    }
    writeScene(scene, actors + placed)
    return Placed.Done(placed)
}

/**
 * What [placeActors] came to.
 */
internal sealed interface Placed {
    data class Done(val actors: List<SceneActorEntry>) : Placed

    data class Failed(val rejection: Rejection) : Placed
}

/**
 * Why [changes] can't be made to the Actors of the Scene [scene].
 */
internal fun CommandContext.validateActorChanges(scene: String, changes: List<ActorValueChanges>): Rejection? = validateSceneActors(scene, changes.map { it.actorId })
    ?: run {
        val actors = readScene(scene).associateBy { it.id }
        changes.firstNotNullOfOrNull { change -> validateActorValues(actors.getValue(change.actorId), change) }
    }

/**
 * Makes [changes], which [validateActorChanges] accepted, to the Actors of the Scene [scene].
 *
 * @return The states the changed Actors had, in the order of the Scene.
 */
internal suspend fun CommandContext.changeActorValues(scene: String, changes: List<ActorValueChanges>): List<SetActorsState.ActorState> {
    val actors = readScene(scene)
    val changesById = changes.associateBy { it.actorId }
    val previous = ArrayList<SetActorsState.ActorState>(changesById.size)
    writeScene(
        scene,
        actors.map { actor ->
            changesById[actor.id]?.let { change ->
                previous += SetActorsState.ActorState(actor.id, actor.state)
                actor.copy(state = change.applyTo(actor.state))
            } ?: actor
        },
    )
    return previous
}

/**
 * Why the Actors of the Scene [scene] can't get [states].
 */
internal fun CommandContext.validateStates(scene: String, states: List<SetActorsState.ActorState>): Rejection? = validateSceneActors(scene, states.map { it.actorId })
    ?: if (states.any { SceneDocument.stateObject(it.state) == null }) Rejection(CommandProblem.SCENE_CONTENT_INVALID) else null

/**
 * Gives the Actors of the Scene [scene] [states], which [validateStates] accepted.
 *
 * @return The states they had, in the order of the Scene.
 */
internal suspend fun CommandContext.replaceStates(scene: String, states: List<SetActorsState.ActorState>): List<SetActorsState.ActorState> {
    val actors = readScene(scene)
    val statesById = states.associate { it.actorId to it.state }
    val previous = ArrayList<SetActorsState.ActorState>(statesById.size)
    writeScene(
        scene,
        actors.map { actor ->
            statesById[actor.id]?.let { state ->
                previous += SetActorsState.ActorState(actor.id, actor.state)
                actor.copy(state = state)
            } ?: actor
        },
    )
    return previous
}

/**
 * Why the Actors [actorIds] can't be removed from the Scene [scene].
 */
internal fun CommandContext.validateRemovals(scene: String, actorIds: List<String>): Rejection? = validateSceneActors(scene, actorIds)

/**
 * Removes the Actors [actorIds], which [validateRemovals] accepted, from the Scene [scene].
 *
 * @return The removed Actors as they bring them back, in the order of the Scene.
 */
internal suspend fun CommandContext.removeActors(scene: String, actorIds: List<String>): List<RestoreActors.Restored> {
    val actors = readScene(scene)
    val ids = actorIds.toHashSet()
    val removed = actors.withIndex().filter { it.value.id in ids }
    writeScene(scene, actors.filter { it.id !in ids })
    return removed.map { (index, actor) -> RestoreActors.Restored(index, actor.typeId, actor.state, actor.id) }
}

/**
 * Why [restorations] can't be put into the Scene [scene].
 *
 * @param isRestoring Whether they were in the Scene before, so that neither an ID nor a type that a file written by hand
 *   gave one of them, and Kubriko Creator wouldn't, keeps them from coming back.
 */
internal fun CommandContext.validateRestorations(scene: String, restorations: List<RestoreActors.Restored>, isRestoring: Boolean = false): Rejection? = validateScene(scene)
    ?: validateActorList(restorations.map { it.actorId })
    ?: run {
        val actors = readScene(scene)
        val ids = actors.mapTo(HashSet()) { it.id }
        val members = actors.mapNotNullTo(HashSet()) { SceneDocument.castMemberOf(it.state) }
        restorations.withIndex().firstNotNullOfOrNull { (position, restored) ->
            when {
                restored.actorIndex != null && restored.actorIndex !in 0..actors.size + position -> Rejection(LookupProblem.INDEX_INVALID, restored.actorIndex.toString(), (actors.size + position).toString())
                SceneDocument.stateObject(restored.state) == null -> Rejection(CommandProblem.SCENE_CONTENT_INVALID)
                isRestoring -> restored.actorId?.takeIf { it in ids }?.let { Rejection(CommandProblem.ACTOR_ID_TAKEN, it) }
                SceneDocument.castMemberOf(restored.state)?.let { !members.add(it) } == true -> Rejection(CommandProblem.CAST_MEMBER_PLACED_ALREADY, checkNotNull(SceneDocument.castMemberOf(restored.state)))
                else -> validateHasActors(restored.typeId) ?: restored.actorId?.let { id -> validateNewActorId(id) { it in ids } }
            }
        }
    }

/**
 * Puts [restorations], which [validateRestorations] accepted, into the Scene [scene], one after another.
 *
 * @return The Actors put in, in the order given, each with its ID.
 */
internal suspend fun CommandContext.restoreActors(scene: String, restorations: List<RestoreActors.Restored>): ActorsBroughtBack {
    val actors = readScene(scene).toMutableList()
    val ids = actors.mapTo(HashSet()) { it.id }
    restorations.forEach { restored -> restored.actorId?.let(ids::add) }
    val restoredEntries = restorations.map { restored ->
        val id = restored.actorId ?: SceneDocument.newId(ids).also(ids::add)
        val entry = SceneActorEntry(restored.typeId, restored.state, id)
        actors.add(restored.actorIndex ?: actors.size, entry)
        entry
    }
    writeScene(scene, actors)
    return ActorsBroughtBack(scene, restoredEntries)
}
