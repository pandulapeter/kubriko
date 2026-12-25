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

import com.pandulapeter.kubrikoCreator.actors.AudioFiles
import com.pandulapeter.kubrikoCreator.actors.FontFiles
import com.pandulapeter.kubrikoCreator.actors.ResourceKind
import com.pandulapeter.kubrikoCreator.actors.SpriteFiles
import com.pandulapeter.kubrikoCreator.commands.CommandContext
import com.pandulapeter.kubrikoCreator.commands.LookupProblem
import com.pandulapeter.kubrikoCreator.commands.Rejection
import com.pandulapeter.kubrikoCreator.commands.SimilarNames
import com.pandulapeter.kubrikoCreator.commands.resources.gameResourcePaths

/**
 * Why an Actor type can't be drawn as [sprite]: it isn't an image of the game's own resources, where the generated code
 * looks it up.
 */
internal fun CommandContext.validateSprite(sprite: String): Rejection? = validateSpriteAmong(sprite, drawableSprites())

/**
 * The images Actor types can be drawn as, or null if they aren't known.
 */
internal fun CommandContext.drawableSprites(): List<String>? = gameResourcePaths(ResourceKind.SPRITE)?.filter { SpriteFiles.accessorOf(it) != null }

/**
 * [validateSprite] with the images there are, [sprites], given.
 */
internal fun validateSpriteAmong(sprite: String, sprites: List<String>?): Rejection? = if (SpriteFiles.accessorOf(sprite) == null || sprites?.contains(sprite) == false) {
    SimilarNames.rejection(LookupProblem.SPRITE_MISSING, LookupProblem.SPRITE_MISSING_SIMILAR, sprite, sprites.orEmpty(), sprite)
} else {
    null
}

/**
 * Why a text can't be drawn in [font]: it isn't a font file of the game's own resources, where the generated code looks
 * it up.
 */
internal fun CommandContext.validateFont(font: String): Rejection? = validateFontAmong(font, gameResourcePaths(ResourceKind.FONT))

/**
 * [validateFont] with the font files there are, [fonts], given.
 */
internal fun validateFontAmong(font: String, fonts: List<String>?): Rejection? = if (FontFiles.accessorOf(font) == null || fonts?.contains(font) == false) {
    SimilarNames.rejection(LookupProblem.FONT_MISSING, LookupProblem.FONT_MISSING_SIMILAR, font, fonts.orEmpty(), font)
} else {
    null
}

/**
 * Why a Block can't play the sound at [path], if this project has none there.
 */
internal fun AudioFiles.missingSound(path: String) = path.takeIf { it !in sounds }?.let {
    SimilarNames.rejection(LookupProblem.SOUND_MISSING, LookupProblem.SOUND_MISSING_SIMILAR, it, sounds, it)
}

/**
 * Why a Block can't play the music at [path], if this project has none there.
 */
internal fun AudioFiles.missingMusic(path: String) = path.takeIf { it !in music }?.let {
    SimilarNames.rejection(LookupProblem.MUSIC_MISSING, LookupProblem.MUSIC_MISSING_SIMILAR, it, music, it)
}
