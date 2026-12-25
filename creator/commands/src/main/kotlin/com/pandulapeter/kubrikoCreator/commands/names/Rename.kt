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

import com.pandulapeter.kubrikoCreator.actors.FolderPaths
import com.pandulapeter.kubrikoCreator.commands.CommandContext
import com.pandulapeter.kubrikoCreator.commands.Invocation
import com.pandulapeter.kubrikoCreator.commands.Route
import com.pandulapeter.kubrikoCreator.commands.RoutingCommand
import com.pandulapeter.kubrikoCreator.commands.actorTypes.EditProperty
import com.pandulapeter.kubrikoCreator.commands.actorTypes.RenameActorType
import com.pandulapeter.kubrikoCreator.commands.actorTypes.RenameCustomBlock
import com.pandulapeter.kubrikoCreator.commands.actorTypes.RenameRoutine
import com.pandulapeter.kubrikoCreator.commands.actorTypes.RenameState
import com.pandulapeter.kubrikoCreator.commands.actorTypes.RenameTimer
import com.pandulapeter.kubrikoCreator.commands.actorTypes.requireType
import com.pandulapeter.kubrikoCreator.commands.actorTypes.validateProperty
import com.pandulapeter.kubrikoCreator.commands.cast.RenameCastMember
import com.pandulapeter.kubrikoCreator.commands.conversations.RenameConversation
import com.pandulapeter.kubrikoCreator.commands.customEvents.RenameCustomEvent
import com.pandulapeter.kubrikoCreator.commands.folders.FolderGroup
import com.pandulapeter.kubrikoCreator.commands.folders.MoveFolder
import com.pandulapeter.kubrikoCreator.commands.folders.RelocateFolder
import com.pandulapeter.kubrikoCreator.commands.folders.RenameFolder
import com.pandulapeter.kubrikoCreator.commands.managerTypes.RenameManagerType
import com.pandulapeter.kubrikoCreator.commands.resources.RenameResource
import com.pandulapeter.kubrikoCreator.commands.scenes.RenameScene
import com.pandulapeter.kubrikoCreator.commands.screenplay.MovePage
import com.pandulapeter.kubrikoCreator.commands.storylines.RenameBeat
import com.pandulapeter.kubrikoCreator.commands.validateRenamed
import com.pandulapeter.kubrikoCreator.schema.Description
import kotlinx.serialization.KSerializer
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

public object Rename : RoutingCommand<Rename.Input> {
    override val name: String = "rename"
    override val description: String = "Renames something, or moves a Scene, page, resource, or folder, with everything that names it: Blocks, Events, checks, texts, Scenes, " +
        "Kotlin Blocks, and the screenplay's mentions, in every type of its family. Hand-written Kotlin files are left as they are."
    override val inputSerializer: KSerializer<Input> = Input.serializer()

    override fun route(context: CommandContext, input: Input): Route {
        val subject = input.subject.whereItIsDeclared(context)
        subject.refused()?.let { return Route.Refused(it) }
        val name = input.name
        val newName = input.newName
        return when (input.kind) {
            NamedSubjectKind.ACTOR_TYPE -> Invocation(RenameActorType, RenameActorType.Input(name, newName))
            NamedSubjectKind.MANAGER_TYPE -> Invocation(RenameManagerType, RenameManagerType.Input(name, newName))
            NamedSubjectKind.PROPERTY -> return propertyRoute(context, subject.owner, name, newName)
            NamedSubjectKind.STATE -> Invocation(RenameState, RenameState.Input(subject.owner, name, newName))
            NamedSubjectKind.TIMER -> Invocation(RenameTimer, RenameTimer.Input(subject.owner, name, newName))
            NamedSubjectKind.ROUTINE -> Invocation(RenameRoutine, RenameRoutine.Input(subject.owner, name, newName))
            NamedSubjectKind.CUSTOM_BLOCK -> Invocation(RenameCustomBlock, RenameCustomBlock.Input(subject.owner, name, newName))
            NamedSubjectKind.CUSTOM_EVENT -> Invocation(RenameCustomEvent, RenameCustomEvent.Input(name, newName))
            NamedSubjectKind.CAST_MEMBER -> Invocation(RenameCastMember, RenameCastMember.Input(name, newName))
            NamedSubjectKind.BEAT -> Invocation(RenameBeat, RenameBeat.Input(name, newName))
            NamedSubjectKind.CONVERSATION -> Invocation(RenameConversation, RenameConversation.Input(name, newName))
            NamedSubjectKind.SCENE -> Invocation(RenameScene, RenameScene.Input(name, newName))
            NamedSubjectKind.PAGE -> Invocation(MovePage, MovePage.Input(name, newName))
            NamedSubjectKind.RESOURCE -> Invocation(RenameResource, RenameResource.Input(name, newName))
            NamedSubjectKind.FOLDER -> folderInvocation(subject.folderGroup, name, newName)
        }.let(Route::To)
    }

    private fun propertyRoute(context: CommandContext, type: String, name: String, newName: String): Route {
        (context.validateProperty(type, name) ?: validateRenamed(name, newName))?.let { return Route.Refused(it) }
        val property = context.requireType(type).properties.first { it.name == name }
        return Route.To(Invocation(EditProperty, EditProperty.Input(type, name, property.withName(newName))))
    }

    private fun folderInvocation(group: FolderGroup, path: String, newPath: String): Invocation<*> {
        val newParent = FolderPaths.parentOf(newPath)
        val newName = FolderPaths.nameOf(newPath)
        return when {
            FolderPaths.parentOf(path) == newParent -> Invocation(RenameFolder, RenameFolder.Input(group, path, newName))
            FolderPaths.nameOf(path) == newName -> Invocation(MoveFolder, MoveFolder.Input(group, path, newParent))
            else -> Invocation(RelocateFolder, RelocateFolder.Input(group, path, newPath))
        }
    }

    @Serializable
    public data class Input(
        @Description(NamedSubject.KIND_DESCRIPTION)
        @SerialName("kind") val kind: NamedSubjectKind,
        @Description(NamedSubject.NAME_DESCRIPTION)
        @SerialName("name") val name: String,
        @Description("Its new name, or its new path for what name is a path of.")
        @SerialName("newName") val newName: String,
        @Description(NamedSubject.OF_DESCRIPTION)
        @SerialName("of") val of: String? = null,
        @Description(NamedSubject.GROUP_DESCRIPTION)
        @SerialName("group") val group: FolderGroup? = null,
    ) {
        internal val subject get() = NamedSubject(kind, name, of, group)
    }
}
