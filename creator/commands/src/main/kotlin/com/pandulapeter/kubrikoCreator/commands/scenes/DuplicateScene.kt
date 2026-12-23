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

import com.pandulapeter.kubrikoCreator.commands.Applied
import com.pandulapeter.kubrikoCreator.commands.CommandContext
import com.pandulapeter.kubrikoCreator.commands.CommandTarget
import com.pandulapeter.kubrikoCreator.commands.Rejection
import com.pandulapeter.kubrikoCreator.commands.WriteCommand
import kotlinx.coroutines.withContext
import kotlinx.serialization.KSerializer
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * Copies a Scene with everything in it, and its description, under a new name. Not a tool, since an agent copies the
 * Scene's file.
 */
public object DuplicateScene : WriteCommand<DuplicateScene.Input> {
    override val name: String = "duplicate_scene"
    override val inputSerializer: KSerializer<Input> = Input.serializer()

    override fun target(context: CommandContext, input: Input): CommandTarget? = CommandTarget.Scene(input.newName)

    override fun targets(context: CommandContext, input: Input): Set<CommandTarget> = sceneTargets(input.newName)

    override fun validate(context: CommandContext, input: Input): Rejection? =
        context.validateScene(input.scene) ?: CreateScene.validateRestoring(context, CreateScene.Input(input.newName))

    override fun retainedBytes(input: Input): Long = 0

    override suspend fun apply(context: CommandContext, input: Input): Applied {
        val (content, description) = withContext(context.ioDispatcher) { context.scenes.read(input.scene) to context.scenes.descriptions.of(input.scene) }
        if (content == null) return Applied.failed(context.missingScene(input.scene))
        return CreateScene.apply(context, CreateScene.Input(input.newName, content, description))
    }

    @Serializable
    public data class Input(
        @SerialName("scene") val scene: String,
        @SerialName("newName") val newName: String,
    )
}
