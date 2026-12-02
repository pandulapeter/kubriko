/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.sceneRuntime
import androidx.compose.ui.InternalComposeUiApi
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.platform.registerSkikoComposeImplementation
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import com.pandulapeter.kubriko.actor.looks.EllipseLook
import com.pandulapeter.kubriko.actor.looks.RectangleLook
import com.pandulapeter.kubriko.actor.looks.SpriteLook
import com.pandulapeter.kubriko.helpers.extensions.sceneUnit
import com.pandulapeter.kubriko.types.Scale
import com.pandulapeter.kubriko.types.SceneOffset
import com.pandulapeter.kubriko.types.SceneSize
import com.pandulapeter.kubrikoCreator.actors.ActorShape
import com.pandulapeter.kubrikoCreator.scenes.ActorStateEdits
import com.pandulapeter.kubrikoCreator.scenes.SceneDocument
import com.pandulapeter.kubrikoCreator.sprites.SpriteSheet
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertSame

@OptIn(InternalComposeUiApi::class)
class PreviewActorTest {
    init {
        registerSkikoComposeImplementation()
    }

    private val look = ActorTypeLook(ActorShape.RECTANGLE, color = 0xFFE0605A, width = 100f, height = 36f)

    @Test
    fun theBodyAndColorComeFromTheActorsState() {
        val state = ActorStateEdits.withChanges(
            SceneDocument.blockBuiltState(10f, 20f, 40f, 30f),
            ActorStateEdits.Changes(rotationInDegrees = 90f, scaleHorizontal = 2f, scaleVertical = 3f, color = 0xFF00FF00),
        )!!
        val actor = PreviewActor(state, look)
        assertEquals(SceneOffset(10f.sceneUnit, 20f.sceneUnit), actor.body.position)
        assertEquals(SceneSize(40f.sceneUnit, 30f.sceneUnit), actor.body.size)
        assertEquals(SceneOffset(20f.sceneUnit, 15f.sceneUnit), actor.body.pivot)
        assertEquals(Scale(2f, 3f), actor.body.scale)
        assertEquals((Math.PI / 2).toFloat(), actor.body.rotation.raw, 1e-6f)
        assertEquals(Color(0xFF00FF00), actor.color)
    }

    @Test
    fun whatTheStateLeavesOutComesFromTheLook() {
        val actor = PreviewActor("{}", look)
        assertEquals(SceneOffset.Zero, actor.body.position)
        assertEquals(SceneSize(100f.sceneUnit, 36f.sceneUnit), actor.body.size)
        assertEquals(SceneOffset(50f.sceneUnit, 18f.sceneUnit), actor.body.pivot)
        assertEquals(Color(0xFFE0605A), actor.color)
    }

    @Test
    fun itIsDrawnThroughTheLookTheGeneratedClassHas() {
        val state = ActorStateEdits.withChanges(SceneDocument.blockBuiltState(0f, 0f, 40f, 30f), ActorStateEdits.Changes(color = 0xFF00FF00))!!
        assertEquals(Color(0xFF00FF00), assertIs<RectangleLook>(PreviewActor(state, look).look).color)
        assertEquals(Color(0xFFE0605A), assertIs<EllipseLook>(PreviewActor("{}", look.copy(shape = ActorShape.CIRCLE)).look).color)
        val sprite = ImageBitmap(4, 2)
        val spriteLook = assertIs<SpriteLook>(PreviewActor("{}", look.copy(spriteFile = File("ball.png"), isSprite = true), sprite).look)
        assertSame(sprite, spriteLook.texture)
        assertEquals(FilterQuality.None, spriteLook.filterQuality)
        assertEquals(Color.White, spriteLook.tint)
        assertNull(assertIs<SpriteLook>(PreviewActor("{}", look.copy(isSprite = true)).look).texture, "nothing is drawn while the image is missing, as in the game")
    }

    @Test
    fun aSpriteCutIntoFramesShowsItsFirstFrameTintedAsTheGameTintsIt() {
        val sprite = ImageBitmap(32, 8)
        val sheet = SpriteSheet(frameWidth = 8, frameHeight = 8, frameCount = 4, framesPerRow = 4)
        val state = ActorStateEdits.withChanges(SceneDocument.blockBuiltState(0f, 0f, 40f, 30f), ActorStateEdits.Changes(color = 0xFF00FF00))!!
        val spriteLook = assertIs<SpriteLook>(PreviewActor(state, look.copy(isSprite = true, sheet = sheet, tintsSprite = true), sprite).look)
        assertEquals(IntOffset.Zero, spriteLook.srcOffset)
        assertEquals(IntSize(8, 8), spriteLook.srcSize)
        assertEquals(Color(0xFF00FF00), spriteLook.tint)
        assertEquals(IntSize.Zero, assertIs<SpriteLook>(PreviewActor("{}", look.copy(isSprite = true), sprite).look).srcSize)
    }

    @Test
    fun aSpriteWithAnOriginTurnsAroundItWhateverPivotTheStateHas() {
        val sheet = SpriteSheet(frameWidth = 8, frameHeight = 8, frameCount = 1, framesPerRow = 1, originX = 2, originY = 8)
        val state = ActorStateEdits.withChanges(SceneDocument.blockBuiltState(0f, 0f, 40f, 30f), ActorStateEdits.Changes(width = 40f, height = 30f))!!
        assertEquals(SceneOffset(10f.sceneUnit, 30f.sceneUnit), PreviewActor(state, look.copy(isSprite = true, sheet = sheet)).body.pivot)
        assertEquals(SceneOffset(20f.sceneUnit, 15f.sceneUnit), PreviewActor(state, look.copy(isSprite = true, sheet = sheet.copy(originX = null, originY = null))).body.pivot)
    }

    @Test
    fun savingKeepsTheStateWithThePositionTheActorWasMovedTo() {
        val actor = PreviewActor(SceneDocument.blockBuiltState(10f, 20f, 40f, 30f), look)
        actor.body.position = SceneOffset(5f.sceneUnit, 6f.sceneUnit)
        assertEquals(SceneDocument.positionOf(SceneDocument.blockBuiltState(5f, 6f, 40f, 30f)), SceneDocument.positionOf(actor.save().serialize()))
    }
}
