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

import com.pandulapeter.kubrikoCreator.actors.FollowedType
import com.pandulapeter.kubrikoCreator.commands.Applied
import com.pandulapeter.kubrikoCreator.commands.CommandContext
import com.pandulapeter.kubrikoCreator.commands.CommandTarget
import com.pandulapeter.kubrikoCreator.commands.Rejection
import com.pandulapeter.kubrikoCreator.commands.WriteCommand
import com.pandulapeter.kubrikoCreator.commands.keepingTypes
import com.pandulapeter.kubrikoCreator.foundation.EditorMutation
import kotlinx.serialization.KSerializer
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@OptIn(EditorMutation::class)
public object SetMovement : WriteCommand<SetMovement.Input> {
    override val name: String = "set_movement"
    override val inputSerializer: KSerializer<Input> = Input.serializer()

    override fun target(context: CommandContext, input: Input): CommandTarget? = CommandTarget.BlockType(input.actorType)

    override fun validate(context: CommandContext, input: Input): Rejection? = context.validateActorType(input.actorType)

    override fun followed(input: Input, type: FollowedType): Input? = input.copy(actorType = type.now.name)

    override fun retainedBytes(input: Input): Long = 0

    override suspend fun apply(context: CommandContext, input: Input): Applied = context.keepingTypes {
        val definition = context.requireActorType(input.actorType)
        context.requireBlockTypes.put(
            definition.copy(
                staysInsideScene = input.staysInsideScene ?: definition.staysInsideScene,
                isSolid = input.isSolid ?: definition.isSolid.takeUnless { input.inheritsSolid },
                sleepsFarAway = input.sleepsFarAway ?: definition.sleepsFarAway.takeUnless { input.inheritsSleeping },
                staysBetweenScenes = input.staysBetweenScenes ?: definition.staysBetweenScenes.takeUnless { input.inheritsStaying },
            ),
        )
    }

    /**
     * @param inheritsSolid Whether the Actor type is solid only as its parent is again, unless [isSolid] is given too.
     * @param inheritsSleeping Whether its Actors sleep far off screen only as its parent's do again, unless [sleepsFarAway] is given too.
     * @param inheritsStaying Whether its Actors stay when the Scene changes only as its parent's do again, unless [staysBetweenScenes] is given too.
     */
    @Serializable
    public data class Input(
        @SerialName("actorType") val actorType: String,
        @SerialName("staysInsideScene") val staysInsideScene: Boolean? = null,
        @SerialName("isSolid") val isSolid: Boolean? = null,
        @SerialName("inheritsSolid") val inheritsSolid: Boolean = false,
        @SerialName("sleepsFarAway") val sleepsFarAway: Boolean? = null,
        @SerialName("inheritsSleeping") val inheritsSleeping: Boolean = false,
        @SerialName("staysBetweenScenes") val staysBetweenScenes: Boolean? = null,
        @SerialName("inheritsStaying") val inheritsStaying: Boolean = false,
    )
}
