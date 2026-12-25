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
import com.pandulapeter.kubrikoCreator.actors.ActorTypeValue
import com.pandulapeter.kubrikoCreator.actors.BlockArgument
import com.pandulapeter.kubrikoCreator.actors.BlockDefinition
import com.pandulapeter.kubrikoCreator.actors.CameraBlock
import com.pandulapeter.kubrikoCreator.actors.CastMemberDefinition
import com.pandulapeter.kubrikoCreator.actors.Comparison
import com.pandulapeter.kubrikoCreator.actors.ConditionDefinition
import com.pandulapeter.kubrikoCreator.actors.ConversationBlock
import com.pandulapeter.kubrikoCreator.actors.CustomBlockResult
import com.pandulapeter.kubrikoCreator.actors.CustomEventDefinition
import com.pandulapeter.kubrikoCreator.actors.DefinitionKinds
import com.pandulapeter.kubrikoCreator.actors.EventDefinition
import com.pandulapeter.kubrikoCreator.actors.EventType
import com.pandulapeter.kubrikoCreator.actors.KeyChoice
import com.pandulapeter.kubrikoCreator.actors.ListBlock
import com.pandulapeter.kubrikoCreator.actors.ManagerTypeDefinition
import com.pandulapeter.kubrikoCreator.actors.NumberValue
import com.pandulapeter.kubrikoCreator.actors.PropertyDefinition
import com.pandulapeter.kubrikoCreator.actors.SavingBlock
import com.pandulapeter.kubrikoCreator.actors.Speaker
import com.pandulapeter.kubrikoCreator.actors.TextValue
import com.pandulapeter.kubrikoCreator.actors.TimeBlock
import com.pandulapeter.kubrikoCreator.actors.WhichActors
import com.pandulapeter.kubrikoCreator.commands.CommandContext
import com.pandulapeter.kubrikoCreator.commands.CommandExecutor
import com.pandulapeter.kubrikoCreator.commands.CommandOutcome
import com.pandulapeter.kubrikoCreator.commands.commandContext
import com.pandulapeter.kubrikoCreator.commands.testScope
import com.pandulapeter.kubrikoCreator.foundation.EditorMutation
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.put
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertIs

/**
 * Holds the checks of [EvalSet] to what they are for, since a live run is too dear to find one that can't pass, or can't fail.
 */
@OptIn(EditorMutation::class)
class EvalSetTest {

    @Test
    fun noRequestIsAlreadyDone() = runTest {
        EvalSet.requests.forEach { request -> assertFailsWith<Throwable>("\"${request.id}\" passes on a project nothing was done to.") { request.check(project(request.isBlank, request.files)) } }
    }

    @Test
    fun enemiesCallingOneCustomBlockPass() = runTest {
        val context = project(isBlank = true)
        val explode = EventDefinition(EventType.CUSTOM_BLOCK, name = "explode", blocks = listOf(CameraBlock.ShakeCamera(), BlockDefinition.RemoveSelf))
        val exploding = listOf(EventDefinition(EventType.KEY_PRESSED, key = KeyChoice("X"), blocks = listOf(BlockDefinition.CallBlock("explode"))))
        context.blockTypes!!.put(ActorTypeDefinition("Enemy", events = listOf(explode)))
        listOf("Slime", "Bat", "Ghost").forEach { context.blockTypes.put(ActorTypeDefinition(it, parent = "Enemy", events = exploding)) }
        check("explode-the-same-way", context)
    }

    @Test
    fun aKotlinBodyRunByBothKeysPasses() = runTest {
        val context = project()
        val backwards = EventDefinition(EventType.CUSTOM_BLOCK, name = "backwards", kotlinBody = true, parameters = listOf(PropertyDefinition.Text("word")), result = CustomBlockResult.TEXT)
        val pressed = mapOf("A" to "kubriko", "B" to "creator").map { (key, word) ->
            EventDefinition(EventType.KEY_PRESSED, key = KeyChoice(key), blocks = listOf(BlockDefinition.SetText("code", TextValue.Result("backwards", arguments = listOf(BlockArgument.Text("word", TextValue.Fixed(word)))))))
        }
        val game = BreakoutFixture.game
        context.blockTypes!!.put(game.copy(properties = game.properties + PropertyDefinition.Text("code"), events = game.events + backwards + pressed))
        check("written-backwards", context)
    }

