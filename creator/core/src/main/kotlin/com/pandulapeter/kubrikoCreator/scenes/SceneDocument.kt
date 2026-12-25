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

import com.pandulapeter.kubrikoCreator.actors.CastMembers
import kotlinx.serialization.SerializationException
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.floatOrNull
import kotlinx.serialization.json.put
import kotlin.random.Random

/**
 * Reads and edits Scene files without loading the project's classes: a Scene is a list of type IDs with JSON states,
 * and every Actor with a body keeps its position in `body.position`. Every Actor has an ID ([SceneActorEntry.id]), and
 * files are written with one Actor per line, so that they diff and merge by Actor.
 */
public object SceneDocument {

    private val json = Json { ignoreUnknownKeys = true }
    private const val INDEX_ID_PREFIX = "i"
    private const val NEW_ID_PREFIX = "a"
    private const val NEW_ID_LENGTH = 6
    private const val ID_CHARACTERS = "abcdefghijklmnopqrstuvwxyz0123456789"
    private val idPattern = Regex("[A-Za-z0-9_-]+")
    private val entries = ListSerializer(SceneActorEntry.serializer())

    /**
     * The Actors of the Scene file [content]. One without an ID, or with the ID of an earlier one, gets one from its
     * index (`i3`), which the same file always gives it, until a write keeps it.
     *
     * @throws SerializationException If [content] isn't a Scene.
     */
    public fun parse(content: String): List<SceneActorEntry> {
        val parsed = json.decodeFromString(entries, content)
        val ids = HashSet<String>(parsed.size * 2)
        return parsed.mapIndexed { index, entry ->
            var id = entry.id.takeIf { it.isNotEmpty() && it !in ids } ?: "$INDEX_ID_PREFIX$index"
            while (id in ids) id += "_"
            ids += id
            if (id == entry.id) entry else entry.copy(id = id)
        }
    }

    /**
     * An ID that none of [existing] has: short, and unlike those [parse] gives from an index.
     */
    public fun newId(existing: Collection<String>, random: Random = Random.Default): String {
        while (true) {
            val id = NEW_ID_PREFIX + (1..NEW_ID_LENGTH).map { ID_CHARACTERS[random.nextInt(ID_CHARACTERS.length)] }.joinToString("")
            if (id !in existing) return id
        }
    }

    /**
     * Whether [id] can be an Actor's ID: letters, numbers, dashes, and underscores.
     */
    public fun isValidId(id: String): Boolean = idPattern.matches(id)

    public fun isValid(content: String): Boolean = try {
        isValid(parse(content))
    } catch (_: SerializationException) {
        false
    } catch (_: IllegalArgumentException) {
        false
    }

    /**
     * Whether every one of [actors] has a state Kubriko can read.
     */
    public fun isValid(actors: List<SceneActorEntry>): Boolean = actors.all { stateObject(it.state) != null }

    public fun format(actors: List<SceneActorEntry>): String = if (actors.isEmpty()) {
        "[]"
    } else {
        actors.joinToString(separator = ",\n", prefix = "[\n", postfix = "\n]\n") { json.encodeToString(SceneActorEntry.serializer(), it) }
    }

    /**
     * The position stored in [state], or null if the Actor has none.
     */
    public fun positionOf(state: String): Pair<Float, Float>? {
        val position = stateObject(state)?.objectAt("body")?.objectAt("position") ?: return null
        return position.numberAt("x") to position.numberAt("y")
    }

    /**
     * Whether [next] is [previous] with only its position changed (also when the two are written differently).
     */
    internal fun isOnlyMoved(previous: String, next: String): Boolean {
        val previousObject = stateObject(previous) ?: return false
        val nextObject = stateObject(next) ?: return false
        val previousBody = previousObject.objectAt("body") ?: return false
        val nextBody = nextObject.objectAt("body") ?: return false
        return previousObject - "body" == nextObject - "body" && previousBody - "position" == nextBody - "position"
    }

    /**
     * [state] with its position replaced, or null if the Actor has no body.
     */
    public fun withPosition(state: String, x: Float, y: Float): String? {
        val stateObject = stateObject(state) ?: return null
        val body = stateObject.objectAt("body") ?: return null
        return JsonObject(stateObject + ("body" to JsonObject(body + ("position" to position(x, y))))).toString()
    }

