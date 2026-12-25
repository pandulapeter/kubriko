/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.commands.scenes

import com.pandulapeter.kubrikoCreator.actors.HexColorSerializer
import com.pandulapeter.kubrikoCreator.actors.PropertyDefinition
import com.pandulapeter.kubrikoCreator.actors.PropertyKind
import com.pandulapeter.kubrikoCreator.actors.codegen.SceneMarkerCode
import com.pandulapeter.kubrikoCreator.commands.CommandContext
import com.pandulapeter.kubrikoCreator.commands.CommandProblem
import com.pandulapeter.kubrikoCreator.commands.LookupProblem
import com.pandulapeter.kubrikoCreator.commands.Rejection
import com.pandulapeter.kubrikoCreator.commands.SimilarNames
import com.pandulapeter.kubrikoCreator.commands.actorTypes.missingMusic
import com.pandulapeter.kubrikoCreator.commands.actorTypes.missingSound
import com.pandulapeter.kubrikoCreator.commands.actorTypes.validateActorTypeName
import com.pandulapeter.kubrikoCreator.commands.mergePartOf
import com.pandulapeter.kubrikoCreator.scenes.ActorStateEdits
import com.pandulapeter.kubrikoCreator.scenes.SceneActorEntry
import com.pandulapeter.kubrikoCreator.scenes.SceneDocument
import com.pandulapeter.kubrikoCreator.scenes.SceneSettingsState
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonPrimitive

/**
 * The values of one Actor of a Scene that [SetActorValues] and [SetActorsValues] change; those left null stay as they are.
 */
@Serializable
public data class ActorValueChanges(
    @SerialName("actorId") val actorId: String,
    @SerialName("x") val x: Float? = null,
    @SerialName("y") val y: Float? = null,
    @SerialName("width") val width: Float? = null,
    @SerialName("height") val height: Float? = null,
    @SerialName("rotation") val rotation: Float? = null,
    @SerialName("scaleHorizontal") val scaleHorizontal: Float? = null,
    @SerialName("scaleVertical") val scaleVertical: Float? = null,
    @SerialName("color") @Serializable(with = HexColorSerializer::class) val color: Long? = null,
    @SerialName("name") val name: String? = null,
    @SerialName("properties") val properties: List<PropertyValue> = emptyList(),
) {
    /**
     * Which values are changed, whatever they are changed to: typing that changes the same ones is one step to undo.
     */
    internal val changedFields: List<Any>
        get() = listOf(
            x != null, y != null, width != null, height != null, rotation != null,
            scaleHorizontal != null, scaleVertical != null, color != null, name != null, properties.map { it.name },
        )

    @Serializable
    public data class PropertyValue(
        @SerialName("name") val name: String,
        @SerialName("number") val number: Float? = null,
        @SerialName("text") val text: String? = null,
        @SerialName("toggle") val toggle: Boolean? = null,
        @SerialName("color") @Serializable(with = HexColorSerializer::class) val color: Long? = null,
        @SerialName("actorType") val actorType: String? = null,
        @SerialName("sound") val sound: String? = null,
        @SerialName("music") val music: String? = null,
        @SerialName("numberList") val numberList: List<Float>? = null,
        @SerialName("textList") val textList: List<String>? = null,
    ) {
        internal val areNumbersFinite: Boolean get() = number?.isFinite() != false && numberList?.all { it.isFinite() } != false

        /**
         * The kind of Property the value is given for, by which of its fields is set, or null unless exactly one is.
         */
        internal val kind: PropertyKind?
            get() = listOfNotNull(
                number?.let { PropertyKind.NUMBER },
                text?.let { PropertyKind.TEXT },
                toggle?.let { PropertyKind.TOGGLE },
                color?.let { PropertyKind.COLOR },
                actorType?.let { PropertyKind.ACTOR_TYPE },
                sound?.let { PropertyKind.SOUND },
                music?.let { PropertyKind.MUSIC },
                numberList?.let { PropertyKind.NUMBER_LIST },
                textList?.let { PropertyKind.TEXT_LIST },
            ).singleOrNull()

        /**
         * The value as it is saved, or null unless exactly one kind of value is given.
         */
        internal fun toJson(): JsonElement? = listOfNotNull<JsonElement>(
            number?.let(::JsonPrimitive),
            text?.let(::JsonPrimitive),
            toggle?.let(::JsonPrimitive),
            color?.let { JsonPrimitive(SceneSettingsState.packedColorOf(it)) },
            actorType?.let(::JsonPrimitive),
            sound?.let(::JsonPrimitive),
            music?.let(::JsonPrimitive),
            numberList?.let { items -> JsonArray(items.map(::JsonPrimitive)) },
            textList?.let { items -> JsonArray(items.map(::JsonPrimitive)) },
        ).singleOrNull()
    }
}

/**
 * The [com.pandulapeter.kubrikoCreator.commands.Applied.mergePart] of [changes] to an Actor of the Scene [scene] whose
 * state was [previousState]: which item of a list is changed.
 */
