/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.scenes

import com.pandulapeter.kubrikoCreator.actors.ActorNames
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlin.math.PI

/**
 * Changes the values an Actor's saved state keeps, as Kubriko's serialization saves them, without loading the project's
 * classes: the body's position, size, scale, and rotation, and for block-built Actor types, the color and Properties.
 */
public object ActorStateEdits {

    /**
     * The values to change; null ones stay as they are.
     *
     * @param rotationInDegrees Saved in radians, as Kubriko's `AngleRadians`.
     * @param color As `0xAARRGGBB`, saved as Compose's packed value.
     * @param name The Actor's name ([ActorNames]), empty for none.
     * @param properties Values by Property name.
     */
    public data class Changes(
        val x: Float? = null,
        val y: Float? = null,
        val width: Float? = null,
        val height: Float? = null,
        val rotationInDegrees: Float? = null,
        val scaleHorizontal: Float? = null,
        val scaleVertical: Float? = null,
        val color: Long? = null,
        val name: String? = null,
        val properties: Map<String, JsonElement> = emptyMap(),
    )

    /**
     * [state] with [changes] made and everything else kept, or null if it isn't a JSON object. A new size keeps the
     * pivot where it was in proportion to the size (as the size Blocks do), or puts it in the middle, as a newly placed
     * Actor has it, when the state didn't save both.
     */
    public fun withChanges(state: String, changes: Changes): String? {
        val stateObject = SceneDocument.stateObject(state) ?: return null
        val changed = stateObject.toMutableMap()
        val body = (stateObject[BODY] as? JsonObject)?.toMutableMap() ?: mutableMapOf()
        if (changes.x != null || changes.y != null) {
            body[POSITION] = body.merged(POSITION, "x" to changes.x, "y" to changes.y)
        }
        if (changes.width != null || changes.height != null) {
            val previousSize = body[SIZE] as? JsonObject
            val size = body.merged(SIZE, WIDTH to changes.width, HEIGHT to changes.height)
            body[SIZE] = size
            val width = size.numberAt(WIDTH)
            val height = size.numberAt(HEIGHT)
            if (width != null && height != null) {
                val fraction = pivotFractionOf(body[PIVOT] as? JsonObject, previousSize)
                body[PIVOT] = buildJsonObject {
                    put("x", width * fraction.first)
                    put("y", height * fraction.second)
                }
            }
        }
        if (changes.scaleHorizontal != null || changes.scaleVertical != null) {
            body[SCALE] = body.merged(SCALE, "horizontal" to changes.scaleHorizontal, "vertical" to changes.scaleVertical)
        }
        changes.rotationInDegrees?.let { body[ROTATION] = JsonPrimitive((it * PI / 180).toFloat()) }
        if (body.isNotEmpty() || BODY in stateObject) changed[BODY] = JsonObject(body)
        changes.color?.let { changed[COLOR] = JsonPrimitive(SceneSettingsState.packedColorOf(it)) }
        changes.name?.let { changed[ActorNames.PROPERTY] = JsonPrimitive(it) }
        changed.putAll(changes.properties)
        return JsonObject(changed).toString()
    }

    /**
     * The color saved in [state] as `0xAARRGGBB`, or null if it has none.
     */
    public fun colorOf(state: String): Long? = SceneDocument.stateObject(state)?.let(::colorOf)

    /**
     * The color saved in the parsed [state] as `0xAARRGGBB`, or null if it has none.
     */
    public fun colorOf(state: JsonObject): Long? = (state[COLOR] as? JsonPrimitive)?.content?.toLongOrNull()?.let(SceneSettingsState::argbOf)

    /**
     * The name of the Actor saved as [state] ([ActorNames]), or null if it has none.
     */
    public fun nameOf(state: String): String? = if (ActorNames.PROPERTY in state) (propertyOf(state, ActorNames.PROPERTY) as? JsonPrimitive)?.content?.ifEmpty { null } else null

    /**
     * The value saved in [state] for the Property [name], or null if it has none.
     */
    public fun propertyOf(state: String, name: String): JsonElement? = SceneDocument.stateObject(state)?.get(name)

    /**
     * The values [state] keeps besides its body, in the order it keeps them: those of an Actor type written by hand, which
     * only its class knows the meaning of.
     */
    public fun otherValuesOf(state: String): List<Pair<String, JsonElement>> = SceneDocument.stateObject(state)?.entries?.filter { it.key != BODY }?.map { it.key to it.value }.orEmpty()

    /**
     * [state] with the value [key] replaced by [value] and everything else kept in its place, or null if it isn't a JSON
     * object.
     */
    public fun withValue(state: String, key: String, value: JsonElement): String? = SceneDocument.stateObject(state)?.let { JsonObject(it + (key to value)).toString() }

    private fun Map<String, JsonElement>.merged(key: String, vararg values: Pair<String, Float?>) = JsonObject(
        ((get(key) as? JsonObject).orEmpty()) + values.mapNotNull { (name, value) -> value?.let { name to JsonPrimitive(it) } },
    )

    private fun JsonObject?.orEmpty(): Map<String, JsonElement> = this ?: emptyMap()

    private fun JsonObject.numberAt(key: String) = (get(key) as? JsonPrimitive)?.content?.toFloatOrNull()

    /**
     * Where [pivot] is in [size], as fractions of its width and height, or the middle when either isn't saved (or the
     * size is zero), as Kubriko places a pivot that isn't.
     */
    private fun pivotFractionOf(pivot: JsonObject?, size: JsonObject?): Pair<Float, Float> {
        val x = pivot?.numberAt("x")
        val y = pivot?.numberAt("y")
        val width = size?.numberAt(WIDTH)
        val height = size?.numberAt(HEIGHT)
        return if (x == null || y == null || width == null || height == null || width <= 0f || height <= 0f) 0.5f to 0.5f else x / width to y / height
    }

    private const val BODY = "body"
    private const val POSITION = "position"
    private const val SIZE = "size"
    private const val WIDTH = "width"
    private const val HEIGHT = "height"
    private const val PIVOT = "pivot"
    private const val SCALE = "scale"
    private const val ROTATION = "rotation"
    private const val COLOR = "color"
}
