/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.actors

/**
 * How an Actor type's Actors look, with what it inherits ([ActorTypeFamily.appearanceOf]). What neither a type nor its
 * ancestors set has the values here, which saved projects rely on.
 *
 * @param color As `0xAARRGGBB`.
 */
public data class ActorAppearance(
    val shape: ActorShape = ActorShape.CIRCLE,
    val sprite: String? = null,
    val color: Long = 0xFF6060AA,
    val tintsSprite: Boolean = false,
    val width: Float = 80f,
    val height: Float = 80f,
) {
    /**
     * How Actors that look like this do once [actorType] has its own say.
     */
    public fun with(actorType: ActorTypeDefinition): ActorAppearance = ActorAppearance(
        shape = actorType.shape ?: shape,
        sprite = if (actorType.sprite == null) sprite else actorType.sprite.ifEmpty { null },
        color = actorType.color ?: color,
        tintsSprite = actorType.tintsSprite ?: tintsSprite,
        width = actorType.width ?: width,
        height = actorType.height ?: height,
    )
}
