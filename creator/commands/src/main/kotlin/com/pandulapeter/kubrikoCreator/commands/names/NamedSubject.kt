/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.commands.names

import com.pandulapeter.kubrikoCreator.actors.ActorTypeFamily
import com.pandulapeter.kubrikoCreator.actors.EventType
import com.pandulapeter.kubrikoCreator.commands.CommandContext
import com.pandulapeter.kubrikoCreator.commands.CommandProblem
import com.pandulapeter.kubrikoCreator.commands.CompositeCommand
import com.pandulapeter.kubrikoCreator.commands.Invocation
import com.pandulapeter.kubrikoCreator.commands.LookupProblem
import com.pandulapeter.kubrikoCreator.commands.Rejection
import com.pandulapeter.kubrikoCreator.commands.Route
import com.pandulapeter.kubrikoCreator.commands.SimilarNames
import com.pandulapeter.kubrikoCreator.commands.actorTypes.DeleteActorType
import com.pandulapeter.kubrikoCreator.commands.actorTypes.DeleteCustomBlock
import com.pandulapeter.kubrikoCreator.commands.actorTypes.DeleteState
import com.pandulapeter.kubrikoCreator.commands.actorTypes.DeleteTimer
import com.pandulapeter.kubrikoCreator.commands.actorTypes.RemoveEvent
import com.pandulapeter.kubrikoCreator.commands.actorTypes.RemoveProperty
import com.pandulapeter.kubrikoCreator.commands.actorTypes.requireType
import com.pandulapeter.kubrikoCreator.commands.actorTypes.routineNamesOf
import com.pandulapeter.kubrikoCreator.commands.actorTypes.timerSharersOf
import com.pandulapeter.kubrikoCreator.commands.actorTypes.validateType
import com.pandulapeter.kubrikoCreator.commands.customEvents.DeleteCustomEvent
import com.pandulapeter.kubrikoCreator.commands.folders.DeleteFolder
import com.pandulapeter.kubrikoCreator.commands.folders.FolderGroup
import com.pandulapeter.kubrikoCreator.commands.managerTypes.DeleteManagerType
import com.pandulapeter.kubrikoCreator.commands.resources.DeleteResource
import com.pandulapeter.kubrikoCreator.commands.scenes.DeleteScene
import com.pandulapeter.kubrikoCreator.commands.screenplay.DeletePage

/**
 * What an agent named: a thing of [kind] called [name], of the type [of], or a folder of [group].
 */
internal class NamedSubject(
    val kind: NamedSubjectKind,
    val name: String,
    private val of: String?,
    private val group: FolderGroup?,
) {
    /**
     * The type [of], once [refused] found that it is given.
     */
    val owner: String get() = checkNotNull(of)

    /**
     * The folder's group, once [refused] found that it is given.
     */
    val folderGroup: FolderGroup get() = checkNotNull(group)

    /**
     * Why it doesn't say enough to find what it names, or null if it does.
     */
    fun refused(): Rejection? = when {
        kind.isOwned && of == null -> Rejection(CommandProblem.NAMED_WITHOUT_TYPE, name)
        kind == NamedSubjectKind.FOLDER && group == null -> Rejection(CommandProblem.NAMED_WITHOUT_GROUP, name)
        else -> null
    }

    /**
     * [this], a Property a type only inherits, or declares again, being the one of the type it comes from.
     */
    fun whereItIsDeclared(context: CommandContext): NamedSubject {
        if (kind != NamedSubjectKind.PROPERTY || of == null) return this
        val declarer = ActorTypeFamily(context.blockTypes?.actorTypes?.value.orEmpty()).takeIf { context.blockTypes?.actorType(of) != null }?.declarerOf(of, name)
        return if (declarer == null) this else NamedSubject(kind, name, declarer, group)
    }

    /**
     * The delete of it, which also knows what it is and whether it is there.
     */
    fun deleteRoute(context: CommandContext): Route = refused()?.let(Route::Refused) ?: when (kind) {
        NamedSubjectKind.ACTOR_TYPE -> Invocation(DeleteActorType, DeleteActorType.Input(name))
        NamedSubjectKind.MANAGER_TYPE -> Invocation(DeleteManagerType, DeleteManagerType.Input(name))
        NamedSubjectKind.PROPERTY -> Invocation(RemoveProperty, RemoveProperty.Input(owner, name))
        NamedSubjectKind.STATE -> Invocation(DeleteState, DeleteState.Input(owner, name))
        NamedSubjectKind.TIMER -> Invocation(DeleteTimer, DeleteTimer.Input(owner, name))
        NamedSubjectKind.ROUTINE -> return routineDeleteRoute(context)
        NamedSubjectKind.CUSTOM_BLOCK -> Invocation(DeleteCustomBlock, DeleteCustomBlock.Input(owner, name))
        NamedSubjectKind.CUSTOM_EVENT -> Invocation(DeleteCustomEvent, DeleteCustomEvent.Input(name))
        NamedSubjectKind.SCENE -> Invocation(DeleteScene, DeleteScene.Input(name))
        NamedSubjectKind.PAGE -> Invocation(DeletePage, DeletePage.Input(name))
        NamedSubjectKind.RESOURCE -> Invocation(DeleteResource, DeleteResource.Input(name))
        NamedSubjectKind.FOLDER -> Invocation(DeleteFolder, DeleteFolder.Input(folderGroup, name))
    }.let(Route::To)

    /**
     * A routine is the Event with its steps, so it is deleted by removing that from every type of the family that has it.
     */
    private fun routineDeleteRoute(context: CommandContext): Route {
        context.validateType(owner)?.let { return Route.Refused(it) }
        val removals = context.timerSharersOf(owner).flatMap { type ->
            context.requireType(type).events.withIndex()
                .filter { (_, event) -> event.type == EventType.ROUTINE && event.routine == name }
                .map { (index, _) -> Invocation(RemoveEvent, RemoveEvent.Input(type, index)) }
                .asReversed()
        }
        return when (removals.size) {
            0 -> Route.Refused(SimilarNames.rejection(LookupProblem.ROUTINE_UNKNOWN, LookupProblem.ROUTINE_UNKNOWN_SIMILAR, name, context.routineNamesOf(owner), owner, name))
            1 -> Route.To(removals.single())
            else -> Route.To(Invocation(CompositeCommand, CompositeCommand.Input(removals)))
        }
    }

    companion object {
        const val KIND_DESCRIPTION = "What it is. A resource is a sprite, font, sound, or music file."
        const val NAME_DESCRIPTION = "Its name; for a Scene, page, or folder its path, like levels/cave, and for a resource its path from composeResources, like drawable/ball.png."
        const val OF_DESCRIPTION = "The type a property, state, timer, routine, or customBlock belongs to."
        const val GROUP_DESCRIPTION = "What a folder holds."
    }
}
