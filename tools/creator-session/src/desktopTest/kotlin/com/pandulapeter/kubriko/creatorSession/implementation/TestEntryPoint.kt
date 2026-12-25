/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubriko.creatorSession.implementation

import com.pandulapeter.kubriko.Kubriko
import com.pandulapeter.kubriko.actor.Actor
import com.pandulapeter.kubriko.actor.body.BoxBody
import com.pandulapeter.kubriko.actor.traits.Positionable
import com.pandulapeter.kubriko.creator.CreatorEntryPoint
import com.pandulapeter.kubriko.helpers.extensions.sceneUnit
import com.pandulapeter.kubriko.types.SceneOffset
import com.pandulapeter.kubriko.types.SceneSize

/**
 * The entry point of a game running [instances], whose [Guard]s tell what they are doing.
 */
internal class TestEntryPoint(var instances: List<Kubriko>? = emptyList()) : CreatorEntryPoint {
    var descriptionCount = 0
        private set

    override fun createSerializationManager() = throw UnsupportedOperationException()

    override fun getRunningInstances() = instances

    /**
     * What the game tells about an instance.
     */
    var told: (Kubriko) -> Map<String, String>? = { null }

    override fun describeGame(instance: Kubriko) = told(instance)

    override fun describeActor(actor: Actor): Map<String, String>? {
        descriptionCount++
        return (actor as? Guard)?.describe()
    }
}

/**
 * An Actor at [x], 0 in [state], which [rule] decided. Every one equals every other.
 */
internal class Guard(x: Float = 0f, var state: String? = "idle", var rule: Int? = null) : Positionable {
    override val body = BoxBody(initialPosition = SceneOffset(x.sceneUnit, 0f.sceneUnit), initialSize = SceneSize(20f.sceneUnit, 20f.sceneUnit))

    fun describe() = listOfNotNull(state?.let { CreatorEntryPoint.ACTOR_STATE to it }, rule?.let { CreatorEntryPoint.ACTOR_RULE to it.toString() }).toMap()

    override fun equals(other: Any?) = other is Guard && other.body.position == body.position

    override fun hashCode() = 0
}