internal fun CommandContext.mergePartOf(scene: String, changes: ActorValueChanges, previousState: String): Any? {
    if (changes.properties.isEmpty()) return null
    val actorType = readScene(scene).first { it.id == changes.actorId }.typeId
    return mergePartOf(changes.properties, SceneDocument.stateObject(previousState).orEmpty(), model.family.propertiesOf(actorType))
}

/**
 * Why [changes] can't be made to [actor], or null if they can.
 */
internal fun CommandContext.validateActorValues(actor: SceneActorEntry, changes: ActorValueChanges): Rejection? {
    val definition = model.actorType(actor.typeId)
    val numbers = with(changes) { listOfNotNull(x, y, width, height, rotation, scaleHorizontal, scaleVertical) }
    return when {
        SceneDocument.stateObject(actor.state) == null -> Rejection(CommandProblem.SCENE_CONTENT_INVALID)
        numbers.any { !it.isFinite() } || changes.properties.any { !it.areNumbersFinite } -> Rejection(CommandProblem.NUMBER_INVALID)
        listOfNotNull(changes.width, changes.height).any { it <= 0f } -> Rejection(CommandProblem.SIZE_INVALID)
        actor.typeId == SceneMarkerCode.NAME -> if (changes.hasOnlyPositionAndName) null else Rejection(CommandProblem.SCENE_MARKER_ONLY_POSITION_AND_NAME)
        (changes.color != null || changes.name != null || changes.properties.isNotEmpty()) && definition == null -> Rejection(CommandProblem.SCENE_ACTOR_NOT_BLOCK_BUILT, actor.typeId)
        else -> memberValueProblem(actor, changes) ?: validatePropertyValues(changes.properties, model.family.propertiesOf(actor.typeId), actor.typeId)
    }
}

/**
 * Why [changes] would do nothing to [actor]: it is a member of the cast that has its own value for one of the Properties.
 */
private fun CommandContext.memberValueProblem(actor: SceneActorEntry, changes: ActorValueChanges): Rejection? {
    val member = SceneDocument.castMemberOf(actor.state)?.let(model.family.cast::get) ?: return null
    return changes.properties.firstOrNull { change -> member.values.any { it.name == change.name } }?.let { Rejection(CommandProblem.CAST_MEMBER_VALUE, member.name, it.name) }
}

private val ActorValueChanges.hasOnlyPositionAndName
    get() = listOfNotNull(width, height, rotation, scaleHorizontal, scaleVertical, color).isEmpty() && properties.isEmpty()

/**
 * Why [values] can't be given to the Properties of [owner] ([properties]): one names a Property it doesn't have, doesn't
 * fit its kind, or names an Actor type the project doesn't have. [isKnown] lets a name through that [properties] lacks.
 */
internal fun CommandContext.validatePropertyValues(
    values: List<ActorValueChanges.PropertyValue>,
    properties: List<PropertyDefinition>,
    owner: String,
    isKnown: (String) -> Boolean = { false },
): Rejection? = values.firstNotNullOfOrNull { value -> validatePropertyName(value.name, properties, owner, isKnown) }
    ?: values.firstNotNullOfOrNull { value ->
        val property = properties.firstOrNull { it.name == value.name } ?: return@firstNotNullOfOrNull null
        if (value.kind == PropertyKind.of(property)) null else Rejection(CommandProblem.PROPERTY_VALUE_INVALID, value.name)
    }
    ?: values.firstNotNullOfOrNull { value -> value.actorType?.let(::validateActorTypeName) }
    ?: values.takeIf { it.any { value -> !value.sound.isNullOrEmpty() || !value.music.isNullOrEmpty() } }?.let {
        audioFiles()?.let { files -> values.firstNotNullOfOrNull { value -> value.sound?.ifEmpty { null }?.let(files::missingSound) ?: value.music?.ifEmpty { null }?.let(files::missingMusic) } }
    }

/**
 * Why [name] can't name one of [properties] of [owner], naming those called similarly, or null if it does or [isKnown]
 * lets it through.
 */
internal fun validatePropertyName(name: String, properties: List<PropertyDefinition>, owner: String, isKnown: (String) -> Boolean = { false }): Rejection? =
    if (properties.any { it.name == name } || isKnown(name)) {
        null
    } else {
        SimilarNames.rejection(LookupProblem.ACTOR_PROPERTY_MISSING, LookupProblem.ACTOR_PROPERTY_MISSING_SIMILAR, name, properties.map { it.name }, owner, name)
    }

/**
 * [state] with [changes] made, which [validateActorValues] has accepted.
 */
internal fun ActorValueChanges.applyTo(state: String) = checkNotNull(
    ActorStateEdits.withChanges(
        state,
        ActorStateEdits.Changes(
            x = x,
            y = y,
            width = width,
            height = height,
            rotationInDegrees = rotation,
            scaleHorizontal = scaleHorizontal,
            scaleVertical = scaleVertical,
            color = color,
            name = name,
            properties = properties.associate { it.name to checkNotNull(it.toJson()) },
        ),
    ),
)
