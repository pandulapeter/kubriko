/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.commands.actorTypes

import com.pandulapeter.kubrikoCreator.actors.ActorTypeDefinition
import com.pandulapeter.kubrikoCreator.actors.ActorTypeValue
import com.pandulapeter.kubrikoCreator.actors.BlockDefinition
import com.pandulapeter.kubrikoCreator.actors.ConditionDefinition
import com.pandulapeter.kubrikoCreator.actors.EventDefinition
import com.pandulapeter.kubrikoCreator.actors.EventType
import com.pandulapeter.kubrikoCreator.actors.KeyValue
import com.pandulapeter.kubrikoCreator.actors.MusicValue
import com.pandulapeter.kubrikoCreator.actors.PlacementProblem
import com.pandulapeter.kubrikoCreator.actors.PropertyDefinition
import com.pandulapeter.kubrikoCreator.actors.SceneValue
import com.pandulapeter.kubrikoCreator.actors.SoundValue
import com.pandulapeter.kubrikoCreator.commands.CommandContext
import com.pandulapeter.kubrikoCreator.commands.Rejection
import com.pandulapeter.kubrikoCreator.commands.commandContext
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

/**
 * What an AI hears when a Block reads a Property, or a parameter of the custom Block it is in, by a name that is almost right
 * or of a value the Block can't use.
 */
class PropertyReferenceRejectionsTest {
    private val enemy = ActorTypeDefinition(
        name = "Enemy",
        properties = listOf(
            PropertyDefinition.Number("health"),
            PropertyDefinition.Text("label"),
            PropertyDefinition.ActorType("prey"),
            PropertyDefinition.Sound("growl"),
            PropertyDefinition.Music("theme"),
        ),
        events = listOf(EventDefinition(EventType.CUSTOM_BLOCK, name = "act", parameters = listOf(PropertyDefinition.Scene("level"), PropertyDefinition.Key("trigger")))),
    )

    private class Reading(val name: String, val missingSimilar: PlacementProblem, val otherKind: PlacementProblem, val block: (String) -> BlockDefinition)

    private val readings = listOf(
        Reading("label", PlacementProblem.TEXT_PROPERTY_MISSING_SIMILAR, PlacementProblem.TEXT_PROPERTY_OF_OTHER_KIND) { BlockDefinition.SetText(it) },
        Reading("prey", PlacementProblem.ACTOR_TYPE_PROPERTY_MISSING_SIMILAR, PlacementProblem.ACTOR_TYPE_PROPERTY_OF_OTHER_KIND) { BlockDefinition.AddActor(ActorTypeValue.Property(it)) },
        Reading("growl", PlacementProblem.SOUND_PROPERTY_MISSING_SIMILAR, PlacementProblem.SOUND_PROPERTY_OF_OTHER_KIND) { BlockDefinition.PlaySound(SoundValue.Property(it)) },
        Reading("theme", PlacementProblem.MUSIC_PROPERTY_MISSING_SIMILAR, PlacementProblem.MUSIC_PROPERTY_OF_OTHER_KIND) { BlockDefinition.PlayMusic(MusicValue.Property(it)) },
        Reading("level", PlacementProblem.SCENE_PROPERTY_MISSING_SIMILAR, PlacementProblem.SCENE_PROPERTY_OF_OTHER_KIND) { BlockDefinition.GoToScene(SceneValue.Property(it)) },
        Reading("trigger", PlacementProblem.KEY_PROPERTY_MISSING_SIMILAR, PlacementProblem.KEY_PROPERTY_OF_OTHER_KIND) { BlockDefinition.If(ConditionDefinition.KeyHeld(KeyValue.Property(it))) },
    )

    private fun CommandContext.rejectionOf(block: BlockDefinition) = AddBlock.validate(this, AddBlock.Input("Enemy", 0, block))

    @Test
    fun aBlockReadsWhatIsOfItsKind() = runTest {
        val context = commandContext(enemy)
        readings.forEach { assertNull(context.rejectionOf(it.block(it.name)), it.name) }
    }

    @Test
    fun aNameAlmostRightIsAnsweredWithTheOnesOfThatKindCloseToIt() = runTest {
        val context = commandContext(enemy)
        readings.forEach { assertEquals(Rejection(it.missingSimilar, "${it.name}s", "Enemy", it.name), context.rejectionOf(it.block("${it.name}s"))) }
    }

    @Test
    fun aNameOfAnotherKindOfValueIsToldApartFromAMissingOne() = runTest {
        val context = commandContext(enemy)
        readings.forEach { assertEquals(Rejection(it.otherKind, "health", "Enemy"), context.rejectionOf(it.block("health"))) }
    }
}
