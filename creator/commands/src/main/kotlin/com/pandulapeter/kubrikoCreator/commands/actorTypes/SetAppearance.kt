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

import com.pandulapeter.kubrikoCreator.actors.ActorShape
import com.pandulapeter.kubrikoCreator.actors.ActorTypeDefinition
import com.pandulapeter.kubrikoCreator.actors.FollowedType
import com.pandulapeter.kubrikoCreator.actors.HexColorSerializer
import com.pandulapeter.kubrikoCreator.actors.SpriteFiles
import com.pandulapeter.kubrikoCreator.commands.Applied
import com.pandulapeter.kubrikoCreator.commands.CommandContext
import com.pandulapeter.kubrikoCreator.commands.CommandTarget
import com.pandulapeter.kubrikoCreator.commands.Invocation
import com.pandulapeter.kubrikoCreator.commands.Rejection
import com.pandulapeter.kubrikoCreator.commands.WriteCommand
import com.pandulapeter.kubrikoCreator.foundation.EditorMutation
import com.pandulapeter.kubrikoCreator.sprites.sheetOfSprite
import kotlinx.coroutines.withContext
import kotlinx.serialization.KSerializer
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.Transient

@OptIn(EditorMutation::class)
public object SetAppearance : WriteCommand<SetAppearance.Input> {
    override val name: String = "set_appearance"
    override val inputSerializer: KSerializer<Input> = Input.serializer()

    override fun target(context: CommandContext, input: Input): CommandTarget? = CommandTarget.BlockType(input.actorType)

    override fun validate(context: CommandContext, input: Input): Rejection? = context.validateActorType(input.actorType) ?: run {
        val appearance = context.appearanceOf(input.actorType)
        input.sprite?.ifEmpty { null }?.let { context.validateSprite(it) } ?: validateSize(input.width ?: appearance.width, input.height ?: appearance.height)
    }

    override fun validateRestoring(context: CommandContext, input: Input): Rejection? = context.validateActorType(input.actorType)

    override fun followed(input: Input, type: FollowedType): Input? = input.copy(actorType = type.now.name)

    override fun retainedBytes(input: Input): Long = 0

    override suspend fun apply(context: CommandContext, input: Input): Applied {
        val definition = context.requireActorType(input.actorType)
        val sprite = input.sprite?.ifEmpty { null }
        val spriteSize = if (sprite != null && sprite != context.appearanceOf(input.actorType).sprite && input.width == null && input.height == null && AppearancePart.SIZE !in input.inherited) {
            context.sizeOfSprite(sprite)
        } else {
            null
        }
        val width = input.width ?: spriteSize?.first?.toFloat()
        val height = input.height ?: spriteSize?.second?.toFloat()
        val followsSprite = AppearancePart.SPRITE in input.inherited && definition.sprite?.ifEmpty { null }?.let { context.sizeOfSprite(it) }
            ?.let { (width, height) -> definition.width == width.toFloat() && definition.height == height.toFloat() } == true
        val inherited = if (followsSprite) input.inherited + AppearancePart.SIZE else input.inherited
        fun <T> partOf(part: AppearancePart, own: T?) = own.takeIf { part !in inherited }
        val drawn = if (input.sprite?.isEmpty() == true) definition.withoutSprite() else definition.copy(sprite = input.sprite ?: partOf(AppearancePart.SPRITE, definition.sprite))
        context.requireBlockTypes.put(
            drawn.copy(
                shape = input.shape ?: partOf(AppearancePart.SHAPE, definition.shape),
                color = input.color ?: partOf(AppearancePart.COLOR, definition.color),
                tintsSprite = input.tintsSprite ?: partOf(AppearancePart.SPRITE, definition.tintsSprite),
                width = width ?: partOf(AppearancePart.SIZE, definition.width),
                height = height ?: partOf(AppearancePart.SIZE, definition.height),
            ),
        )
        return Applied(inverse = Invocation(SetAppearance, inverseOf(input, definition)))
    }

    /**
     * The size choosing [sprite] gives an Actor type: its image's, or a frame's for one cut into frames.
     */
    private suspend fun CommandContext.sizeOfSprite(sprite: String): Pair<Int, Int>? {
        val imageSize = spriteFiles()?.files?.get(sprite)?.let { file -> withContext(ioDispatcher) { SpriteFiles.sizeOf(file) } }
        // A sheet that no longer fits its image (one replaced outside Kubriko Creator) says nothing about its size.
        return spriteFolders.state.value.sheets.sheetOfSprite(sprite)
            ?.takeIf { sheet -> imageSize == null || sheet.problemWithImage(imageSize.first, imageSize.second) == null }
            ?.let { it.frameWidth to it.frameHeight }
            ?: imageSize
    }

    /**
     * Gives back every part [input] changes as [definition] has it, the size with the sprite, which it may follow.
     */
    private fun inverseOf(input: Input, definition: ActorTypeDefinition): Input {
        val changesSprite = input.sprite != null || input.tintsSprite != null || AppearancePart.SPRITE in input.inherited
        val changed = buildList {
            if (input.shape != null || AppearancePart.SHAPE in input.inherited) add(AppearancePart.SHAPE)
            if (input.color != null || AppearancePart.COLOR in input.inherited) add(AppearancePart.COLOR)
            if (changesSprite) add(AppearancePart.SPRITE)
            if (changesSprite || input.width != null || input.height != null || AppearancePart.SIZE in input.inherited) add(AppearancePart.SIZE)
        }
        fun <T> partOf(part: AppearancePart, own: T?) = own.takeIf { part in changed }
        return Input(
            actorType = input.actorType,
            shape = partOf(AppearancePart.SHAPE, definition.shape),
            sprite = partOf(AppearancePart.SPRITE, definition.sprite),
            color = partOf(AppearancePart.COLOR, definition.color),
            tintsSprite = partOf(AppearancePart.SPRITE, definition.tintsSprite),
            width = partOf(AppearancePart.SIZE, definition.width),
            height = partOf(AppearancePart.SIZE, definition.height),
            inherited = changed,
        )
    }

    override fun mergeKey(input: Input): Any? {
        val isChoice = !input.isTyped || input.shape != null || input.sprite != null || input.tintsSprite != null || input.inherited.isNotEmpty()
        return if (isChoice) null else listOf(input.actorType, input.color != null, input.width != null, input.height != null)
    }

    /**
     * @param isTyped Whether the change is typed, which merges with what was typed into the same field before it, unlike a
     *   choice, each of which is a step; the editor says which, and the AI's edits count as typed.
     */
    @Serializable
    public data class Input(
        @SerialName("actorType") val actorType: String,
        @SerialName("shape") val shape: ActorShape? = null,
        @SerialName("sprite") val sprite: String? = null,
        @SerialName("color") @Serializable(with = HexColorSerializer::class) val color: Long? = null,
        @SerialName("tintsSprite") val tintsSprite: Boolean? = null,
        @SerialName("width") val width: Float? = null,
        @SerialName("height") val height: Float? = null,
        @SerialName("inherited") val inherited: List<AppearancePart> = emptyList(),
        @Transient val isTyped: Boolean = true,
    )
}
