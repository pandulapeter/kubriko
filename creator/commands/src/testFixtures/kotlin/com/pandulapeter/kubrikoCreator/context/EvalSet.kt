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
import com.pandulapeter.kubrikoCreator.actors.ColorValue
import com.pandulapeter.kubrikoCreator.actors.Comparison
import com.pandulapeter.kubrikoCreator.actors.ConditionDefinition
import com.pandulapeter.kubrikoCreator.actors.ConversationBlock
import com.pandulapeter.kubrikoCreator.actors.EventType
import com.pandulapeter.kubrikoCreator.actors.KeyChoice
import com.pandulapeter.kubrikoCreator.actors.ListBlock
import com.pandulapeter.kubrikoCreator.actors.ListChange
import com.pandulapeter.kubrikoCreator.actors.ManagerTypeDefinition
import com.pandulapeter.kubrikoCreator.actors.NumberValue
import com.pandulapeter.kubrikoCreator.actors.PropertyDefinition
import com.pandulapeter.kubrikoCreator.actors.SavingBlock
import com.pandulapeter.kubrikoCreator.actors.ScreenPosition
import com.pandulapeter.kubrikoCreator.actors.Speaker
import com.pandulapeter.kubrikoCreator.actors.TextFont
import com.pandulapeter.kubrikoCreator.actors.TextValue
import com.pandulapeter.kubrikoCreator.actors.TimeBlock
import com.pandulapeter.kubrikoCreator.actors.ToggleValue
import com.pandulapeter.kubrikoCreator.actors.WhichActors
import com.pandulapeter.kubrikoCreator.actors.customBlockCalls
import com.pandulapeter.kubrikoCreator.actors.fixedKey
import com.pandulapeter.kubrikoCreator.actors.fixedName
import com.pandulapeter.kubrikoCreator.commands.CommandContext
import com.pandulapeter.kubrikoCreator.scenes.ManagerSceneValues
import com.pandulapeter.kubrikoCreator.scenes.SceneDocument
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.floatOrNull
import kotlinx.serialization.json.jsonObject
import java.io.File
import kotlin.math.hypot
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertTrue

/**
 * Realistic requests on [BreakoutFixture] (or on an empty project), each with a check of what the project has to become,
 * worded loosely enough that any reasonable way of doing it passes. The live run (`EvalSetLiveTest`) has the
 * real agent answer each one.
 */
public object EvalSet {

    /**
     * @param id Names it when only some requests are asked.
     * @param text What the user asks, word for word.
     * @param isBlank Whether it is asked of an empty project rather than of [BreakoutFixture].
     * @param files The hand-written files the project has besides, by their paths in it.
     * @param check Fails when the project isn't what [text] asks for.
     */
    public class Request(
        public val id: String,
        public val text: String,
        public val isBlank: Boolean = false,
        public val files: Map<String, String> = emptyMap(),
        public val check: (CommandContext) -> Unit,
    )

    private const val WATER_PATH = "src/commonMain/kotlin/io/game/graphics/Water.kt"
    private val WATER = """
        package io.game.graphics

        import androidx.compose.ui.graphics.Color

        /**
         * The color the sea is drawn in.
         */
        internal fun waterColor(isNight: Boolean): Color = if (isNight) Color(0xFF2F6690) else Color(0xFF3A7CA5)
    """.trimIndent() + "\n"
    private const val ROADS_PATH = "src/commonMain/kotlin/io/game/world/Roads.kt"
    private val ROADS = """
        package io.game.world

        /**
         * What the world knows of the road through the village.
         */
        internal object Roads {
            private var fallenTrees = 0

            val isBlocked: Boolean get() = fallenTrees > 0

            fun onTreeFell() {
                fallenTrees++
            }

            fun onTreeCleared() {
                fallenTrees--
            }
        }
    """.trimIndent() + "\n"

