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

import com.pandulapeter.kubrikoCreator.actors.ActorTypeDefinition
import com.pandulapeter.kubrikoCreator.actors.ActorTypeFamily
import com.pandulapeter.kubrikoCreator.actors.BlockArgument
import com.pandulapeter.kubrikoCreator.actors.BlockDefinition
import com.pandulapeter.kubrikoCreator.actors.BlockScope
import com.pandulapeter.kubrikoCreator.actors.BlockTypeDefinition
import com.pandulapeter.kubrikoCreator.actors.BlockTypeKind
import com.pandulapeter.kubrikoCreator.actors.CustomEventDefinition
import com.pandulapeter.kubrikoCreator.actors.CustomEvents
import com.pandulapeter.kubrikoCreator.actors.EventDefinition
import com.pandulapeter.kubrikoCreator.actors.EventReceivers
import com.pandulapeter.kubrikoCreator.actors.EventType
import com.pandulapeter.kubrikoCreator.actors.ManagerTypeDefinition
import com.pandulapeter.kubrikoCreator.actors.NumberValue
import com.pandulapeter.kubrikoCreator.actors.OtherActor
import com.pandulapeter.kubrikoCreator.actors.PropertyDefinition
import com.pandulapeter.kubrikoCreator.actors.TimeBlock
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class CustomEventCodeTest {
    private val hit = CustomEventDefinition("Hit", parameters = listOf(PropertyDefinition.Number("damage", 1f), PropertyDefinition.Text("label", "ouch")), hasSender = true)
    private val levelUp = CustomEventDefinition("LevelUp")
    private val actorScope = BlockScope("Player", actorTypeNames = listOf("Player", "BigBrick"), customEvents = listOf(hit, levelUp).associateBy { it.name })

    private fun lines(block: BlockDefinition.SendEvent, eventType: EventType = EventType.EVERY_FRAME, scope: BlockScope = actorScope) = CustomEventCode.send(block, eventType, scope).lines

    @Test
    fun aSendCallsGeneratedScenesWithItsReceiversItsActorItsSenderAndEveryParameter() {
        assertEquals(
            listOf("generatedScenes.sendHit(GeneratedScenes.SEND_TO_EVERYONE, null, this, 3f, \"ouch\")"),
            lines(BlockDefinition.SendEvent("Hit", arguments = listOf(BlockArgument.Number("damage", NumberValue.Fixed(3f))))),
        )
        assertEquals(listOf("generatedScenes.sendLevelUp(GeneratedScenes.SEND_TO_ACTORS_BIG_BRICK, null)"), lines(BlockDefinition.SendEvent("LevelUp", EventReceivers.ACTORS_OF_TYPE, actorType = "BigBrick")))
        assertEquals(listOf("generatedScenes.sendLevelUp(GeneratedScenes.SEND_TO_ONE, this)"), lines(BlockDefinition.SendEvent("LevelUp", EventReceivers.THIS)))
        val collision = actorScope.copy(otherActor = OtherActor("BigBrick"))
        assertEquals(listOf("generatedScenes.sendLevelUp(GeneratedScenes.SEND_TO_ONE, other)"), lines(BlockDefinition.SendEvent("LevelUp", EventReceivers.OTHER), scope = collision))
    }

    @Test
    fun aSendThatCantBeMadeWhereItIsBecomesAComment() {
        val manager = actorScope.copy(typeName = "Game", kind = BlockTypeKind.MANAGER)
        listOf(
            lines(BlockDefinition.SendEvent()),
            lines(BlockDefinition.SendEvent("Gone")),
            lines(BlockDefinition.SendEvent("LevelUp", EventReceivers.ACTORS_OF_TYPE)),
            lines(BlockDefinition.SendEvent("LevelUp", EventReceivers.ACTORS_OF_TYPE, actorType = "Deleted")),
            lines(BlockDefinition.SendEvent("LevelUp", EventReceivers.OTHER)),
            lines(BlockDefinition.SendEvent("Hit"), scope = manager),
            lines(BlockDefinition.SendEvent("LevelUp", EventReceivers.THIS), scope = manager),
        ).forEach { code -> assertTrue(code.single().startsWith("//"), "$code isn't a comment.") }
    }

    /**
     * Generated games tick from Compose's frames (`KubrikoWiring` passes no `TickSource`), on the thread key events and
     * pointer events arrive on too, so every Event but an Actor's added one may send at once.
     */
    @Test
    fun onlyAnActorsAddedEventQueuesItsSends() {
        val queued = BlockTypeKind.entries.flatMap { kind -> EventType.entries.filter { CustomEvents.isSentLater(it, kind) }.map { kind to it } }
        assertEquals(listOf(BlockTypeKind.ACTOR to EventType.ADDED_TO_SCENE), queued)
        assertFalse("TickSource" in ManagerTypeCodeGenerator.generateWiring(listOf("Game"), "com.example.game"))
    }

    @Test
    fun aQueuedSendCarriesTheSceneItsActorWasAddedIn() {
        assertEquals(
            listOf("generatedScenes.queueLevelUp(sceneChangesWhenAdded, GeneratedScenes.SEND_TO_EVERYONE, null)"),
            lines(BlockDefinition.SendEvent("LevelUp"), EventType.ADDED_TO_SCENE),
        )
        val herald = ActorTypeDefinition("Herald", events = listOf(EventDefinition(EventType.ADDED_TO_SCENE, blocks = listOf(BlockDefinition.SendEvent("LevelUp")))))
        val code = ActorTypeCodeGenerator.generateActorType(
            herald,
            "com.example.game",
            families = GeneratedFamilies(listOf(herald), emptyList(), emptySet(), ActorTypeFamily(listOf(herald)), customEvents = listOf(levelUp)),
        )
        assertContains(code, "    final override var sceneChangesWhenAdded = 0\n        private set\n")
        assertTrue(code.indexOf("        sceneChangesWhenAdded = generatedScenes.sceneStarted\n") in 0 until code.indexOf("generatedScenes.queueLevelUp("), code)
    }

    @Test
    fun whatIsSentAsActorsStartWaitsForAllOfThemAndIsDroppedOnceItsSceneEnded() {
        val code = ScenesCodeGenerator.generate("com.example.game", delivery = CustomEventDelivery.of(emptyList(), listOf(levelUp), ActorTypeFamily(emptyList())))
        assertContains(code, "        if (_starts.isStarting) return queueLevelUp(sceneChanges, _receivers, _actor)\n")
        assertContains(code, "    fun queueLevelUp(_scene: Int, _receivers: Int, _actor: Actor?) {\n        if (isInSceneEditor) return\n        _starts.afterStarts { if (_scene == sceneChanges) sendLevelUp(_receivers, _actor) }\n    }\n", message = "Whoever sends it, since a class changed by hand may.")
        assertContains(code, "        _starts = GeneratedStarts.of(kubriko)\n")
    }

    @Test
    fun aReceivingEventNamingNoGeneratedCustomEventGetsNoCode() {
        val receiver = ActorTypeDefinition("Enemy", events = listOf(EventDefinition(EventType.CUSTOM_EVENT, customEvent = "Gone"), EventDefinition(EventType.CUSTOM_EVENT, customEvent = "LevelUp")))
        assertEquals(listOf(null, "LevelUp"), CustomEventCode.withReceivable(listOf(receiver), listOf(levelUp)).single().events.map { it.customEvent })
    }

    @Test
    fun noActorTypeNameGivesTheReceiversOfEveryoneOrOfOne() {
        listOf("One", "Everyone").forEach { name ->
            val type = ActorTypeDefinition(name, events = listOf(EventDefinition(EventType.CUSTOM_EVENT, customEvent = "Hit")))
            val sender = ActorTypeDefinition("Sender", events = listOf(EventDefinition(EventType.EVERY_FRAME, blocks = listOf(BlockDefinition.SendEvent("Hit", EventReceivers.ACTORS_OF_TYPE, actorType = name)))))
            val constants = CustomEventDelivery.of(listOf(type, sender), listOf(hit), ActorTypeFamily(listOf(type, sender))).constants().map { it.trim().substringBefore(" =") }
            assertEquals(constants.distinct(), constants, "$name gives a constant that is already there.")
        }
    }

    @Test
    fun deliveringWalksTheActorsByIndexManagersFirstWithoutAllocating() {
        val enemy = ActorTypeDefinition("Enemy", events = listOf(EventDefinition(EventType.CUSTOM_EVENT, customEvent = "Hit")))
        val spawner = ActorTypeDefinition("Spawner", events = listOf(EventDefinition(EventType.ADDED_TO_SCENE, blocks = listOf(BlockDefinition.SendEvent("Hit", EventReceivers.ACTORS_OF_TYPE, actorType = "Enemy")))))
        val game = ManagerTypeDefinition("Game", events = listOf(EventDefinition(EventType.CUSTOM_EVENT, customEvent = "Hit")))
        val types: List<BlockTypeDefinition> = listOf(enemy, spawner, game)
        val code = ScenesCodeGenerator.generate("com.example.game", delivery = CustomEventDelivery.of(types, listOf(hit), ActorTypeFamily(listOf(enemy, spawner))))
        val send = code.substringAfter("    fun sendHit(").substringBefore("\n    }\n")
        assertTrue(send.indexOf("receivingGame.onHitReceived(") in 0 until send.indexOf("for (_index in _actors.indices)"), send)
        assertContains(send, "        val _actors = when (_receivers) {\n            SEND_TO_EVERYONE -> actorManager.allActors.value\n            SEND_TO_ACTORS_ENEMY -> _actorLists.of<Enemy>(\"Enemy\")\n            else -> emptyList()\n        }\n")
        assertContains(code, "    private lateinit var _actorLists: GeneratedActorLists\n")
        assertContains(code, "        _actorLists = GeneratedActorLists.of(kubriko)\n")
        assertContains(code, "is Enemy -> if (!(_receiver.isRemoved || GeneratedStarts.isIdle(_receiver))) _receiver.onHitReceived(_sender, damage, label)")
        listOf("listOf(", "mutableListOf(", "ArrayList(", "forEach {", ".filter").forEach { assertFalse(it in send, "$it allocates in sendHit.") }
    }

    @Test
    fun whatARoutineWaitsForIsCountedWhereverItIsReceived() {
        val waiting = EventDefinition(EventType.ROUTINE, routine = "listen", blocks = listOf(TimeBlock.WaitForEvent("LevelUp")))
        val received = EventDefinition(EventType.CUSTOM_EVENT, customEvent = "LevelUp")
        val types = listOf(
            ActorTypeDefinition("Parent", events = listOf(waiting)),
            ActorTypeDefinition("Silent", parent = "Parent"),
            ActorTypeDefinition("Hearing", parent = "Parent", events = listOf(received)),
        )
        val counting = BlockDefinition.Kotlin("_timesLevelUp++")
        val events = CustomEventCode.withReceivable(types, listOf(levelUp)).associate { type -> type.name to type.events.filter { it.type.isCustomEvent }.map { it.blocks } }
        assertEquals(mapOf("Parent" to listOf(listOf(counting)), "Silent" to emptyList(), "Hearing" to listOf(emptyList(), listOf(counting))), events)
    }
}
