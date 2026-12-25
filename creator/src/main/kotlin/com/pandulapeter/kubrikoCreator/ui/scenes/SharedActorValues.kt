/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.ui.scenes

import com.pandulapeter.kubrikoCreator.actors.ActorTypeFamily
import com.pandulapeter.kubrikoCreator.actors.PropertyDefinition
import com.pandulapeter.kubrikoCreator.actors.PropertyKind
import com.pandulapeter.kubrikoCreator.sceneRuntime.ActorBodyValues
import com.pandulapeter.kubrikoCreator.scenes.ActorStateEdits
import com.pandulapeter.kubrikoCreator.scenes.SceneActorEntry
import com.pandulapeter.kubrikoCreator.scenes.SceneDocument
import kotlinx.serialization.json.JsonObject

/**
 * The values every one of several selected Actors has, which the inspector shows and changes for all of them at once; a
 * group only some have is null.
 *
 * @param properties The Properties the types of all of them have by the same name and of the same kind, in the order of
 *   the first one's, without those a member of the cast among them has its own values for.
 */
internal data class SharedActorValues(
    val position: Position?,
    val box: Box?,
    val color: SharedValue<Long>?,
    val properties: List<Property>,
) {
    data class Position(val x: SharedValue<Float>, val y: SharedValue<Float>)

    data class Box(
        val width: SharedValue<Float>,
        val height: SharedValue<Float>,
        val rotationInDegrees: SharedValue<Float>,
        val scaleHorizontal: SharedValue<Float>,
        val scaleVertical: SharedValue<Float>,
    )

    /**
     * @param definition The Property, starting with the value the first Actor has.
     * @param isMixed Whether another has a different value.
     */
    data class Property(val definition: PropertyDefinition, val isMixed: Boolean)

    companion object {
        /**
         * What [actors] share, whose types are among [family]'s or written by hand (which share only their bodies).
         */
        fun of(actors: List<SelectedActor>, family: ActorTypeFamily): SharedActorValues {
            val bodies = actors.mapNotNull { it.body }.takeIf { it.size == actors.size && it.isNotEmpty() }
            return SharedActorValues(
                position = bodies?.let { Position(x = it.shared { body -> body.x }, y = it.shared { body -> body.y }) },
                box = bodies?.takeIf { it.all { body -> body.size != null } }?.let {
                    Box(
                        width = it.shared { body -> body.size!!.first },
                        height = it.shared { body -> body.size!!.second },
                        rotationInDegrees = it.shared(ActorBodyValues::rotationInDegrees),
                        scaleHorizontal = it.shared(ActorBodyValues::scaleHorizontal),
                        scaleVertical = it.shared(ActorBodyValues::scaleVertical),
                    )
                },
                color = colorOf(actors, family),
                properties = propertiesOf(actors, family),
            )
        }

        private fun colorOf(actors: List<SelectedActor>, family: ActorTypeFamily): SharedValue<Long>? {
            val typeColors = actors.mapTo(LinkedHashSet()) { it.entry.typeId }.associateWith { typeId ->
                val appearance = family.appearanceOf(typeId)
                if (family.definitionOf(typeId) == null || (appearance.sprite != null && !appearance.tintsSprite)) return null
                appearance.color
            }
            val colors = actors.map { it.state?.let(ActorStateEdits::colorOf) ?: typeColors.getValue(it.entry.typeId) }
            return if (colors.isEmpty()) null else SharedValue(colors.distinct().singleOrNull())
        }

        private fun propertiesOf(actors: List<SelectedActor>, family: ActorTypeFamily): List<Property> {
            val propertiesByType = actors.mapTo(LinkedHashSet()) { it.entry.typeId }.associateWith { typeId -> family.propertiesOf(typeId).associateBy { it.name } }
            // Only the cast changes what a member has of its own.
            val ownNames = actors.mapNotNull { SceneDocument.castMemberOf(it.entry.state)?.let(family.cast::get) }.flatMapTo(HashSet()) { member -> member.values.map { it.name } }
            val common = propertiesByType.values.firstOrNull()?.values.orEmpty().filter { property ->
                property.name !in ownNames && propertiesByType.values.all { other -> other[property.name]?.let(PropertyKind::of) == PropertyKind.of(property) }
            }
            if (common.isEmpty()) return emptyList()
            return common.map { property ->
                val values = actors.map { propertiesByType.getValue(it.entry.typeId).getValue(property.name).startingWith(it.state?.get(property.name)) }
                Property(definition = values.first(), isMixed = values.any { it != values.first() })
            }
        }

        // Zero is added so that -0, which equals 0 to the game, isn't a different value.
        private inline fun List<ActorBodyValues>.shared(valueOf: (ActorBodyValues) -> Float) = SharedValue(map { valueOf(it) + 0f }.distinct().singleOrNull())
    }
}

/**
 * A value several Actors have: [value] if it is the same for all of them, and otherwise null.
 */
internal data class SharedValue<out T : Any>(val value: T?)

/**
 * One of several selected Actors: its [entry] in the Scene and its [body], unless it couldn't be created.
 */
internal class SelectedActor(val entry: SceneActorEntry, val body: ActorBodyValues?) {
    /**
     * The state the Scene saved, parsed once, or null if it can't be read.
     */
    val state: JsonObject? by lazy(LazyThreadSafetyMode.NONE) { SceneDocument.stateObject(entry.state) }
}