    /**
     * The state of a newly placed Actor of a block-built Actor type, which leaves everything but its body to the
     * Actor type's defaults.
     */
    public fun blockBuiltState(x: Float, y: Float, width: Float, height: Float): String = buildJsonObject {
        put("body", buildJsonObject {
            put("position", position(x, y))
            put("size", buildJsonObject {
                put("width", width)
                put("height", height)
            })
        })
    }.toString()

    /**
     * The member of the cast the Actor whose state this is says it is, or null for none.
     */
    public fun castMemberOf(state: String): String? = stateObject(state)?.let { stringAt(it, CastMembers.PROPERTY) }?.ifEmpty { null }

    /**
     * [state] of the member of the cast called [name].
     */
    public fun withCastMember(state: String, name: String): String = withStateChanged(state) { JsonObject(it + (CastMembers.PROPERTY to JsonPrimitive(name))) } ?: state

    /**
     * [state] of an ordinary Actor, no member of the cast.
     */
    public fun withoutCastMember(state: String): String = if (castMemberOf(state) == null) state else withStateChanged(state) { JsonObject(it - CastMembers.PROPERTY) } ?: state

    /**
     * The state of a newly placed Marker, a point without a name.
     */
    public fun markerState(x: Float, y: Float): String = buildJsonObject {
        put("body", buildJsonObject { put("position", position(x, y)) })
    }.toString()

    /**
     * The Actor types the Actor type reference values of [state] name, one for each of [names] that saves one.
     */
    public fun referencedTypes(state: JsonObject, names: Collection<String>): List<String> = names.mapNotNull { name -> stringAt(state, name)?.ifEmpty { null } }

    /**
     * [state] with each Actor type reference value among [names] that names [oldType] naming [newType] instead (none when
     * it is empty), or null if it isn't a JSON object or none does.
     */
    public fun withReferencesReplaced(state: String, names: Collection<String>, oldType: String, newType: String): String? =
        withReferencesReplaced(state, names, mapOf(oldType to newType))

    /**
     * [state] with each reference value among [names] that names one of [renamed]'s keys naming its value instead (none
     * when it is empty), or null if it isn't a JSON object or none does.
     */
    public fun withReferencesReplaced(state: String, names: Collection<String>, renamed: Map<String, String>): String? = withStateChanged(state) { stateObject ->
        val replaced = names.mapNotNull { name -> renamed[stringAt(stateObject, name)]?.let { name to JsonPrimitive(it) } }
        if (replaced.isEmpty()) stateObject else JsonObject(stateObject + replaced)
    }

    /**
     * [actor] being of the [newTypeId] type, or that member of the cast, if it is of the [oldTypeId] one, and the values of the
     * Properties [references] names for its type ID (after the rename) that name [oldTypeId] naming [newTypeId].
     */
    public fun withTypeRenamed(actor: SceneActorEntry, oldTypeId: String, newTypeId: String, references: Map<String, Set<String>>): SceneActorEntry {
        val typeId = if (actor.typeId == oldTypeId) newTypeId else actor.typeId
        val names = references[typeId].orEmpty() + CastMembers.PROPERTY
        val state = withReferencesReplaced(actor.state, names, oldTypeId, newTypeId) ?: actor.state
        return if (typeId == actor.typeId && state == actor.state) actor else actor.copy(typeId = typeId, state = state)
    }

    private fun stringAt(state: JsonObject, key: String) = (state[key] as? JsonPrimitive)?.takeIf { it.isString }?.content

    /**
     * [state] changed by [change], or null if it isn't a JSON object or [change] left it as it was.
     */
    public fun withStateChanged(state: String, change: (JsonObject) -> JsonObject): String? {
        val stateObject = stateObject(state) ?: return null
        return change(stateObject).takeIf { it != stateObject }?.toString()
    }

    private fun position(x: Float, y: Float) = buildJsonObject {
        put("x", x)
        put("y", y)
    }

    public fun stateObject(state: String): JsonObject? = try {
        json.parseToJsonElement(state) as? JsonObject
    } catch (_: SerializationException) {
        null
    }

    private fun JsonObject.objectAt(key: String) = get(key) as? JsonObject

    private fun JsonObject.numberAt(key: String) = (get(key) as? JsonPrimitive)?.floatOrNull ?: 0f
}
