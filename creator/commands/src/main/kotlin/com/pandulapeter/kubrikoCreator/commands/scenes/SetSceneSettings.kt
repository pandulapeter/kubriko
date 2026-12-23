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

import com.pandulapeter.kubrikoCreator.actors.HexColorSerializer
import com.pandulapeter.kubrikoCreator.actors.MUSIC_DESCRIPTION
import com.pandulapeter.kubrikoCreator.actors.codegen.SceneSettingsCodeGenerator
import com.pandulapeter.kubrikoCreator.commands.Applied
import com.pandulapeter.kubrikoCreator.commands.CommandContext
import com.pandulapeter.kubrikoCreator.commands.CommandProblem
import com.pandulapeter.kubrikoCreator.commands.CommandTarget
import com.pandulapeter.kubrikoCreator.commands.Invocation
import com.pandulapeter.kubrikoCreator.commands.LookupProblem
import com.pandulapeter.kubrikoCreator.commands.Rejection
import com.pandulapeter.kubrikoCreator.commands.WriteCommand
import com.pandulapeter.kubrikoCreator.scenes.SceneActorEntry
import com.pandulapeter.kubrikoCreator.scenes.SceneDocument
import com.pandulapeter.kubrikoCreator.scenes.SceneSettingsState
import kotlinx.serialization.KSerializer
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

public object SetSceneSettings : WriteCommand<SetSceneSettings.Input> {
    override val name: String = "set_scene_settings"
    override val inputSerializer: KSerializer<Input> = Input.serializer()

    override fun target(context: CommandContext, input: Input): CommandTarget? = CommandTarget.Scene(input.scene)

    override fun validate(context: CommandContext, input: Input): Rejection? = context.validateScene(input.scene) ?: when {
        listOfNotNull(input.x, input.y, input.width, input.height, input.cameraX, input.cameraY).any { !it.isFinite() } -> Rejection(CommandProblem.NUMBER_INVALID)
        listOfNotNull(input.width, input.height).any { it <= 0f } -> Rejection(CommandProblem.SIZE_INVALID)
        !input.music.isNullOrEmpty() && context.audioFiles()?.music?.contains(input.music) == false -> Rejection(LookupProblem.MUSIC_MISSING, input.music)
        else -> input.actorId?.let { validateNewActorId(it, context.readScene(input.scene)) }
    }

    override fun retainedBytes(input: Input): Long = 0

    override suspend fun apply(context: CommandContext, input: Input): Applied {
        val actors = context.readScene(input.scene)
        val index = SceneSettingsState.indexIn(actors)
        val previous = actors.getOrNull(index)?.state
        val state = SceneSettingsState.withChanges(
            state = previous ?: "{}",
            x = input.x,
            y = input.y,
            width = input.width,
            height = input.height,
            backgroundColor = input.backgroundColor,
            cameraX = input.cameraX,
            cameraY = input.cameraY,
            music = input.music,
            fitsView = input.fitsView,
        )
        val settings = SceneActorEntry(SceneSettingsCodeGenerator.SETTINGS_NAME, state, actors.getOrNull(index)?.id ?: input.actorId ?: SceneDocument.newId(actors.map { it.id }))
        if (previous == null) {
            context.writeScene(input.scene, actors + settings)
            return Applied(inverse = Invocation(RemoveActor, RemoveActor.Input(input.scene, settings.id)))
        }
        context.writeScene(input.scene, actors.mapIndexed { actorIndex, actor -> if (actorIndex == index) settings else actor })
        val values = SceneSettingsState.read(previous)
        return Applied(
            inverse = Invocation(
                command = SetSceneSettings,
                input = Input(
                    scene = input.scene,
                    x = input.x?.let { values.x },
                    y = input.y?.let { values.y },
                    width = input.width?.let { values.width },
                    height = input.height?.let { values.height },
                    backgroundColor = input.backgroundColor?.let { values.backgroundColor },
                    cameraX = input.cameraX?.let { values.cameraX },
                    cameraY = input.cameraY?.let { values.cameraY },
                    music = input.music?.let { values.music },
                    fitsView = input.fitsView?.let { values.fitsView },
                ),
            ),
        )
    }

    override fun mergeKey(input: Input): Any? = if (input.music != null || input.fitsView != null) null else listOf(
        input.scene, input.x != null, input.y != null, input.width != null, input.height != null, input.backgroundColor != null, input.cameraX != null, input.cameraY != null,
    )

    @Serializable
    public data class Input(
        @SerialName("scene") val scene: String,
        @SerialName("x") val x: Float? = null,
        @SerialName("y") val y: Float? = null,
        @SerialName("width") val width: Float? = null,
        @SerialName("height") val height: Float? = null,
        @SerialName("backgroundColor") @Serializable(with = HexColorSerializer::class) val backgroundColor: Long? = null,
        @SerialName("cameraX") val cameraX: Float? = null,
        @SerialName("cameraY") val cameraY: Float? = null,
        @SerialName("music") val music: String? = null,
        @SerialName("fitsView") val fitsView: Boolean? = null,
        @SerialName("actorId") val actorId: String? = null,
    )
}
