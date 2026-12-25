/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.commands.cast

import com.pandulapeter.kubrikoCreator.actors.CastMemberNaming
import com.pandulapeter.kubrikoCreator.actors.DefinitionKinds
import com.pandulapeter.kubrikoCreator.actors.NamedKind
import com.pandulapeter.kubrikoCreator.actors.SavedNames
import com.pandulapeter.kubrikoCreator.actors.renaming
import com.pandulapeter.kubrikoCreator.actors.withNames
import com.pandulapeter.kubrikoCreator.actors.withOtherActorTypeRenamed
import com.pandulapeter.kubrikoCreator.commands.Applied
import com.pandulapeter.kubrikoCreator.commands.CommandContext
import com.pandulapeter.kubrikoCreator.commands.CommandTarget
import com.pandulapeter.kubrikoCreator.commands.CompositeCommand
import com.pandulapeter.kubrikoCreator.commands.FollowedPlaces
import com.pandulapeter.kubrikoCreator.commands.Rejection
import com.pandulapeter.kubrikoCreator.commands.RenameInSavedGames
import com.pandulapeter.kubrikoCreator.commands.WriteCommand
import com.pandulapeter.kubrikoCreator.commands.actorTypes.actorTypeReferenceProperties
import com.pandulapeter.kubrikoCreator.commands.actorTypes.requireBlockTypes
import com.pandulapeter.kubrikoCreator.commands.actorTypes.takenTypeNames
import com.pandulapeter.kubrikoCreator.commands.definitionsChangedBy
import com.pandulapeter.kubrikoCreator.commands.followedBySavedGames
import com.pandulapeter.kubrikoCreator.commands.following
import com.pandulapeter.kubrikoCreator.commands.scenes.scenesChangedBy
import com.pandulapeter.kubrikoCreator.commands.screenplay.markdownFollowing
import com.pandulapeter.kubrikoCreator.commands.screenplay.withMentionsFollowed
import com.pandulapeter.kubrikoCreator.commands.typesChangedBy
import com.pandulapeter.kubrikoCreator.commands.undoneByFollowing
import com.pandulapeter.kubrikoCreator.commands.validateRenamed
import com.pandulapeter.kubrikoCreator.foundation.EditorMutation
import com.pandulapeter.kubrikoCreator.scenes.SceneDocument
import com.pandulapeter.kubrikoCreator.screenplay.PathMove
import kotlinx.serialization.KSerializer
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * Renames a member of the cast with everything that names it, as an Actor type's rename does. Its title follows where it is just
 * the old name.
 */
@OptIn(EditorMutation::class)
public object RenameCastMember : WriteCommand<RenameCastMember.Input> {
    override val name: String = "rename_cast_member"
    override val inputSerializer: KSerializer<Input> = Input.serializer()

    override fun target(context: CommandContext, input: Input): CommandTarget = CommandTarget.CastMember(input.newName)

    override fun targets(context: CommandContext, input: Input): Set<CommandTarget> = setOf(CommandTarget.CastMember(input.oldName), CommandTarget.CastMember(input.newName))

    override fun validate(context: CommandContext, input: Input): Rejection? = context.validateCastMember(input.oldName)
        ?: validateRenamed(input.oldName, input.newName)
        ?: CastMemberNaming.validate(input.newName, context.takenTypeNames().filter { it != input.oldName })?.let(::Rejection)

    override fun retainedBytes(input: Input): Long = 0

    override suspend fun apply(context: CommandContext, input: Input): Applied =
        context.undoneByFollowing(following(input.oldName, input.newName) { from, to -> placesNamingMember(from, to) }) {
            val member = context.requireCastMember(input.oldName)
            val places = context.placesNamingMember(input.oldName, input.newName).withOnDisk(context.ioDispatcher)
                // The pages follow last, as they do any rename, and one that can't be written doesn't undo it.
                .copy(markdown = emptyMap())
            // Its own values may name it, and it isn't among the definitions that follow it.
            val renamedMember = member.withNames(renaming(NamedKind.TYPE, input.oldName, input.newName))
                .copy(name = input.newName, title = if (member.title == input.oldName) input.newName else member.title)
            val renamed = context.followedBySavedGames(RenameInSavedGames.Input(SavedNames.Kind.TYPE, input.oldName, input.newName)) {
                CompositeCommand.apply(context, CompositeCommand.Input(listOf(replacingCastMember(renamedMember, replacedName = input.oldName)) + places.asParts()))
            }
            context.withMentionsFollowed(movesOf(input.oldName, input.newName), renamed)
        }

    /**
     * What names the member [from], as it is once it names [to].
     */
    private fun CommandContext.placesNamingMember(from: String, to: String): FollowedPlaces {
        val references = actorTypeReferenceProperties(requireBlockTypes.types.value)
        return FollowedPlaces(
            types = typesChangedBy { it.withOtherActorTypeRenamed(from, to) },
            definitions = definitionsChangedBy(renaming(NamedKind.TYPE, from, to)).filter { kind, name -> kind != DefinitionKinds.CAST || (name != from && name != to) },
            onDisk = {
                FollowedPlaces(
                    scenes = scenesChangedBy { SceneDocument.withTypeRenamed(it, from, to, references) },
                    markdown = markdownFollowing(movesOf(from, to)),
                )
            },
        )
    }

    private fun movesOf(from: String, to: String) = listOf(PathMove(DefinitionKinds.CAST.pathOf(from), DefinitionKinds.CAST.pathOf(to)))

    @Serializable
    public data class Input(
        @SerialName("oldName") val oldName: String,
        @SerialName("newName") val newName: String,
    )
}
