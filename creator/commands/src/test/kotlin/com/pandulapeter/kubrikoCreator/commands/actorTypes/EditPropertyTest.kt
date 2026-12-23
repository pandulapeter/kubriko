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
import com.pandulapeter.kubrikoCreator.actors.AudioFiles
import com.pandulapeter.kubrikoCreator.actors.PropertyDefinition
import com.pandulapeter.kubrikoCreator.commands.CommandContext
import com.pandulapeter.kubrikoCreator.commands.CommandExecutor
import com.pandulapeter.kubrikoCreator.commands.CommandOutcome
import com.pandulapeter.kubrikoCreator.commands.Invocation
import com.pandulapeter.kubrikoCreator.commands.LookupProblem
import com.pandulapeter.kubrikoCreator.commands.assertRoundTrip
import com.pandulapeter.kubrikoCreator.commands.commandContext
import com.pandulapeter.kubrikoCreator.commands.testScope
import com.pandulapeter.kubrikoCreator.foundation.EditorMutation
import com.pandulapeter.kubrikoCreator.scenes.SceneActorEntry
import com.pandulapeter.kubrikoCreator.scenes.SceneDocument
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs

class EditPropertyTest {
    private val player = ActorTypeDefinition(name = "Player", properties = listOf(PropertyDefinition.Number("score", 5f)))
    private val rename = Invocation(EditProperty, EditProperty.Input("Player", "score", PropertyDefinition.Number("points", 5f)))

    @OptIn(EditorMutation::class)
    private fun TestScope.context(vararg actors: SceneActorEntry) = commandContext(player).apply {
        scenes.write("main", SceneDocument.format(actors.toList()))
        scenes.takeChanges()
    }

    private fun CommandContext.states() = SceneDocument.parse(scenes.read("main")!!).map { it.state }

    private suspend fun TestScope.assertUndoneAndRedone(context: CommandContext, renamed: List<String>) {
        val original = context.scenes.read("main")
        val executor = CommandExecutor(context, testScope())
        assertIs<CommandOutcome.Success>(executor.execute(rename))
        assertEquals(renamed, context.states())
        assertIs<CommandOutcome.Success>(executor.step(isUndo = true))
        assertEquals(original, context.scenes.read("main"))
        assertEquals(player, context.blockTypes!!["Player"])
        assertIs<CommandOutcome.Success>(executor.step(isUndo = false))
        assertEquals(renamed, context.states())
    }

    @Test
    fun renamingOntoALeftoverValueIsUndoneWithTheLeftoverBack() = runTest {
        val context = context(SceneActorEntry("Player", """{"score":12.0,"points":"old"}""", "a"))
        assertUndoneAndRedone(context, renamed = listOf("""{"points":12.0}"""))
    }

    @Test
    fun anActorHoldingOnlyTheLeftoverGetsItBackOnUndo() = runTest {
        val context = context(
            SceneActorEntry("Player", """{"points":"old","title":"Hi"}""", "a"),
            SceneActorEntry("Player", """{"score":3.0}""", "b"),
        )
        assertUndoneAndRedone(context, renamed = listOf("""{"title":"Hi"}""", """{"points":3.0}"""))
    }

    @Test
    fun aRenameWithoutLeftoversRoundTrips() = runTest {
        val context = context(SceneActorEntry("Player", """{"score":12.0}""", "a"))
        assertEquals(listOf("""{"points":12.0}"""), context.assertRoundTrip(rename) { context.states() })
    }

    @Test
    fun renamingOntoALeftoverValueRoundTrips() = runTest {
        val context = context(SceneActorEntry("Player", """{"score":12.0,"points":"old"}""", "a"), SceneActorEntry("Player", """{"points":true}""", "b"))
        assertEquals(listOf("""{"points":12.0}""", "{}"), context.assertRoundTrip(rename) { context.states() })
    }

    @Test
    fun aPropertyStartingAsWhatIsGoneCanBeRenamedButNotStartAsSomethingElseThatIsnt() = runTest {
        startingAsWhatIsGone.forEach { property ->
            val context = commandContext(player.copy(properties = listOf(property)), audioFiles = AudioFiles())
            val renamed = context.assertRoundTrip(Invocation(EditProperty, EditProperty.Input("Player", property.name, property.withName("renamed")))) {
                context.blockTypes!!["Player"]!!.properties
            }
            assertEquals(listOf(property.withName("renamed")), renamed)
        }
        val context = commandContext(player.copy(properties = startingAsWhatIsGone), audioFiles = AudioFiles())
        val changed = listOf(PropertyDefinition.ActorType("first", "Phantom"), PropertyDefinition.Sound("second", "files/sounds/lost.wav"), PropertyDefinition.Music("third", "files/music/lost.mp3"))
        assertEquals(
            listOf(LookupProblem.ACTOR_TYPE_MISSING, LookupProblem.SOUND_MISSING, LookupProblem.MUSIC_MISSING),
            changed.map { EditProperty.validate(context, EditProperty.Input("Player", it.name, it))?.reason },
        )
    }

    private val startingAsWhatIsGone = listOf(
        PropertyDefinition.ActorType("first", "Ghost"),
        PropertyDefinition.Sound("second", "files/sounds/gone.wav"),
        PropertyDefinition.Music("third", "files/music/gone.mp3"),
    )
}
