/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.actors.codegen

import com.pandulapeter.kubrikoCreator.actors.BlockScope
import com.pandulapeter.kubrikoCreator.actors.BlockTypeKind
import com.pandulapeter.kubrikoCreator.actors.EventType
import com.pandulapeter.kubrikoCreator.actors.OtherActor
import com.pandulapeter.kubrikoCreator.actors.PropertyKind
import com.pandulapeter.kubrikoCreator.actors.customBlocksTakingTime

/**
 * What a Kotlin Block can name without importing anything, for the editor to list beside its code.
 */
public object KotlinBlockNames {

    /**
     * @param type What Kotlin calls its type.
     */
    public data class Name(
        val name: String,
        val type: String,
    )

    /**
     * What a Kotlin Block of [scope], which knows the Event it is in ([BlockScope.forEvent]), can name: what its Event has
     * first, then the type's Properties, then what every type of its kind has. A name hidden by an earlier one is left out.
     */
    public fun of(scope: BlockScope): List<Name> = buildList {
        scope.otherActor?.let { add(Name(OtherActor.NAME, it.actorType?.let(scope::classOf) ?: "Actor")) }
        addAll(scope.eventType?.let { ofEvent(it, scope) }.orEmpty())
        scope.properties.forEach { add(Name(it.name, PropertyKind.of(it).kotlinType)) }
        if (scope.kind == BlockTypeKind.ACTOR) {
            add(Name("body", "BoxBody"))
            add(Name("velocity", "SceneOffset"))
        }
        add(Name("actorManager", "ActorManager"))
        add(Name("viewportManager", "ViewportManager"))
    }.distinctBy { it.name }

    private fun ofEvent(type: EventType, scope: BlockScope): List<Name> = when (type) {
        EventType.ADDED_TO_SCENE, EventType.GAME_STARTED -> listOf(Name("kubriko", "Kubriko"))
        EventType.EVERY_FRAME, EventType.LEFT_SCENE, EventType.KEY_HELD, EventType.TIMER_FINISHED, EventType.STATE_ROUTINE, EventType.ROUTINE, EventType.CONVERSATION, EventType.BEAT -> listOf(deltaTime)
        EventType.EDGE_TOUCHED -> listOf(deltaTime) + listOf("Left", "Right", "Top", "Bottom").map { Name("isTouching${it}Edge", "Boolean") }
        EventType.CUSTOM_BLOCK -> if (scope.customBlockName in scope.customBlocksTakingTime) listOf(deltaTime) else emptyList()
        else -> emptyList()
    }

    private val deltaTime = Name("deltaTimeInMilliseconds", "Int")
}
