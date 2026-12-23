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

import com.pandulapeter.kubrikoCreator.commands.Applied
import com.pandulapeter.kubrikoCreator.commands.CommandContext
import com.pandulapeter.kubrikoCreator.commands.CommandProblem
import com.pandulapeter.kubrikoCreator.commands.CommandTarget
import com.pandulapeter.kubrikoCreator.commands.Invocation
import com.pandulapeter.kubrikoCreator.commands.Rejection
import com.pandulapeter.kubrikoCreator.commands.ReplaceScenes
import com.pandulapeter.kubrikoCreator.commands.WriteCommand
import com.pandulapeter.kubrikoCreator.commands.actorTypes.requireManagerType
import com.pandulapeter.kubrikoCreator.commands.actorTypes.validateManagerType
import com.pandulapeter.kubrikoCreator.commands.mergePartOf
import com.pandulapeter.kubrikoCreator.commands.retainedBytesOf
import com.pandulapeter.kubrikoCreator.scenes.ManagerSceneValues
import com.pandulapeter.kubrikoCreator.scenes.SceneActorEntry
import com.pandulapeter.kubrikoCreator.scenes.SceneDocument
import kotlinx.serialization.KSerializer
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.Transient

public object SetSceneValues : WriteCommand<SetSceneValues.Input> {
    override val name: String = "set_scene_values"
    override val inputSerializer: KSerializer<Input> = Input.serializer()

    override fun target(context: CommandContext, input: Input): CommandTarget? = CommandTarget.Scene(input.scene)

    override fun validate(context: CommandContext, input: Input): Rejection? = context.validateScene(input.scene)
        ?: context.validateManagerType(input.managerType)
        ?: validateValues(context, input)
        ?: input.actorId?.let { actorId ->
            val actors = context.readScene(input.scene)
            if (ManagerSceneValues.indexIn(actors, input.managerType) < 0) validateNewActorId(actorId, actors) else null
        }

    private fun validateValues(context: CommandContext, input: Input): Rejection? {
        val properties = context.requireManagerType(input.managerType).properties
        val names = input.values.map { it.name } + input.cleared
        if (names.isEmpty()) return Rejection(CommandProblem.SCENE_VALUES_NOTHING_TO_CHANGE)
        names.groupingBy { it }.eachCount().entries.firstOrNull { it.value > 1 }?.let { return Rejection(CommandProblem.SCENE_VALUE_NAMED_TWICE, it.key) }
        if (input.values.any { !it.areNumbersFinite }) return Rejection(CommandProblem.NUMBER_INVALID)
        val state = context.readScene(input.scene).let { actors -> actors.getOrNull(ManagerSceneValues.indexIn(actors, input.managerType)) }?.state
        if (state != null && SceneDocument.stateObject(state) == null) return Rejection(CommandProblem.SCENE_CONTENT_INVALID)
        val savedNames = state?.let(ManagerSceneValues::valuesOf)?.keys.orEmpty()
        return context.validatePropertyValues(input.values, properties, input.managerType)
            ?: input.cleared.firstNotNullOfOrNull { name -> validatePropertyName(name, properties, input.managerType) { it in savedNames } }
    }

    override fun retainedBytes(input: Input): Long = retainedBytesOf(input)

    override suspend fun apply(context: CommandContext, input: Input): Applied {
        val properties = context.requireManagerType(input.managerType).properties
        val previousText = checkNotNull(context.scenes.read(input.scene))
        val actors = context.readScene(input.scene)
        val index = ManagerSceneValues.indexIn(actors, input.managerType)
        val previous = actors.getOrNull(index)
        val state = ManagerSceneValues.withValues(
            state = previous?.state,
            values = input.values.associate { it.name to checkNotNull(it.toJson()) },
            cleared = input.cleared,
            order = properties.map { it.name },
        )
        context.writeScene(
            input.scene,
            when {
                state == null -> actors.filterIndexed { actorIndex, _ -> actorIndex != index }
                // First, since Kubriko adds a Scene's Actors in order: the values are given before any Actor's added Events run.
                previous == null -> listOf(SceneActorEntry(input.managerType, state, input.actorId ?: SceneDocument.newId(actors.map { it.id }))) + actors
                else -> actors.mapIndexed { actorIndex, actor -> if (actorIndex == index) actor.copy(state = state) else actor }
            },
        )
        // The Scene as it was, byte for byte, which brings back a value even of a Property removed since.
        return Applied(
            inverse = Invocation(ReplaceScenes, ReplaceScenes.Input(mapOf(input.scene to previousText))),
            mergePart = mergePartOf(input.values, previous?.state?.let(ManagerSceneValues::valuesOf).orEmpty(), properties),
        )
    }

    override fun mergeKey(input: Input): Any? = if (input.isTyped && input.cleared.isEmpty()) Triple(input.scene, input.managerType, input.values.map { it.name }) else null

    /**
     * @param isTyped Whether the change is typed, which merges with what was typed into the same field before it, unlike a
     *   choice, each of which is a step; the editor says which, and the AI's edits count as typed.
     */
    @Serializable
    public data class Input(
        @SerialName("scene") val scene: String,
        @SerialName("managerType") val managerType: String,
        @SerialName("values") val values: List<ActorValueChanges.PropertyValue> = emptyList(),
        @SerialName("cleared") val cleared: List<String> = emptyList(),
        @SerialName("actorId") val actorId: String? = null,
        @Transient val isTyped: Boolean = true,
    )
}
