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

import com.pandulapeter.kubrikoCreator.actors.ActorShape
import com.pandulapeter.kubrikoCreator.actors.ActorTypeDefinition
import com.pandulapeter.kubrikoCreator.actors.ActorTypeFamily
import com.pandulapeter.kubrikoCreator.actors.SpriteFiles
import com.pandulapeter.kubrikoCreator.sprites.SpriteSheet
import com.pandulapeter.kubrikoCreator.sprites.sheetOf
import java.io.File

/**
 * How a block-built Actor type's Actors look, which is known without compiling it: what the Scene editor draws them
 * with ([PreviewActor]) while a change to the type is being compiled.
 *
 * @param color As `0xAARRGGBB`, for Actors whose state has no color of their own.
 * @param width The size of an Actor whose state has none, as a newly placed one gets it.
 * @param isSprite Whether the type is drawn as a sprite rather than its shape, as its generated class decides it (a
 *   sprite with a resource accessor), whether or not its image is there.
 * @param spriteFile The sprite's image, or null while it isn't there (the Actors draw nothing then, as in the game).
 * @param sheet How the sprite is cut into frames, if it is: the Actors show its first frame.
 * @param tintsSprite Whether the sprite is multiplied by the Actor's color.
 */
public data class ActorTypeLook(
    val shape: ActorShape,
    val color: Long,
    val width: Float,
    val height: Float,
    val spriteFile: File? = null,
    val isSprite: Boolean = spriteFile != null,
    val sheet: SpriteSheet? = null,
    val tintsSprite: Boolean = false,
) {
    public companion object {

        /**
         * The looks of [actorTypes] by their names, with sprites found among [spriteFiles] (by their path), cut into frames
         * as [spriteSheets] say (by their names).
         */
        public fun of(
            actorTypes: List<ActorTypeDefinition>,
            spriteFiles: Map<String, File>,
            spriteSheets: Map<String, SpriteSheet> = emptyMap(),
        ): Map<String, ActorTypeLook> {
            val family = ActorTypeFamily(actorTypes)
            return actorTypes.associate { type ->
                val appearance = family.appearanceOf(type.name)
                type.name to ActorTypeLook(
                    shape = appearance.shape,
                    color = appearance.color,
                    width = appearance.width,
                    height = appearance.height,
                    spriteFile = appearance.sprite?.let(spriteFiles::get),
                    isSprite = appearance.sprite?.let(SpriteFiles::accessorOf) != null,
                    sheet = spriteSheets.sheetOf(appearance),
                    tintsSprite = appearance.tintsSprite,
                )
            }
        }

        /**
         * The looks in [current] that the classes built from [built] don't draw yet: the changed ones and the new ones.
         */
        internal fun previewsOf(current: Map<String, ActorTypeLook>, built: Map<String, ActorTypeLook>) = current.filter { (name, look) -> built[name] != look }
    }
}