    @Test
    fun aBrickRenamedWithTheToolPasses() = runTest {
        val context = project()
        val renaming = buildJsonObject {
            put("kind", "actorType")
            put("name", "Brick")
            put("newName", "Tile")
        }
        assertIs<CommandOutcome.Success>(CommandExecutor(context, testScope()).call("rename", renaming))
        check("rename-brick", context)
    }

    @Test
    fun aNamedBrickPasses() = runTest {
        val context = project()
        val actors = BreakoutFixture.level.map { actor -> if (actor.id == "b0") actor.copy(state = JsonObject(Json.parseToJsonElement(actor.state).jsonObject + ("name" to JsonPrimitive("secret"))).toString()) else actor }
        context.scenes.write("level-1", actors)
        context.addToGame("S", BlockDefinition.WithActors("Brick", WhichActors.NAMED, TextValue.Fixed("secret")), BlockDefinition.RemoveOther, BlockDefinition.End)
        check("named-brick", context)
    }

    @Test
    fun aBallAddedWithItsOwnSpeedPasses() = runTest {
        val context = project()
        context.addToGame("N", BlockDefinition.AddActor(ActorTypeValue.Fixed("Ball"), isRelative = false, arguments = listOf(BlockArgument.Number("speed", NumberValue.Fixed(500f)))))
        check("second-ball", context)
    }

    @Test
    fun aBrickTakingHitsPasses() = runTest {
        val context = project()
        context.blockTypes!!.put(BreakoutFixture.brick.copy(properties = listOf(PropertyDefinition.Number("hits", 3f))))
        context.addToBallHittingBrick {
            listOf(
                BlockDefinition.ChangeNumber("hits", NumberValue.Fixed(-1f), manager = "Brick"),
                BlockDefinition.If(ConditionDefinition.Number("hits", Comparison.LESS_OR_EQUAL, NumberValue.Fixed(0f), manager = "Brick")),
                BlockDefinition.RemoveOther,
                BlockDefinition.End,
            )
        }
        check("bricks-take-hits", context)
    }

    @Test
    fun aListOfWhatBrokePasses() = runTest {
        val context = project()
        context.blockTypes!!.put(BreakoutFixture.game.copy(properties = BreakoutFixture.game.properties + PropertyDefinition.TextList("broken")))
        context.addToBallHittingBrick { it + ListBlock.ChangeTextList("broken", value = TextValue.Fixed("brick"), manager = "Game") }
        check("broken-list", context)
    }

    @Test
    fun aFreezingPaddlePasses() = runTest {
        val context = project()
        val paddle = BreakoutFixture.paddle
        val events = paddle.events.map { if (it.type == EventType.KEY_PRESSED) it.copy(state = "normal") else it } + listOf(
            EventDefinition(EventType.KEY_PRESSED, key = KeyChoice("F"), blocks = listOf(BlockDefinition.SwitchState("frozen"), BlockDefinition.StartTimer("thaw", NumberValue.Fixed(2f)))),
            EventDefinition(EventType.TIMER_FINISHED, timer = "thaw", blocks = listOf(BlockDefinition.SwitchState("normal"))),
        )
        context.blockTypes!!.put(paddle.copy(states = listOf("normal", "frozen"), events = events))
        check("paddle-freezes", context)
    }

    @Test
    fun aBakerWhoAsksInAConversationPasses() = runTest {
        val context = project(isBlank = true)
        val baker = ActorTypeDefinition("Villager", events = listOf(EventDefinition(EventType.ADDED_TO_SCENE, blocks = listOf(ConversationBlock.StartConversation("Apples")))))
        val apples = EventDefinition(
            EventType.CONVERSATION,
            name = "Apples",
            blocks = listOf(ConversationBlock.Say(Speaker.Member("Baker"), "Bring me three apples."), ConversationBlock.Say(Speaker.Member("Baker"), "Thanks!")),
        )
        context.blockTypes!!.put(baker)
        context.blockTypes.replaceDefinitions(DefinitionKinds.CAST, put = listOf(CastMemberDefinition("Baker", "Villager")))
        context.blockTypes.replaceDefinitions(DefinitionKinds.CONVERSATIONS, put = listOf(apples))
        check("baker-asks-for-apples", context)
    }

