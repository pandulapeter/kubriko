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
import com.pandulapeter.kubrikoCreator.actors.HexColorSerializer
import com.pandulapeter.kubrikoCreator.actors.SpriteFiles
import com.pandulapeter.kubrikoCreator.commands.Applied
import com.pandulapeter.kubrikoCreator.commands.CommandContext
import com.pandulapeter.kubrikoCreator.commands.CommandTarget
import com.pandulapeter.kubrikoCreator.commands.Descriptions
import com.pandulapeter.kubrikoCreator.commands.Invocation
import com.pandulapeter.kubrikoCreator.commands.Rejection
import com.pandulapeter.kubrikoCreator.commands.WriteCommand
import com.pandulapeter.kubrikoCreator.foundation.EditorMutation
import com.pandulapeter.kubrikoCreator.schema.Description
import com.pandulapeter.kubrikoCreator.sprites.sheetOfSprite
import kotlinx.coroutines.withContext
import kotlinx.serialization.KSerializer
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@OptIn(EditorMutation::class)
public object SetAppearance : WriteCommand<SetAppearance.Input> {
    override val name: String = "set_appearance"
    override val description: String = "Changes how the Actors of a block-built Actor type look. Properties left out stay as they are. " +
        "Choosing a sprite also sets the size to the image's (a frame's, for one cut into frames), unless a width or height is given."
    override val inputSerializer: KSerializer<Input> = Input.serializer()

    override fun target(context: CommandContext, input: Input): CommandTarget? = CommandTarget.BlockType(input.actorType)

    override fun validate(context: CommandContext, input: Input): Rejection? = context.validateActorType(input.actorType) ?: run {
        val appearance = context.appearanceOf(input.actorType)
        input.sprite?.ifEmpty { null }?.let { context.validateSprite(it) } ?: validateSize(input.width ?: appearance.width, input.height ?: appearance.height)
    }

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

    override fun mergeKey(input: Input): Any? = listOf(input.actorType, input.shape != null, input.sprite != null, input.color != null, input.tintsSprite != null, input.width != null, input.height != null, input.inherited)

    @Serializable
    public data class Input(
        @Description(Descriptions.ACTOR_TYPE_NAME)
        @SerialName("actorType") val actorType: String,
        @Description("The shape its Actors are drawn as, and of their collision mask.")
        @SerialName("shape") val shape: ActorShape? = null,
        @Description("The image its Actors are drawn as instead of the shape, by its path from composeResources (drawable/ball.png), or an empty text to draw the shape again.")
        @SerialName("sprite") val sprite: String? = null,
        @Description("The color its Actors are drawn with, as #RRGGBB, or #AARRGGBB when it isn't opaque.")
        @SerialName("color") @Serializable(with = HexColorSerializer::class) val color: Long? = null,
        @Description("Whether its sprite is drawn tinted with its color (multiplied by it, so white leaves it as it is).")
        @SerialName("tintsSprite") val tintsSprite: Boolean? = null,
        @Description("The width of a newly placed Actor, in scene units.")
        @SerialName("width") val width: Float? = null,
        @Description("The height of a newly placed Actor, in scene units.")
        @SerialName("height") val height: Float? = null,
        @Description("What to take from the parent again, unless it is given here.")
        @SerialName("inherited") val inherited: List<AppearancePart> = emptyList(),
    )
}
