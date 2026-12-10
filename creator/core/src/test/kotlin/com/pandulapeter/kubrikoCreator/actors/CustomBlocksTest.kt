/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.actors

import kotlinx.serialization.json.Json
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class CustomBlocksTest {
    private val strength = PropertyDefinition.Number("strength", 3f)

    private fun customBlock(name: String, parameters: List<PropertyDefinition> = emptyList(), blocks: List<BlockDefinition> = emptyList()) =
        EventDefinition(EventType.CUSTOM_BLOCK, name = name, parameters = parameters, blocks = blocks)

    @Test
    fun namesAreFunctionNamesTheGeneratedClassesDoNotHaveYet() {
        listOf("explode", "resetLevel", "hit2", "information", "settle", "getaway", "notifyPlayers", "notifyAdded", "notifyenemyAdded").forEach { assertTrue(CustomBlockNaming.isValid(it), it) }
        assertEquals(NameProblem.NAME_EMPTY, CustomBlockNaming.validate("", emptyList()))
        assertEquals(NameProblem.CUSTOM_BLOCK_FIRST_CHARACTER, CustomBlockNaming.validate("Explode", emptyList()))
        assertEquals(NameProblem.CUSTOM_BLOCK_CHARACTERS, CustomBlockNaming.validate("blow up", emptyList()))
        assertEquals(NameProblem.NAME_LETTER_BEYOND_A_TO_Z, CustomBlockNaming.validate("robbanás", emptyList()))
        assertEquals(NameProblem.NAME_KEYWORD, CustomBlockNaming.validate("fun", emptyList()))
        listOf("update", "dispose", "bounceOff", "asText", "onAdded", "onExplode", "whileKeyHeldSpace", "getScore", "setScore", "isAlive", "on2", "notifyEnemyAdded", "notifyEnemyRemoved").forEach {
            assertEquals(NameProblem.CUSTOM_BLOCK_RESERVED, CustomBlockNaming.validate(it, emptyList()), it)
        }
        assertEquals(NameProblem.CUSTOM_BLOCK_TAKEN, CustomBlockNaming.validate("Explode".lowercase(), listOf("explode")))
        assertEquals(NameProblem.CUSTOM_BLOCK_TAKEN, CustomBlockNaming.validate("blowUp", listOf("blowup")))
        assertEquals("doSomething2", CustomBlockNaming.freeName(CustomBlockNaming.DEFAULT_NAME, listOf("doSomething")))
    }

    @Test
    fun aCallableCustomBlockIsTheNearestDeclarationOfItsName() {
        val parent = ActorTypeDefinition("Enemy", events = listOf(customBlock("explode", listOf(strength)), customBlock("hide")))
        val child = ActorTypeDefinition("Boss", parent = "Enemy", events = listOf(customBlock("explode", listOf(strength), listOf(BlockDefinition.RunParentEvent))))
        val family = ActorTypeFamily(listOf(parent, child))
        assertEquals(
            listOf(CustomBlockSignature("Enemy", "hide", emptyList(), null), CustomBlockSignature("Boss", "explode", listOf(strength), null, replacesInherited = true)),
            customBlocksCalledBy(child, family),
        )
        assertEquals("Enemy", customBlockOwnerOf("Boss", "explode", listOf(parent, child), family))
        assertEquals(listOf("Enemy", "Boss"), customBlockDeclarersOf("Enemy", "explode", listOf(parent, child), family))
        assertEquals("Boss", customBlockOwnerOf("Boss", "missing", listOf(parent, child), family))
    }

    @Test
    fun aCustomBlocksParametersAreValuesItsBlocksRead() {
        val scope = BlockScope("Enemy", properties = listOf(PropertyDefinition.Number("health")))
        val event = customBlock("explode", listOf(strength))
        assertEquals(listOf(strength, PropertyDefinition.Number("health")), scope.forEvent(event).properties)
        assertEquals(scope.copy(eventType = EventType.EVERY_FRAME), scope.forEvent(EventDefinition(EventType.EVERY_FRAME)))
        assertTrue(scope.forEvent(event).hasProperty(PropertyReference("strength", PropertyKind.NUMBER)))
    }

    @Test
    fun aCallThatWouldRunItsOwnCustomBlockAgainIsTold() {
        val ping = customBlock("ping", blocks = listOf(BlockDefinition.CallBlock("pong")))
        val pong = customBlock("pong", blocks = listOf(BlockDefinition.CallBlock("tick", manager = "Game")))
        val game = ManagerTypeDefinition("Game", events = listOf(customBlock("tick"), customBlock("tock", blocks = listOf(BlockDefinition.CallBlock("tick")))))
        val actor = ActorTypeDefinition("Ball", events = listOf(ping, pong))
        val types = listOf(actor, game)
        val scope = BlockScope.of(actor, types)
        assertTrue(scope.forEvent(pong).wouldRecurse(CustomBlockCalls.Key("Ball", "ping")))
        assertTrue(scope.forEvent(ping).wouldRecurse(CustomBlockCalls.Key("Ball", "ping")))
        assertFalse(scope.forEvent(ping).wouldRecurse(CustomBlockCalls.Key("Game", "tick")))
        assertFalse(scope.forEvent(EventDefinition(EventType.EVERY_FRAME)).wouldRecurse(CustomBlockCalls.Key("Ball", "ping")))
        val gameScope = BlockScope.of(game, types)
        assertTrue(gameScope.forEvent(game.events[0]).wouldRecurse(CustomBlockCalls.Key("Game", "tock")))
    }

    @Test
    fun aParentsBlocksCallingACustomBlockReachEveryChildsReplacingIt() {
        val parent = ActorTypeDefinition("Enemy", events = listOf(customBlock("hit", blocks = listOf(BlockDefinition.CallBlock("die"))), customBlock("die")))
        val child = ActorTypeDefinition("Boss", parent = "Enemy", events = listOf(customBlock("die", blocks = listOf(BlockDefinition.CallBlock("hit")))))
        val calls = CustomBlockCalls(listOf(parent, child))
        assertTrue(calls.reaches(CustomBlockCalls.Key("Enemy", "hit"), CustomBlockCalls.Key("Enemy", "hit")))
        assertEquals(CustomBlockCalls.Key("Enemy", "die"), calls.keyOf("Boss", "die"))
    }

    @Test
    fun anEmptyParameterListIsLeftOutOfTheFileAndTheFieldsOnlyCustomBlocksHaveAreRead() {
        val json = Json { encodeDefaults = true; explicitNulls = false }
        val event = EventDefinition(EventType.EVERY_FRAME)
        assertEquals("""{"type":"everyFrame","blocks":[]}""", json.encodeToString(EventDefinition.serializer(), event))
        val custom = customBlock("explode", listOf(strength))
        assertEquals(custom, json.decodeFromString(EventDefinition.serializer(), json.encodeToString(EventDefinition.serializer(), custom)))
        assertEquals("explode", custom.trigger.customBlock)
        assertNull(EventDefinition(EventType.EVERY_FRAME, name = "explode").trigger.customBlock)
    }

    @Test
    fun aRemovedParameterLeavesItsStartingValueBehind() {
        val event = customBlock(
            "explode",
            listOf(strength),
            listOf(
                BlockDefinition.SetNumber("score", NumberValue.Property("strength")),
                BlockDefinition.ChangeNumber("strength", NumberValue.Fixed(1f)),
                BlockDefinition.Log("{strength} {score}"),
            ),
        )
        val type = ActorTypeDefinition("Enemy", properties = listOf(PropertyDefinition.Number("score")), events = listOf(event))
        val removed = type.withParameterRemoved("explode", "strength").events.single()
        assertEquals(emptyList(), removed.parameters)
        assertEquals(listOf(BlockDefinition.SetNumber("score", NumberValue.Fixed(3f)), BlockDefinition.Log("strength {score}")), removed.blocks)
        assertFalse(isOwnValueCheckedOrNamedInKotlin(event, "strength"))
        assertTrue(isOwnValueCheckedOrNamedInKotlin(event.copy(blocks = listOf(BlockDefinition.Kotlin("println(strength)"))), "strength"))
    }

    @Test
    fun renamesReachTheBodyTheCallsAndTheirKotlin() {
        val type = ActorTypeDefinition(
            "Enemy",
            events = listOf(
                customBlock("explode", listOf(strength), listOf(BlockDefinition.Log("{strength}"), BlockDefinition.Kotlin("val twice = strength * 2"))),
                EventDefinition(
                    EventType.EVERY_FRAME,
                    blocks = listOf(BlockDefinition.CallBlock("explode", arguments = listOf(BlockArgument.Number("strength", NumberValue.Fixed(5f)))), BlockDefinition.Kotlin("explode(1f)")),
                ),
            ),
        )
        val callers = CustomBlockCallers("explode", manager = null)
        val renamed = type.withCustomBlockDeclarationRenamed("explode", "blowUp").withCustomBlockCallsRenamed(callers, "blowUp")
        assertEquals("blowUp", renamed.events[0].name)
        assertEquals(listOf(BlockDefinition.CallBlock("blowUp", arguments = listOf(BlockArgument.Number("strength", NumberValue.Fixed(5f)))), BlockDefinition.Kotlin("blowUp(1f)")), renamed.events[1].blocks)
        val parameterRenamed = type.withParameterRenamed("explode", "strength", "power").withArgumentsRenamed(callers, "strength", "power")
        assertEquals(listOf(PropertyDefinition.Number("power", 3f)), parameterRenamed.events[0].parameters)
        assertEquals(listOf(BlockDefinition.Log("{power}"), BlockDefinition.Kotlin("val twice = power * 2")), parameterRenamed.events[0].blocks)
        assertEquals("power", (parameterRenamed.events[1].blocks[0] as BlockDefinition.CallBlock).arguments.single().parameter)
    }

    @Test
    fun aManagersCallsAreTheOnesNamingIt() {
        val callers = CustomBlockCallers("reset", manager = "Game")
        assertTrue(callers.isCalledBy("Ball", BlockDefinition.CallBlock("reset", manager = "Game")))
        assertFalse(callers.isCalledBy("Ball", BlockDefinition.CallBlock("reset")))
        assertTrue(callers.isCalledBy("Game", BlockDefinition.CallBlock("reset")))
        val renamed = ActorTypeDefinition("Ball", events = listOf(EventDefinition(EventType.EVERY_FRAME, blocks = listOf(BlockDefinition.Kotlin("gameManager.reset()\nreset()")))))
            .withCustomBlockCallsRenamed(callers, "restart")
        assertEquals(BlockDefinition.Kotlin("gameManager.restart()\nreset()"), renamed.events.single().blocks.single())
    }

    @Test
    fun aReferenceOfAnotherKindToARemovedParameterIsLeftAlone() {
        val misread = BlockDefinition.SetText("label", TextValue.Property("strength"))
        val type = ActorTypeDefinition("Enemy", events = listOf(customBlock("explode", listOf(strength), listOf(misread))))
        assertEquals(listOf(misread), type.withParameterRemoved("explode", "strength").events.single().blocks)
    }

    @Test
    fun aRenamedCustomBlocksKotlinCallsFollowButALocalOfItsNameDoesNot() {
        val code = "val boost = 2f\nboost()\nthis.boost ()"
        val type = ActorTypeDefinition("Enemy", events = listOf(EventDefinition(EventType.EVERY_FRAME, blocks = listOf(BlockDefinition.Kotlin(code)))))
        val renamed = type.withCustomBlockCallsRenamed(CustomBlockCallers("boost", manager = null), "jump")
        assertEquals(BlockDefinition.Kotlin("val boost = 2f\njump()\nthis.jump ()"), renamed.events.single().blocks.single())
    }

    @Test
    fun aTwoStepRecursionIsFoundWhereverItComesFrom() {
        val ping = customBlock("ping", blocks = listOf(BlockDefinition.CallBlock("pong")))
        val pong = customBlock("pong", blocks = listOf(BlockDefinition.CallBlock("ping")))
        assertTrue(CustomBlockCalls(listOf(ActorTypeDefinition("Ball", events = listOf(ping, pong)))).firstRecursive() != null)
        assertNull(CustomBlockCalls(listOf(ActorTypeDefinition("Ball", events = listOf(ping, customBlock("pong"))))).firstRecursive())
    }

    @Test
    fun aRemovedParameterOfAnyKindLeavesItsStartingValueWhereItWasRead() {
        val event = EventDefinition(
            EventType.CUSTOM_BLOCK,
            name = "travel",
            parameters = listOf(PropertyDefinition.Sound("cry", "files/sounds/hit.wav"), PropertyDefinition.Scene("to", "cave"), PropertyDefinition.Key("hotkey", KeyChoice.ENTER)),
            blocks = listOf(
                BlockDefinition.PlaySound(SoundValue.Property("cry")),
                BlockDefinition.If(ConditionDefinition.KeyHeld(KeyValue.Property("hotkey"))),
                BlockDefinition.GoToScene(SceneValue.Property("to")),
                BlockDefinition.End,
            ),
        )
        val type = ManagerTypeDefinition("Game", events = listOf(event))
        val removed = type.withParameterRemoved("travel", "cry").withParameterRemoved("travel", "to").withParameterRemoved("travel", "hotkey").events.single()
        assertEquals(
            listOf(
                BlockDefinition.PlaySound(SoundValue.Fixed("files/sounds/hit.wav")),
                BlockDefinition.If(ConditionDefinition.KeyHeld(KeyValue.Fixed(KeyChoice.ENTER))),
                BlockDefinition.GoToScene(SceneValue.Fixed("cave")),
                BlockDefinition.End,
            ),
            removed.blocks,
        )
    }
}