    @Test
    fun aStoryToldInBeatsPasses() = runTest {
        val context = project(isBlank = true)
        val beats = listOf(EventDefinition(EventType.BEAT, name = "FindTheSheep", blocks = listOf(TimeBlock.WaitForEvent("SheepFound"))), EventDefinition(EventType.BEAT, name = "ReachTheBarn"))
        val sheep = ActorTypeDefinition("Sheep", events = listOf(EventDefinition(EventType.ADDED_TO_SCENE, blocks = listOf(BlockDefinition.SendEvent("SheepFound")))))
        context.blockTypes!!.replaceDefinitions(DefinitionKinds.CUSTOM_EVENTS, put = listOf(CustomEventDefinition("SheepFound")))
        context.blockTypes.put(sheep)
        context.blockTypes.put(ManagerTypeDefinition("Story", events = beats))
        check("lost-sheep-story", context)
    }

    @Test
    fun aGameThatKeepsItsScorePasses() = runTest {
        val context = project()
        context.addToGame("S", SavingBlock.SaveGame)
        context.blockTypes!!.managerTypes.value.single { it.name == BreakoutFixture.game.name }.let { context.blockTypes.put(it.copy(isSaved = true, events = it.events + EventDefinition(EventType.KEY_PRESSED, key = KeyChoice("L"), blocks = listOf(SavingBlock.LoadGame)))) }
        check("saved-score", context)
    }

    @Test
    fun waterThatIsDarkerOnlyAtNightPasses() = runTest {
        val context = projectOf("darker-water")
        val water = File(context.project.rootDirectory, "src/commonMain/kotlin/io/game/graphics/Water.kt")
        val before = water.readText()
        water.writeText(before.replace("0xFF2F6690", "0xFF163147"))
        check("darker-water", context)
        water.writeText(before.replace("0xFF2F6690", "0xFF5F96C0"))
        assertFailsWith<AssertionError> { check("darker-water", context) }
        water.writeText(before.replace("0xFF2F6690", "0xFF163147").replace("0xFF3A7CA5", "0xFF102030"))
        assertFailsWith<AssertionError> { check("darker-water", context) }
    }

    @Test
    fun aGuardAskingTheGamesOwnCodePasses() = runTest {
        val context = projectOf("guard-stops-at-a-blocked-road")
        val asking = BlockDefinition.Kotlin("body.position += SceneOffset((if (io.game.world.Roads.isBlocked) 0f else 2f).sceneUnit, 0f.sceneUnit)")
        context.blockTypes!!.put(ActorTypeDefinition("Guard", events = listOf(EventDefinition(EventType.EVERY_FRAME, blocks = listOf(asking)))))
        check("guard-stops-at-a-blocked-road", context)
    }

    private suspend fun check(id: String, context: CommandContext) {
        val mistakes = context.projectMistakes().filterNot { "sounds/" in it.reason }
        assertEquals(emptyList(), mistakes, "What passes has no mistakes.")
        EvalSet.requests.single { it.id == id }.check(context)
    }

    private fun CommandContext.addToGame(key: String, vararg blocks: BlockDefinition) {
        blockTypes!!.put(BreakoutFixture.game.copy(events = BreakoutFixture.game.events + EventDefinition(EventType.KEY_PRESSED, key = KeyChoice(key), blocks = blocks.toList())))
    }

    private fun CommandContext.addToBallHittingBrick(change: (List<BlockDefinition>) -> List<BlockDefinition>) {
        val ball = BreakoutFixture.ball
        blockTypes!!.put(ball.copy(events = ball.events.map { if (it.otherActorType == "Brick") it.copy(blocks = change(it.blocks)) else it }))
    }

    private fun TestScope.project(isBlank: Boolean = false, files: Map<String, String> = emptyMap()): CommandContext {
        val context = if (isBlank) commandContext() else commandContext(*BreakoutFixture.types.toTypedArray())
        if (!isBlank) {
            context.scenes.write("level-1", BreakoutFixture.level)
            context.scenes.write("game-over", emptyList())
        }
        files.forEach { (path, text) -> File(context.project.rootDirectory, path).apply { parentFile.mkdirs() }.writeText(text) }
        return context
    }

    private fun TestScope.projectOf(id: String) = EvalSet.requests.single { it.id == id }.let { project(it.isBlank, it.files) }
}
