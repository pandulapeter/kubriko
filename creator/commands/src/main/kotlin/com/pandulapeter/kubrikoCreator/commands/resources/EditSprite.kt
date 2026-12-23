/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.commands.resources

import com.pandulapeter.kubrikoCreator.commands.Applied
import com.pandulapeter.kubrikoCreator.commands.CommandContext
import com.pandulapeter.kubrikoCreator.commands.CommandProblem
import com.pandulapeter.kubrikoCreator.commands.CommandTarget
import com.pandulapeter.kubrikoCreator.commands.Rejection
import com.pandulapeter.kubrikoCreator.commands.WriteCommand
import com.pandulapeter.kubrikoCreator.commands.actorTypes.validateSprite
import com.pandulapeter.kubrikoCreator.sprites.SpriteSheet
import com.pandulapeter.kubrikoCreator.sprites.pixels.CanvasAnchor
import com.pandulapeter.kubrikoCreator.sprites.pixels.PixelImage
import com.pandulapeter.kubrikoCreator.sprites.pixels.PixelOperations
import com.pandulapeter.kubrikoCreator.sprites.pixels.SpriteFrames
import kotlinx.serialization.KSerializer
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

public object EditSprite : WriteCommand<EditSprite.Input> {
    override val name: String = "edit_sprite"
    override val inputSerializer: KSerializer<Input> = Input.serializer()

    override fun target(context: CommandContext, input: Input): CommandTarget = CommandTarget.Project

    override fun validate(context: CommandContext, input: Input): Rejection? = context.validateSprite(input.sprite)
        ?: context.validateFrame(input.sprite, input.frame)
        ?: validateOperation(input.operation)

    /**
     * Why [operation] can't be applied to any sprite, whatever its size: a canvas or a scale out of bounds.
     */
    public fun validateOperation(operation: Operation): Rejection? = when (operation) {
        is Operation.ResizeCanvas -> Rejection(SpriteProblem.SPRITE_SIZE_INVALID, MAXIMUM_SIZE.toString()).takeIf { operation.width !in 1..MAXIMUM_SIZE || operation.height !in 1..MAXIMUM_SIZE }
        is Operation.Scale -> Rejection(SpriteProblem.SPRITE_SCALE_INVALID, MAXIMUM_SCALE.toString()).takeIf { operation.factor !in 1..MAXIMUM_SCALE }
        is Operation.Flip, is Operation.Rotate, is Operation.Shift -> null
    }

    override fun retainedBytes(input: Input): Long = 0

    override suspend fun apply(context: CommandContext, input: Input): Applied = context.editSpriteImage(input.sprite) { frames ->
        edited(frames, input.sprite, input.operation, input.frame)
    }

    /**
     * [frames] of the sprite at [sprite] with [operation] applied to frame [frame], or to each of them for null, as this
     * command applies it (the sprite editor applies it to what it holds the same way), or why it can't be.
     */
    public fun edited(frames: SpriteFrames, sprite: String, operation: Operation, frame: Int?): SpriteEdit {
        validateOperation(operation)?.let { return SpriteEdit.Rejected(it) }
        frameMissingFrom(frames, sprite, frame)?.let { return SpriteEdit.Rejected(it) }
        val (frameWidth, frameHeight) = operation.sizeOf(frames.frameWidth, frames.frameHeight)
        val columns = frames.sheet?.let { minOf(it.framesPerRow, it.frameCount) } ?: 1
        val rows = frames.sheet?.rowCount ?: 1
        // Checked before any pixel is touched, so a slip of a scale can't build an image too large to hold.
        if (frameWidth.toLong() * columns > MAXIMUM_SIZE || frameHeight.toLong() * rows > MAXIMUM_SIZE) {
            return SpriteEdit.Rejected(Rejection(SpriteProblem.SPRITE_SIZE_INVALID, MAXIMUM_SIZE.toString()))
        }
        return frames.mapped(frame, origin = operation::originOf, operation = operation::applyTo)?.let(SpriteEdit::Edited)
            ?: SpriteEdit.Rejected(Rejection(SpriteProblem.SPRITE_FRAME_SIZE_ALONE))
    }

