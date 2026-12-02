/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.context

import com.pandulapeter.kubrikoCreator.actors.ActorTypeDefinition
import com.pandulapeter.kubrikoCreator.actors.BlockDefinition
import com.pandulapeter.kubrikoCreator.actors.CustomEventDefinition
import com.pandulapeter.kubrikoCreator.actors.EventDefinition
import com.pandulapeter.kubrikoCreator.actors.EventType
import com.pandulapeter.kubrikoCreator.actors.ManagerTypeDefinition
import kotlin.test.Test
import kotlin.test.assertEquals

class CustomEventChecksTest {
    private val names = listOf("Hit", "LevelUp", "Ping", "Quiet").map(::CustomEventDefinition)
    private val types = listOf(
        ActorTypeDefinition(
            name = "Enemy",
            events = listOf(
                EventDefinition(EventType.CUSTOM_EVENT, customEvent = "Hit"),
                EventDefinition(EventType.CUSTOM_EVENT, customEvent = "Ping", blocks = listOf(BlockDefinition.SendEvent("Ping"))),
                EventDefinition(EventType.EVERY_FRAME, blocks = listOf(BlockDefinition.SendEvent("Hit"))),
            ),
        ),
        ManagerTypeDefinition(name = "Game", events = listOf(EventDefinition(EventType.EVERY_FRAME, blocks = listOf(BlockDefinition.Kotlin("scenes.sendLevelUp(0)"))))),
    )

    @Test
    fun itFindsWhatNothingReceivesWhatNothingSendsAndALoop() {
        val kotlin = types.flatMap { type -> type.events.flatMap { it.blocks }.filterIsInstance<BlockDefinition.Kotlin>().map { it.code } }
        assertEquals(
            listOf(
                HealthFinding(HealthFinding.Kind.UNRECEIVED_CUSTOM_EVENT, RelationSubject.CustomEvent("LevelUp")),
                HealthFinding(HealthFinding.Kind.CUSTOM_EVENT_LOOP, RelationSubject.CustomEvent("Ping")),
                HealthFinding(HealthFinding.Kind.UNRECEIVED_CUSTOM_EVENT, RelationSubject.CustomEvent("Quiet")),
                HealthFinding(HealthFinding.Kind.UNSENT_CUSTOM_EVENT, RelationSubject.CustomEvent("Quiet")),
            ),
            CustomEventChecks.of(types, names, kotlin),
        )
    }

    @Test
    fun aProjectWithoutCustomEventsHasNoFindingsOfThem() {
        assertEquals(emptyList(), CustomEventChecks.of(types, emptyList(), emptyList()))
    }
}
