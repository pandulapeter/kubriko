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
import com.pandulapeter.kubrikoCreator.actors.AudioFiles
import com.pandulapeter.kubrikoCreator.actors.BlockArgument
import com.pandulapeter.kubrikoCreator.actors.BlockDefinition
import com.pandulapeter.kubrikoCreator.actors.CustomBlockResult
import com.pandulapeter.kubrikoCreator.actors.CustomEventDefinition
import com.pandulapeter.kubrikoCreator.actors.EventDefinition
import com.pandulapeter.kubrikoCreator.actors.EventType
import com.pandulapeter.kubrikoCreator.actors.NumberValue
import com.pandulapeter.kubrikoCreator.actors.PropertyDefinition
import com.pandulapeter.kubrikoCreator.actors.RoutineBlock
import com.pandulapeter.kubrikoCreator.actors.SoundValue
import com.pandulapeter.kubrikoCreator.commands.commandContext
import com.pandulapeter.kubrikoCreator.commands.usagesOf
import com.pandulapeter.kubrikoCreator.foundation.EditorMutation
import com.pandulapeter.kubrikoCreator.testing.putCustomEvent
import kotlinx.coroutines.test.runTest
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals

/**
 * Places that name something where a check or a delete is easily written without them.
 */
class NamesInEveryPlaceTest {

    @Test
    fun aMissingSoundGivenToACustomBlockIsReported() {
        val radio = ActorTypeDefinition(
            name = "Radio",
            events = listOf(
                EventDefinition(EventType.CUSTOM_BLOCK, name = "announce", parameters = listOf(PropertyDefinition.Sound("jingle"))),
                EventDefinition(EventType.EVERY_FRAME, blocks = listOf(BlockDefinition.CallBlock("announce", arguments = listOf(BlockArgument.Sound("jingle", SoundValue.Fixed("files/gone.wav")))))),
            ),
        )
        assertEquals(
            listOf(HealthFinding(HealthFinding.Kind.REFERENCE_MISSING, RelationSubject.Type("Radio"), "Radio#1.0", usage = "files/gone.wav", place = RelationPlace.Type("Radio", 1, 0))),
            MissingReferenceChecks.of(listOf(radio), ProjectRelations(listOf(radio), emptyMap()), emptyList(), AudioFiles()),
        )
    }

    @OptIn(EditorMutation::class)
    @Test
    fun handWrittenKotlinCallingWhatIsGeneratedForACustomEventIsAUsageOfIt() = runTest {
        val context = commandContext(ActorTypeDefinition("Enemy"))
        context.blockTypes!!.putCustomEvent(CustomEventDefinition("Hurt"))
        File(context.project.rootDirectory, "src/commonMain/kotlin/Trap.kt").apply { parentFile.mkdirs() }.writeText("fun spring(enemy: Enemy) = enemy.onHurtReceived(null)")
        assertEquals(
            listOf("src/commonMain/kotlin/Trap.kt names in Kotlin custom Event Hurt: left as it is, so the build fails until it is changed."),
            context.usagesOf(RelationSubject.CustomEvent("Hurt")).map { it.toString() },
        )
    }

    @Test
    fun aBlockNamingARoutineItsTypeDoesNotReachIsReported() {
        val patrol = EventDefinition(EventType.ROUTINE, routine = "patrol")
        val starts = EventDefinition(EventType.EVERY_FRAME, blocks = listOf(RoutineBlock.StartRoutine("patrol"), RoutineBlock.StopRoutine("nap"), RoutineBlock.StopRoutine()))
        val types = listOf(ActorTypeDefinition("Animal"), ActorTypeDefinition("Cat", parent = "Animal", events = listOf(patrol, starts)), ActorTypeDefinition("Dog", parent = "Animal", events = listOf(starts)))
        assertEquals(
            listOf("Cat#1.1: names nap, which no longer exists.", "Dog#0.0: names patrol, which no longer exists.", "Dog#0.1: names nap, which no longer exists."),
            MissingReferenceChecks.of(types, ProjectRelations(types, emptyMap()), emptyList()).map { it.toString() },
        )
    }

    @Test
    fun kotlinInAnEventThatGoesIsNotLeftToChange() = runTest {
        val collision = EventDefinition(EventType.COLLISION, otherActorType = "Brick", blocks = listOf(BlockDefinition.Kotlin("println(Brick::class)")))
        val context = commandContext(ActorTypeDefinition("Ball", events = listOf(collision)), ActorTypeDefinition("Brick"))
        assertEquals(listOf("Ball#0 collides with Brick: the Event is removed with its Blocks."), context.usagesOf(RelationSubject.Type("Brick")).map { it.toString() })
        assertEquals(listOf("Ball#0 collides with Brick", "Ball#0.0 names in Kotlin Brick"), context.findUsages(RelationSubject.Type("Brick")).map { it.reference })
    }

    @Test
    fun aBlockPlayingAnotherSoundStaysWhenTheOneItOnlyHandsOnIsDeleted() = runTest {
        val louder = EventDefinition(EventType.CUSTOM_BLOCK, name = "volumeOf", parameters = listOf(PropertyDefinition.Sound("sound")), result = CustomBlockResult.NUMBER)
        val volume = NumberValue.Result("volumeOf", arguments = listOf(BlockArgument.Sound("sound", SoundValue.Fixed("files/other.wav"))))
        val plays = EventDefinition(EventType.EVERY_FRAME, blocks = listOf(BlockDefinition.PlaySound(SoundValue.Fixed("files/hit.wav"), volume)))
        val context = commandContext(ActorTypeDefinition("Radio", events = listOf(louder, plays)), audioFiles = AudioFiles(sounds = listOf("files/hit.wav", "files/other.wav")))
        assertEquals(listOf(UsageEffect.VALUE_TO_FIXED), context.usagesOf(RelationSubject.Resource("files/other.wav")).map { it.effect })
        assertEquals(listOf(UsageEffect.BLOCK_REMOVED), context.usagesOf(RelationSubject.Resource("files/hit.wav")).map { it.effect })
    }
}