    /**
     * How large a sprite's image may grow, so a slip of a scale or a canvas size can't make one too large to load.
     */
    public const val MAXIMUM_SIZE: Int = 4096
    /**
     * How many pixels across one may become at most in one scale.
     */
    public const val MAXIMUM_SCALE: Int = 16

    @Serializable
    public data class Input(
        @SerialName("sprite") val sprite: String,
        @SerialName("operation") val operation: Operation,
        @SerialName("frame") val frame: Int? = null,
    )

    /**
     * What [EditSprite] does to a frame.
     */
    @Serializable
    public sealed interface Operation {
        public fun applyTo(image: PixelImage): PixelImage

        /**
         * The width and height a frame of [width] by [height] pixels has once this is applied to it.
         */
        public fun sizeOf(width: Int, height: Int): Pair<Int, Int> = width to height

        /**
         * Where [sheet]'s origin goes when this is applied to every frame, following the pixels around it.
         */
        public fun originOf(sheet: SpriteSheet): Pair<Int?, Int?> = sheet.originX to sheet.originY

        @Serializable
        @SerialName("flip")
        public data class Flip(
            @SerialName("isVertical") val isVertical: Boolean = false,
        ) : Operation {
            override fun applyTo(image: PixelImage): PixelImage = if (isVertical) PixelOperations.flippedVertically(image) else PixelOperations.flippedHorizontally(image)

            override fun originOf(sheet: SpriteSheet): Pair<Int?, Int?> = if (isVertical) {
                sheet.originX to sheet.originY?.let { sheet.frameHeight - it }
            } else {
                sheet.originX?.let { sheet.frameWidth - it } to sheet.originY
            }
        }

        @Serializable
        @SerialName("rotate")
        public data class Rotate(
            @SerialName("isClockwise") val isClockwise: Boolean = true,
        ) : Operation {
            override fun applyTo(image: PixelImage): PixelImage = PixelOperations.rotated(image, isClockwise)

            override fun sizeOf(width: Int, height: Int): Pair<Int, Int> = height to width

            /**
             * Each coordinate comes from the other one turned, and stays unset (the middle) when that one is.
             */
            override fun originOf(sheet: SpriteSheet): Pair<Int?, Int?> = if (isClockwise) {
                sheet.originY?.let { sheet.frameHeight - it } to sheet.originX
            } else {
                sheet.originY to sheet.originX?.let { sheet.frameWidth - it }
            }
        }

        @Serializable
        @SerialName("shift")
        public data class Shift(
            @SerialName("x") val x: Int = 0,
            @SerialName("y") val y: Int = 0,
        ) : Operation {
            override fun applyTo(image: PixelImage): PixelImage = PixelOperations.shifted(image, x, y)
        }

        @Serializable
        @SerialName("resizeCanvas")
        public data class ResizeCanvas(
            @SerialName("width") val width: Int,
            @SerialName("height") val height: Int,
            @SerialName("anchor") val anchor: CanvasAnchor = CanvasAnchor.CENTER,
        ) : Operation {
            override fun applyTo(image: PixelImage): PixelImage = PixelOperations.resizedCanvas(image, width, height, anchor)

            override fun sizeOf(width: Int, height: Int): Pair<Int, Int> = this.width to this.height

            override fun originOf(sheet: SpriteSheet): Pair<Int?, Int?> =
                sheet.originX?.let { it + anchor.offsetAcross(width - sheet.frameWidth) } to sheet.originY?.let { it + anchor.offsetDown(height - sheet.frameHeight) }
        }

        @Serializable
        @SerialName("scale")
        public data class Scale(
            @SerialName("factor") val factor: Int,
        ) : Operation {
            override fun applyTo(image: PixelImage): PixelImage = PixelOperations.scaled(image, factor)

            override fun sizeOf(width: Int, height: Int): Pair<Int, Int> = (width.toLong() * factor).coerceAtMost(Int.MAX_VALUE.toLong()).toInt() to
                (height.toLong() * factor).coerceAtMost(Int.MAX_VALUE.toLong()).toInt()

            override fun originOf(sheet: SpriteSheet): Pair<Int?, Int?> = sheet.originX?.let { it * factor } to sheet.originY?.let { it * factor }
        }
    }
}
