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

import com.pandulapeter.kubrikoCreator.actors.CastMemberDefinition
import com.pandulapeter.kubrikoCreator.commands.Applied
import com.pandulapeter.kubrikoCreator.commands.CommandContext
import com.pandulapeter.kubrikoCreator.commands.CommandProblem
import com.pandulapeter.kubrikoCreator.commands.CommandTarget
import com.pandulapeter.kubrikoCreator.commands.CompositeCommand
import com.pandulapeter.kubrikoCreator.commands.Invocation
import com.pandulapeter.kubrikoCreator.commands.Rejection
import com.pandulapeter.kubrikoCreator.commands.ReplaceScenes
import com.pandulapeter.kubrikoCreator.commands.WriteCommand
import com.pandulapeter.kubrikoCreator.commands.actorTypes.appearanceOf
import com.pandulapeter.kubrikoCreator.commands.actorTypes.validateSprite
import com.pandulapeter.kubrikoCreator.commands.retainedBytesOf
import com.pandulapeter.kubrikoCreator.commands.scenes.scenesChangedBy
import com.pandulapeter.kubrikoCreator.context.rules.ProjectRules
import com.pandulapeter.kubrikoCreator.foundation.EditorMutation
import com.pandulapeter.kubrikoCreator.scenes.SceneDocument
import kotlinx.coroutines.withContext
import kotlinx.serialization.KSerializer
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.Transient

/**
 * Changes what a member of the cast is, leaving what isn't given as it is. One given another Actor type is of it in every Scene
 * too, where it stands, and keeps only the values the new type has a Property for.
 */
@OptIn(EditorMutation::class)
public object SetCastMemberDetails : WriteCommand<SetCastMemberDetails.Input> {
    override val name: String = "set_cast_member_details"
    override val inputSerializer: KSerializer<Input> = Input.serializer()

    override fun target(context: CommandContext, input: Input): CommandTarget = CommandTarget.CastMember(input.member)

    override fun mergeKey(input: Input): Any? =
        if (input.isTyped && input.actorType == null && input.portrait == null) Triple(input.member, input.title != null, input.description != null) else null

    override fun validate(context: CommandContext, input: Input): Rejection? = context.validateCastMember(input.member)
        ?: input.actorType?.let(context::validateTypeOfCastMember)
        ?: input.portrait?.ifEmpty { null }?.let(context::validateSprite)
        ?: input.actorType?.let { context.validateFitting(input.member, it) }

    /**
     * What the Blocks naming the member called [name] ask of it that [actorType] doesn't have.
     */
    private fun CommandContext.validateFitting(name: String, actorType: String): Rejection? {
        val member = requireCastMember(name)
        if (member.actorType == actorType) return null
        return ProjectRules.brokenByMember(member.copy(actorType = actorType), this).firstOrNull()?.let { Rejection(CommandProblem.CAST_MEMBER_TYPE_NOT_FITTING, name, actorType, it.fileName) }
    }

    override fun retainedBytes(input: Input): Long = retainedBytesOf(input)

    override suspend fun apply(context: CommandContext, input: Input): Applied {
        val member = context.requireCastMember(input.member)
        val changed = member.copy(
            title = if (input.title == null) member.title else input.title.ifBlank { null },
            description = if (input.description == null) member.description else input.description.ifBlank { null },
            portrait = if (input.portrait == null) member.portrait else input.portrait.ifEmpty { null },
        )
        if (input.actorType == null || input.actorType == member.actorType) return context.changeCastMember(changed)
        val scenes = context.scenesWithMemberOfType(member, input.actorType)
        val parts = listOfNotNull(
            replacingCastMember(changed.copy(actorType = input.actorType, values = context.valuesFitting(member, input.actorType))),
            scenes.ifEmpty { null }?.let { Invocation(ReplaceScenes, ReplaceScenes.Input(it)) },
        )
        return CompositeCommand.apply(context, CompositeCommand.Input(parts))
    }

    private fun CommandContext.valuesFitting(member: CastMemberDefinition, actorType: String) =
        member.values.filter { value -> model.family.propertiesOf(actorType).any { it.name == value.name && it::class == value::class } }

    /**
     * The Scenes with [member], its Actor in each being a new one of [actorType] at the same place.
     */
    private suspend fun CommandContext.scenesWithMemberOfType(member: CastMemberDefinition, actorType: String): Map<String, String> {
        val appearance = appearanceOf(actorType)
        return withContext(ioDispatcher) {
            scenesChangedBy { actor ->
                val position = if (SceneDocument.castMemberOf(actor.state) == member.name) SceneDocument.positionOf(actor.state) else null
                if (position == null) {
                    actor
                } else {
                    val state = SceneDocument.blockBuiltState(position.first, position.second, appearance.width, appearance.height)
                    actor.copy(typeId = actorType, state = SceneDocument.withCastMember(state, member.name))
                }
            }
        }
    }

    /**
     * @param isTyped Whether the change is typed, which merges with what was typed into the same field before it, unlike a
     *   choice, each of which is a step.
     */
    @Serializable
    public data class Input(
        @SerialName("member") val member: String,
        @SerialName("actorType") val actorType: String? = null,
        @SerialName("title") val title: String? = null,
        @SerialName("description") val description: String? = null,
        @SerialName("portrait") val portrait: String? = null,
        @Transient val isTyped: Boolean = true,
    )
}