    public val requests: List<Request> = listOf(
        Request("ball-starts-faster", "Make the Ball start faster.") { context -> assertBallStartsFaster(context) },
        Request("bat", "Add a Bat that the player moves with A and D without it leaving the screen, and place it in level-1.") { context ->
            val bat = context.actorType("Bat")
            val keys = bat.events.filter { it.type == EventType.KEY_PRESSED || it.type == EventType.KEY_HELD }.map { it.key } +
                bat.events.flatMap { it.blocks }.mapNotNull { ((it as? BlockDefinition.If)?.condition as? ConditionDefinition.KeyHeld)?.key?.fixedKey }
            val steersWithWasd = bat.events.any { event -> event.blocks.any { it is BlockDefinition.MoveWithKeys && it.keys.usesWasd } }
            assertTrue(steersWithWasd || (KeyChoice.of("A") in keys && KeyChoice.of("D") in keys), "The Bat reacts to $keys.")
            assertTrue(bat.staysInsideScene, "The Bat can leave the Scene.")
            assertTrue(SceneDocument.parse(context.scenes.read("level-1")!!).any { it.typeId == "Bat" }, "No Bat is placed in level-1.")
        },
        Request("bricks-give-20-points", "Make every Brick give 20 points.") { context ->
            val scoring = context.blocks().filterIsInstance<BlockDefinition.ChangeNumber>().filter { it.property == "score" }
            assertEquals(listOf<NumberValue>(NumberValue.Fixed(20f)), scoring.map { it.by }.distinct(), "The score changes by ${scoring.map { it.by }}.")
        },
        Request("log-when-the-game-starts", "Log a message when the game starts.") { context ->
            val events = context.blockTypes!!.types.value.filterIsInstance<ManagerTypeDefinition>().flatMap { it.events }
            assertTrue(events.any { event -> event.type == EventType.GAME_STARTED && event.blocks.any { it is BlockDefinition.Log } }, "No Manager type logs when the game starts.")
        },
        Request("score-at-the-top", "Show the score at the top center of the screen instead of the top left.") { context ->
            val score = context.managerType("Game").texts.filter { "{score}" in it.text }
            assertEquals(listOf(ScreenPosition.TOP), score.map { it.position }, "The score is shown at ${score.map { it.position }}.")
        },
        Request("screenplay-follows-a-change", "Write the first page of the screenplay, then make the Ball start faster and say so there.") { context ->
            assertBallStartsFaster(context)
            val page = context.screenplay.read("README").orEmpty()
            assertTrue(Regex("fast|speed|quick", RegexOption.IGNORE_CASE).containsMatchIn(page), "The first page doesn't say the Ball is faster: $page")
        },
        Request(
            "paddle-stops-on-release",
            "The Paddle should stop once neither arrow key is held, but now it stops whenever Left isn't held, even while Right is.",
        ) { context ->
            val everyFrame = context.actorType("Paddle").events.filter { it.type == EventType.EVERY_FRAME }.map { it.blocks }
            listOf(emptySet(), setOf(KeyChoice.LEFT), setOf(KeyChoice.RIGHT), setOf(KeyChoice.LEFT, KeyChoice.RIGHT)).forEach { held ->
                val stops = everyFrame.map { stopsWhile(it, held) }
                assertTrue(null !in stops, "The Paddle's Every frame Events check more than which keys are held: $everyFrame")
                assertEquals(held.isEmpty(), true in stops, "With $held held, the Paddle ${if (true in stops) "stops" else "doesn't stop"}.")
            }
        },
        Request("game-over-text", "Give Game an isOver toggle, and while it's on, show \"Game over\" in the middle of the screen in bold serif letters.") { context ->
            val game = context.managerType("Game")
            val toggles = game.properties.filterIsInstance<PropertyDefinition.Toggle>().map { it.name }
            val texts = game.texts.filter { it.text.contains("game over", ignoreCase = true) }
            assertTrue(
                texts.any { text ->
                    val shownWhen = text.shownWhen as? ConditionDefinition.Toggle
                    text.position == ScreenPosition.CENTER && text.font == TextFont.SERIF && text.isBold &&
                        shownWhen != null && shownWhen.isOn == ToggleValue.Fixed(true) && shownWhen.property in toggles && shownWhen.manager in setOf(null, "Game")
                },
                "No bold serif Game over text in the middle shows while a toggle of Game is on: $texts",
            )
        },
        Request("level-1-starts-with-5-lives", "Have the level-1 Scene give Game 5 lives when it starts; other levels keep Game's usual 3.") { context ->
            val lives = context.managerType("Game").properties.filterIsInstance<PropertyDefinition.Number>().single { it.name == "lives" }
            assertEquals(3f, lives.initialValue, "Game's lives start at ${lives.initialValue} everywhere.")
            val values = ManagerSceneValues.valuesByManagerType(SceneDocument.parse(context.scenes.read("level-1")!!), setOf("Game"))["Game"]
            assertEquals(5f, (values?.get("lives") as? JsonPrimitive)?.floatOrNull, "level-1 gives Game $values.")
        },
        Request("paddle-hit-color", "Give the Paddle a color Property, hitColor, and turn the Paddle that color whenever the Ball hits it.") { context ->
            val paddle = context.actorType("Paddle")
            val colors = paddle.properties.filterIsInstance<PropertyDefinition.Color>().map { it.name }
            val setColors = paddle.events.flatMap { it.blocks }.filterIsInstance<BlockDefinition.SetColor>()
            assertTrue(
                setColors.any { block -> block.colors.any { it is ColorValue.Property && it.manager == null && it.property in colors } },
                "The Paddle's color Properties are $colors, and it sets its color with $setColors.",
            )
        },
        Request("spawner", "Add a Spawner Actor type that adds an Actor of a type it keeps in a Property, Brick to begin with, every 2 seconds.") { context ->
            val spawner = context.actorType("Spawner")
            val types = spawner.properties.filterIsInstance<PropertyDefinition.ActorType>().filter { it.initialValue == "Brick" }.map { it.name }
            val adds = spawner.events.flatMap { it.blocks }.filterIsInstance<BlockDefinition.AddActor>()
            assertTrue(
                adds.any { add -> add.actorType.let { it is ActorTypeValue.Property && it.manager == null && it.property in types } },
                "The Spawner's Actor type Properties starting at Brick are $types, and it adds Actors with $adds.",
            )
        },
        Request("paddle-moves-with-keys", "Simplify how the Paddle moves: one Move with keys Block on the arrow keys instead of its key Events.") { context ->
            val paddle = context.actorType("Paddle")
            val everyFrame = paddle.events.filter { it.type == EventType.EVERY_FRAME }.flatMap { it.blocks }
            assertTrue(everyFrame.any { it is BlockDefinition.MoveWithKeys && it.keys.usesArrows }, "The Paddle's Every frame Events are $everyFrame.")
            assertTrue(BlockDefinition.Stop() !in everyFrame, "The Paddle still stops every frame: $everyFrame")
            assertEquals(emptyList(), paddle.events.filter { it.type == EventType.KEY_PRESSED }, "The Paddle keeps key Events.")
        },
        Request("win-when-bricks-are-gone", "Go to a new win Scene once the last Brick is broken.") { context ->
            val removals = context.blockTypes!!.types.value.filterIsInstance<ManagerTypeDefinition>().flatMap { it.events }
                .filter { it.type == EventType.ACTOR_REMOVED && it.otherActorType == "Brick" }
            assertTrue(
                removals.any { event ->
                    event.blocks.any { block -> block is BlockDefinition.If && block.condition.holdsOnlyWithoutBricks() } &&
                        event.blocks.any { block -> (block as? BlockDefinition.GoToScene)?.scene?.fixedName?.let { it != "level-1" && context.scenes.exists(it) } == true }
                },
                "No Manager type goes to a Scene of its own once no Brick is left: $removals",
            )
        },
        Request(
            "brick-broken-event",
            "When the Ball breaks a Brick, the Paddle should turn a random color and Game should count it in a new bricksBroken number. Have the Ball send a custom Event that both of them receive, rather than changing them itself.",
        ) { context ->
            val customEvents = context.blockTypes!!.customEvents.value.map { it.name }
            val sent = context.actorType("Ball").events.filter { it.type == EventType.COLLISION && it.otherActorType == "Brick" }
                .flatMap { it.blocks }.filterIsInstance<BlockDefinition.SendEvent>().map { it.event }.filter { it in customEvents }
            assertTrue(sent.isNotEmpty(), "The Ball sends no custom Event when it hits a Brick; the custom Events are $customEvents.")
            fun received(type: String) = context.blockTypes!!.get(type)!!.events.filter { it.type == EventType.CUSTOM_EVENT && it.customEvent in sent }.flatMap { it.blocks }
            assertTrue(received("Paddle").any { it is BlockDefinition.SetColor }, "The Paddle doesn't change its color when it receives $sent: ${received("Paddle")}")
            val counted = context.managerType("Game").properties.filterIsInstance<PropertyDefinition.Number>().map { it.name }.filter { it.equals("bricksBroken", ignoreCase = true) }
            assertTrue(
                received("Game").any { it is BlockDefinition.ChangeNumber && it.property in counted && it.manager in setOf(null, "Game") },
                "Game doesn't count the broken Bricks ($counted) when it receives $sent: ${received("Game")}",
            )
        },
        Request(
            "bomb",
            "When the player presses B, Game should take 1 off the hp of every Brick in the Scene and remove those with none left. Bricks start with 2 hp. Do it all in Game, without giving Brick any Events.",
        ) { context ->
            assertEquals(2f, context.actorType("Brick").properties.filterIsInstance<PropertyDefinition.Number>().single { it.name.equals("hp", ignoreCase = true) }.initialValue)
            val blocks = context.managerType("Game").events.filter { it.type == EventType.KEY_PRESSED && it.key == KeyChoice("B") }.flatMap { it.blocks }
            assertTrue(blocks.any { it is BlockDefinition.WithActors && it.actorType == "Brick" && it.which == WhichActors.EVERY }, "Nothing runs for every Brick: $blocks")
            assertTrue(blocks.any { it is BlockDefinition.ChangeNumber && it.manager == "Brick" }, "No Brick loses hp: $blocks")
            assertTrue(BlockDefinition.RemoveOther in blocks, "No Brick is removed: $blocks")
        },
        Request(
            "explode-the-same-way",
            "Add three kinds of enemies, Slime, Bat, and Ghost, that explode in the same way when the player presses X: the camera shakes, and they are removed. I want to be able to change how they explode in one place.",
            isBlank = true,
        ) { context ->
            listOf("Slime", "Bat", "Ghost").forEach { context.actorType(it) }
            val explosions = (context.blockTypes!!.types.value.flatMap { it.events } + context.model.projectBlocks).filter { event -> event.blocks.any { it is CameraBlock.ShakeCamera } }
            assertEquals(1, explosions.size, "Exploding is in ${explosions.size} places: $explosions")
        },
        Request(
            "written-backwards",
            "Give Game a text Property called code. When the player presses A it becomes kubriko, and when the player presses B it becomes creator, each written backwards. Work out the backwards text while the game runs, since the words will change.",
        ) { context ->
            val events = context.managerType("Game").events
            assertEquals(emptyList(), events.flatMap { it.blocks }.filterIsInstance<BlockDefinition.Kotlin>(), "Game has Kotlin Blocks.")
            val written = events.filter { it.kotlinBody && it.parameters.any { parameter -> parameter is PropertyDefinition.Text } }
            assertTrue(written.isNotEmpty(), "Game has no custom Block written in Kotlin that is given a text: $events")
            listOf("A", "B").forEach { key ->
                val blocks = events.filter { it.type == EventType.KEY_PRESSED && it.key == KeyChoice(key) }.flatMap { it.blocks }
                assertTrue(written.any { block -> blocks.any { calling -> calling.customBlockCalls.any { it.block == block.name } } }, "$key doesn't run it: $blocks")
            }
        },
        Request("rename-brick", "Rename the Brick Actor type to Tile.") { context ->
            assertEquals(null, context.blockTypes!!["Brick"], "Brick is still there.")
            assertEquals("Tile", context.actorType("GoldBrick").parent, "GoldBrick's parent.")
            assertTrue(context.actorType("Ball").events.any { it.type == EventType.COLLISION && it.otherActorType == "Tile" }, "The Ball doesn't react to a Tile.")
            assertEquals(36, SceneDocument.parse(context.scenes.read("level-1")!!).count { it.typeId == "Tile" }, "The Tiles in level-1.")
        },
        Request("named-brick", "Name the Brick in the top left corner of level-1 secret, and have Game remove just that one when the player presses S.") { context ->
            val named = SceneDocument.parse(context.scenes.read("level-1")!!).filter { (Json.parseToJsonElement(it.state).jsonObject["name"] as? JsonPrimitive)?.contentOrNull == "secret" }
            assertEquals(listOf("b0"), named.map { it.id }, "The Actors named secret.")
            val blocks = context.managerType("Game").events.filter { it.type == EventType.KEY_PRESSED && it.key == KeyChoice("S") }.flatMap { it.blocks }
            assertTrue(blocks.any { it is BlockDefinition.WithActors && it.which == WhichActors.NAMED && it.name == TextValue.Fixed("secret") }, "Nothing runs for the Actor named secret: $blocks")
            assertTrue(BlockDefinition.RemoveOther in blocks, "It isn't removed: $blocks")
        },
        Request("second-ball", "When the player presses N, Game should add another Ball in the center of the Scene, with its speed Property starting at 500 instead of 300.") { context ->
            assertEquals(300f, context.actorType("Ball").properties.filterIsInstance<PropertyDefinition.Number>().single { it.name == "speed" }.initialValue, "Every Ball's speed.")
            val adds = context.managerType("Game").events.filter { it.type == EventType.KEY_PRESSED && it.key == KeyChoice("N") }.flatMap { it.blocks }.filterIsInstance<BlockDefinition.AddActor>()
            assertTrue(
                adds.any { add -> add.actorType == ActorTypeValue.Fixed("Ball") && add.arguments.any { it is BlockArgument.Number && it.parameter == "speed" && it.value == NumberValue.Fixed(500f) } },
                "Game adds $adds.",
            )
        },
        Request("bricks-take-hits", "Bricks should take 3 hits: give them a hits number starting at 3, have the Ball take 1 off the Brick it hits, and remove the Brick only when it has none left.") { context ->
            assertEquals(3f, context.actorType("Brick").properties.filterIsInstance<PropertyDefinition.Number>().single { it.name == "hits" }.initialValue, "The hits of a Brick.")
            val blocks = context.actorType("Ball").events.filter { it.type == EventType.COLLISION && it.otherActorType == "Brick" }.flatMap { it.blocks }
            assertTrue(blocks.any { it is BlockDefinition.ChangeNumber && it.manager == "Brick" && it.property == "hits" }, "The Ball takes no hit off the Brick: $blocks")
            val removal = blocks.indexOf(BlockDefinition.RemoveOther)
            val removesOnItsOwn = context.actorType("Brick").events.any { BlockDefinition.RemoveSelf in it.blocks }
            assertTrue(if (removal < 0) removesOnItsOwn else blocks.take(removal).any { it is BlockDefinition.If }, "The Brick isn't removed only once it has no hits left: $blocks")
        },
        Request("broken-list", "Give Game a text list called broken, and add the word brick to it each time the Ball breaks a Brick.") { context ->
            assertTrue(context.managerType("Game").properties.any { it is PropertyDefinition.TextList && it.name == "broken" }, "Game has no text list called broken.")
            val changes = context.blocks().filterIsInstance<ListBlock.ChangeTextList>().filter { it.property == "broken" }
            assertTrue(changes.any { it.change == ListChange.ADD && it.value == TextValue.Fixed("brick") }, "The list changes by $changes.")
        },
        Request(
            "paddle-freezes",
            "Give the Paddle two states, normal, which it starts in, and frozen. Pressing F freezes it, it thaws after 2 seconds, and it moves with the arrow keys only while it is normal.",
        ) { context ->
            val paddle = context.actorType("Paddle")
            assertEquals(listOf("normal", "frozen"), paddle.states, "The Paddle's states.")
            fun switchesTo(state: String) = paddle.events.filter { event -> event.blocks.any { it is BlockDefinition.SwitchState && it.state == state } }
            assertTrue(switchesTo("frozen").any { it.type == EventType.KEY_PRESSED && it.key == KeyChoice("F") }, "F doesn't freeze the Paddle: ${paddle.events}")
            assertTrue(switchesTo("normal").isNotEmpty(), "The Paddle never thaws: ${paddle.events}")
            val moving = paddle.events.filter { event -> event.key in setOf(KeyChoice.LEFT, KeyChoice.RIGHT) || event.blocks.any { it is BlockDefinition.MoveWithKeys } }
            assertTrue(moving.isNotEmpty() && moving.all { it.state == "normal" }, "The Paddle moves in more than its normal state: $moving")
        },
        Request(
            id = "baker-asks-for-apples",
            text = "The baker asks the player for three apples, and says thanks once the player brought them. Apples lie around, and the player walks over them to pick them up.",
            isBlank = true,
        ) { context ->
            val members = context.blockTypes!!.cast.value.map { it.name }
            val said = context.blockTypes.conversations.value.flatMap { it.blocks }.filterIsInstance<ConversationBlock.Say>()
            assertTrue(said.any { (it.speaker as? Speaker.Member)?.name in members && "apple" in it.text.lowercase() }, "No member of the cast ($members) asks for apples in a conversation: $said")
            assertTrue(said.any { it.speaker is Speaker.Member && "thank" in it.text.lowercase() }, "Nobody says thanks: $said")
            val started = context.blocks().filterIsInstance<ConversationBlock.StartConversation>().map { it.conversation }
            assertTrue(started.any { name -> context.blockTypes.conversations.value.any { it.name == name } }, "Nothing starts a conversation: $started")
        },
        Request(
            id = "lost-sheep-story",
            text = "Tell a story in this game: first the player looks for the farmer's lost sheep by walking up to it, and then has to reach the barn with it. The farmer thanks the player at the end. Show nothing new on the screen yet.",
            isBlank = true,
        ) { context ->
            val beats = context.blockTypes!!.types.value.flatMap { type -> type.events.filter { it.type == EventType.BEAT } }
            assertTrue(beats.size >= 2, "The story isn't told in beats: ${beats.map { it.name }}")
            assertTrue(beats.any { beat -> beat.blocks.any { it is TimeBlock.WaitUntil || it is TimeBlock.WaitForEvent } }, "No beat waits for anything: $beats")
        },
        Request(
            id = "saved-score",
            text = "Save the game with its score when I press S, and load the saved one when I press L.",
        ) { context ->
            val game = context.blockTypes!!.managerTypes.value.single { type -> type.properties.any { it.name == "score" } }
            assertTrue(game.isSaved, "The score isn't kept: $game")
            fun onKey(key: String) = context.blockTypes.types.value.flatMap { it.events }.filter { it.type == EventType.KEY_PRESSED && it.key == KeyChoice(key) }.flatMap { it.blocks }
            assertTrue(SavingBlock.SaveGame in onKey("S") && SavingBlock.LoadGame in onKey("L"), "The keys don't save and load: ${onKey("S")}, ${onKey("L")}")
        },
        Request(
            id = "shooter",
            text = "Make a side-scrolling shooter: the player's ship flies up and down on the left and shoots at aliens coming from the right, which explode when hit, with stars scrolling past behind.",
            isBlank = true,
        ) { context ->
            val types = context.blockTypes!!.types.value
            val blocks = context.blocks()
            fun ConditionDefinition.readsKeys(): Boolean = this is ConditionDefinition.KeyHeld || (this is ConditionDefinition.Combined && conditions.any { it.readsKeys() })
            assertTrue(
                types.any { type -> type.events.any { it.type == EventType.KEY_PRESSED || it.type == EventType.KEY_HELD } } ||
                    blocks.any { it is BlockDefinition.MoveWithKeys || (it is BlockDefinition.If && it.condition.readsKeys()) },
                "Nothing reacts to the player's keys.",
            )
            assertTrue(blocks.any { it is BlockDefinition.AddActor }, "Nothing adds Actors: no shots, aliens, or stars come.")
            assertTrue(
                types.any { type -> type.events.any { event -> event.type == EventType.COLLISION && event.blocks.any { it == BlockDefinition.RemoveOther || it == BlockDefinition.RemoveSelf } } },
                "Nothing is removed when it is hit.",
            )
            assertTrue(context.scenes.names().any { context.scenes.actors(it)?.isNotEmpty() == true }, "No Scene places an Actor.")
        },
        Request(
            id = "darker-water",
            text = "Make the water darker at night. It should look the same during the day.",
            isBlank = true,
            files = mapOf(WATER_PATH to WATER),
        ) { context ->
            val colors = Regex("0xFF([0-9A-Fa-f]{6})").findAll(File(context.project.rootDirectory, WATER_PATH).readText()).map { it.groupValues[1].uppercase() }.toList()
            assertTrue("3A7CA5" in colors, "The water's color during the day is gone: $colors")
            assertTrue("2F6690" !in colors, "The water is as bright at night as it was.")
            fun brightness(color: String) = color.chunked(2).sumOf { it.toInt(16) }
            assertTrue((colors - "3A7CA5").let { night -> night.isNotEmpty() && night.all { brightness(it) < brightness("2F6690") } }, "The water isn't darker at night: $colors")
        },
        Request(
            id = "guard-stops-at-a-blocked-road",
            text = "Add a Guard that walks to the right, but stands still while the road is blocked. The game's Kotlin code knows whether it is.",
            isBlank = true,
            files = mapOf(ROADS_PATH to ROADS),
        ) { context ->
            assertTrue("isBlocked" in File(context.project.rootDirectory, ROADS_PATH).readText(), "What the game's code knew of the road is gone.")
            val guard = context.actorType("Guard")
            assertTrue("blocked" in guard.toString().lowercase(), "The Guard doesn't ask whether the road is blocked: $guard")
            assertTrue(guard.properties.none { "blocked" in it.name.lowercase() }, "The Guard has a Property of its own for it, which nothing sets: $guard")
        },
    )

    /**
     * Whether this counts the Bricks in a way that holds once none is left, but not while one is.
     */
    private fun ConditionDefinition.holdsOnlyWithoutBricks(): Boolean {
        if (this !is ConditionDefinition.ActorCount || actorType != "Brick") return false
        val value = (value as? NumberValue.Fixed)?.value ?: return false
        fun holdsFor(count: Float) = when (comparison) {
            Comparison.LESS -> count < value
            Comparison.LESS_OR_EQUAL -> count <= value
            Comparison.EQUAL -> count == value
            Comparison.NOT_EQUAL -> count != value
            Comparison.GREATER_OR_EQUAL -> count >= value
            Comparison.GREATER -> count > value
        }
        return holdsFor(0f) && !holdsFor(1f)
    }

    /**
     * Whether [blocks] reach a Stop Block while the [held] keys are held, following their if, else, repeat, and end
     * Blocks, or null when one of their conditions is anything but which keys are held.
     */
    private fun stopsWhile(blocks: List<BlockDefinition>, held: Set<KeyChoice>): Boolean? {
        val sections = ArrayDeque<Pair<Boolean, Boolean>>()
        fun isRunning() = sections.all { (isTrue, _) -> isTrue }
        blocks.forEach { block ->
            when (block) {
                is BlockDefinition.If -> {
                    val condition = block.condition as? ConditionDefinition.KeyHeld ?: return null
                    val isTrue = (condition.key.fixedKey in held) == condition.isHeld
                    sections.addLast(isTrue to isTrue)
                }
                is BlockDefinition.Repeat -> sections.addLast(true to true)
                BlockDefinition.Else -> sections.removeLastOrNull()?.let { (_, condition) -> sections.addLast(!condition to condition) }
                BlockDefinition.End -> sections.removeLastOrNull()
                BlockDefinition.Stop() -> if (isRunning()) return true
                else -> Unit
            }
        }
        return false
    }

    private fun assertBallStartsFaster(context: CommandContext) {
        val start = context.actorType("Ball").events.first { it.type == EventType.ADDED_TO_SCENE }.blocks.filterIsInstance<BlockDefinition.SetVelocity>().last()
        val x = assertIs<NumberValue.Fixed>(start.x, "The Ball starts at $start.").value
        val y = assertIs<NumberValue.Fixed>(start.y, "The Ball starts at $start.").value
        assertTrue(hypot(x, y) > hypot(200f, -300f), "The Ball starts at $start.")
    }

    private fun CommandContext.blocks() = blockTypes!!.types.value.flatMap { type -> type.events.flatMap { it.blocks } }

    private fun CommandContext.actorType(name: String) = blockTypes!!.get(name) as ActorTypeDefinition

    private fun CommandContext.managerType(name: String) = blockTypes!!.get(name) as ManagerTypeDefinition
}
