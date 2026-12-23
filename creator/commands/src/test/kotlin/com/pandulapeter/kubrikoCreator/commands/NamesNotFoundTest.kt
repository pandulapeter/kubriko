/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.commands

import com.pandulapeter.kubrikoCreator.actors.ActorTypeDefinition
import com.pandulapeter.kubrikoCreator.actors.AudioFiles
import com.pandulapeter.kubrikoCreator.actors.BlockDefinition
import com.pandulapeter.kubrikoCreator.actors.CustomEventDefinition
import com.pandulapeter.kubrikoCreator.actors.EventDefinition
import com.pandulapeter.kubrikoCreator.actors.EventReceivers
import com.pandulapeter.kubrikoCreator.actors.EventType
import com.pandulapeter.kubrikoCreator.actors.MusicValue
import com.pandulapeter.kubrikoCreator.actors.NameProblem
import com.pandulapeter.kubrikoCreator.actors.PropertyDefinition
import com.pandulapeter.kubrikoCreator.actors.SoundValue
import com.pandulapeter.kubrikoCreator.commands.actorTypes.AddBlock
import com.pandulapeter.kubrikoCreator.commands.actorTypes.RemoveParameter
import com.pandulapeter.kubrikoCreator.commands.actorTypes.SetLocalValue
import com.pandulapeter.kubrikoCreator.commands.customEvents.CreateCustomEvent
import com.pandulapeter.kubrikoCreator.commands.customEvents.RemoveCustomEventParameter
import com.pandulapeter.kubrikoCreator.commands.customEvents.RenameCustomEvent
import com.pandulapeter.kubrikoCreator.foundation.EditorMutation
import com.pandulapeter.kubrikoCreator.testing.putCustomEvent
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals

/**
 * What an AI hears when it names a part of the project that isn't there: what it looked in, and the names close to the one it gave.
 */
@OptIn(EditorMutation::class)
class NamesNotFoundTest {
    private val enemy = ActorTypeDefinition(
        name = "Enemy",
        events = listOf(
            EventDefinition(EventType.EVERY_FRAME, locals = listOf(PropertyDefinition.Number("count"))),
            EventDefinition(EventType.CUSTOM_BLOCK, name = "bite", parameters = listOf(PropertyDefinition.Number("strength"))),
        ),
    )

    private fun TestScope.context() = commandContext(enemy, audioFiles = AudioFiles(sounds = listOf("files/sounds/hit.wav"), music = listOf("files/music/theme.mp3"))).also { context ->
        context.blockTypes!!.putCustomEvent(CustomEventDefinition("Hurt", parameters = listOf(PropertyDefinition.Number("damage"))))
    }

    @Test
    fun aLocalValueAndAParameterAreLookedForWhereTheyBelong() = runTest {
        val context = context()
        fun removingLocal(name: String) = SetLocalValue.validate(context, SetLocalValue.Input("Enemy", 0, name))
        fun removingParameter(name: String) = RemoveParameter.validate(context, RemoveParameter.Input("Enemy", "bite", name))
        assertEquals(Rejection(LookupProblem.LOCAL_UNKNOWN_SIMILAR, "0", "counts", "count"), removingLocal("counts"))
        assertEquals(Rejection(LookupProblem.PARAMETER_UNKNOWN, "bite", "zoom"), removingParameter("zoom"))
        assertEquals(Rejection(LookupProblem.PARAMETER_UNKNOWN_SIMILAR, "bite", "strenght", "strength"), removingParameter("strenght"))
    }

    @Test
    fun aCustomEventAndItsParametersAreLookedForWhereTheyBelong() = runTest {
        val context = context()
        fun removingParameter(name: String) = RemoveCustomEventParameter.validate(context, RemoveCustomEventParameter.Input("Hurt", name))
        val almostRight = Rejection(LookupProblem.CUSTOM_EVENT_UNKNOWN_SIMILAR, "Hurts", "Hurt")
        assertEquals(almostRight, RenameCustomEvent.validate(context, RenameCustomEvent.Input("Hurts", "Healed")))
        assertEquals(almostRight, AddBlock.validate(context, AddBlock.Input("Enemy", 0, BlockDefinition.SendEvent("Hurts", EventReceivers.EVERYONE))))
        assertEquals(Rejection(LookupProblem.CUSTOM_EVENT_PARAMETER_UNKNOWN, "Hurt", "zoom"), removingParameter("zoom"))
        assertEquals(Rejection(LookupProblem.CUSTOM_EVENT_PARAMETER_UNKNOWN_SIMILAR, "Hurt", "damages", "damage"), removingParameter("damages"))
        assertEquals(Rejection(NameProblem.CUSTOM_EVENT_RESERVED), CreateCustomEvent.validate(context, CreateCustomEvent.Input("CollisionWithWall")))
    }

    @Test
    fun aSoundAndMusicCloseToAMissingOneAreNamed() = runTest {
        val context = context()
        fun rejectionOf(block: BlockDefinition) = AddBlock.validate(context, AddBlock.Input("Enemy", 0, block))
        assertEquals(
            Rejection(LookupProblem.SOUND_MISSING_SIMILAR, "files/sounds/hits.wav", "files/sounds/hit.wav"),
            rejectionOf(BlockDefinition.PlaySound(SoundValue.Fixed("files/sounds/hits.wav"))),
        )
        assertEquals(
            Rejection(LookupProblem.MUSIC_MISSING_SIMILAR, "files/music/themes.mp3", "files/music/theme.mp3"),
            rejectionOf(BlockDefinition.PlayMusic(MusicValue.Fixed("files/music/themes.mp3"))),
        )
    }
}
