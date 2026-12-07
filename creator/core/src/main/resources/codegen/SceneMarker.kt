/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.sceneRuntime.generated

import com.pandulapeter.kubriko.actor.body.PointBody
import com.pandulapeter.kubriko.sceneEditor.Editable
import com.pandulapeter.kubriko.sceneEditor.EditableMetadata
import com.pandulapeter.kubriko.sceneEditor.Exposed
import com.pandulapeter.kubriko.serialization.Serializable
import com.pandulapeter.kubriko.serialization.typeSerializers.SerializablePointBody
import kotlinx.serialization.SerialName
import kotlinx.serialization.json.Json

/**
 * A named point a Scene places, which the moving Blocks can take as a place. The game draws nothing for it: only the Scene
 * editor shows it.
 */
class SceneMarker private constructor(state: State) : Editable<SceneMarker> {
    override val body = state.body

    /**
     * The name the Blocks look for it by. Several Markers may share one, and one without a name is never found.
     */
    @set:Exposed(name = "actorName")
    var actorName: String = state.actorName

    /**
     * Whether it left the Scene, so a Block that went to it lets go.
     */
    var isRemoved = false
        private set

    override fun onRemoved() {
        isRemoved = true
    }

    override fun save() = State(
        body = body,
        actorName = actorName,
    )

    @kotlinx.serialization.Serializable
    data class State(
        @SerialName("body") val body: SerializablePointBody = PointBody(),
        @SerialName("actorName") val actorName: String = "",
    ) : Serializable.State<SceneMarker> {

        override fun restore() = SceneMarker(this)

        override fun serialize() = Json.encodeToString(this)
    }

    companion object {
        val metadata = EditableMetadata.create<SceneMarker, State>(typeId = "SceneMarker") { position ->
            State(body = PointBody(initialPosition = position))
        }

        /**
         * The Marker among [markers] named [name] nearest to ([x], [y]) that is still in the Scene, or null if there is none
         * (or [name] is empty).
         */
        fun nearest(markers: List<SceneMarker>, name: String, x: Float, y: Float): SceneMarker? {
            if (name.isEmpty()) return null
            var nearest: SceneMarker? = null
            var nearestDistanceSquared = Float.MAX_VALUE
            for (index in markers.indices) {
                val marker = markers[index]
                if (marker.isRemoved || marker.actorName != name) continue
                val dx = marker.body.position.x.raw - x
                val dy = marker.body.position.y.raw - y
                val distanceSquared = dx * dx + dy * dy
                if (distanceSquared < nearestDistanceSquared) {
                    nearest = marker
                    nearestDistanceSquared = distanceSquared
                }
            }
            return nearest
        }
    }
}
