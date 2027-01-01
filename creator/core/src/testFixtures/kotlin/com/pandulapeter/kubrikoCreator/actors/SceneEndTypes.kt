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

import com.pandulapeter.kubrikoCreator.scenes.SceneActorEntry

/**
 * The types the behavior tests of a Scene's end play: what its Actors still do once another was asked for, and until that one takes its
 * place.
 */
object SceneEndTypes {

    /**
     * Costs one of the [circus]' `lives` and goes to the Scene its `goal` names, 0 restarting the one it is in, in the Event its `way`
     * names, each of which runs on every frame: its every-frame Event (1), a Timer (2), the space bar held (3), a [wall] touched (4), its
     * state's routine (5), a state that Event switches to (6) or one its rule does (7), and a named routine (8). With [WAY_ASTRAY] it goes
     * to a Scene without a file, and then switches to a state that counts its `losses`. It counts its `frames`, `starts`, and `farewells`,
     * the `releases` of the space bar, and the `drums` it hears.
     */
    val lemming = ActorTypeDefinition(
        name = "Lemming",
        states = listOf("walking", "falling", "flying", "lost"),
        properties = numbers("way", "goal", "frames", "starts", "farewells", "releases", "drums", "losses"),
        events = listOf(
            EventDefinition(
                EventType.CUSTOM_BLOCK,
                name = "leap",
                blocks = listOf(BlockDefinition.ChangeNumber("lives", NumberValue.Fixed(-1f), manager = "Circus")) +
                    whenNumber("goal", 0, BlockDefinition.RestartScene) +
                    goals.flatMapIndexed { index, scene -> whenNumber("goal", index + 1, BlockDefinition.GoToScene(SceneValue.Fixed(scene))) },
            ),
            EventDefinition(
                EventType.ADDED_TO_SCENE,
                blocks = listOf(BlockDefinition.ChangeNumber("starts"), BlockDefinition.StartTimer("beat", NumberValue.Fixed(INSTANT), isRepeating = true), RoutineBlock.StartRoutine("run")),
            ),
            EventDefinition(
                EventType.EVERY_FRAME,
                blocks = listOf(BlockDefinition.ChangeNumber("frames")) +
                    leapOf(1) +
                    whenNumber("way", 6, BlockDefinition.SwitchState("falling")) +
                    whenNumber("way", WAY_ASTRAY, BlockDefinition.SetNumber("way"), BlockDefinition.GoToScene(SceneValue.Fixed(BEYOND)), BlockDefinition.SwitchState("lost")),
            ),
            EventDefinition(EventType.TIMER_FINISHED, timer = "beat", blocks = leapOf(2)),
            EventDefinition(EventType.KEY_HELD, key = KeyChoice.SPACE, blocks = leapOf(3)),
            EventDefinition(EventType.KEY_RELEASED, key = KeyChoice.SPACE, blocks = listOf(BlockDefinition.ChangeNumber("releases"))),
            EventDefinition(EventType.CUSTOM_EVENT, customEvent = DRUMMED, blocks = listOf(BlockDefinition.ChangeNumber("drums"))),
            EventDefinition(EventType.COLLISION, otherActorType = "Wall", blocks = leapOf(4)),
            EventDefinition(EventType.STATE_ROUTINE, state = "walking", blocks = onEveryFrame(leapOf(5))),
            EventDefinition(EventType.STATE_STARTED, state = "falling", blocks = leapOf(6)),
            EventDefinition(EventType.DECIDE_STATE, blocks = whenNumber("way", 7, BlockDefinition.SwitchState("flying"))),
            EventDefinition(EventType.STATE_STARTED, state = "flying", blocks = leapOf(7)),
            EventDefinition(EventType.STATE_STARTED, state = "lost", blocks = listOf(BlockDefinition.ChangeNumber("losses"))),
            EventDefinition(EventType.ROUTINE, routine = "run", blocks = onEveryFrame(leapOf(8))),
            EventDefinition(EventType.REMOVED_FROM_SCENE, blocks = listOf(BlockDefinition.ChangeNumber("farewells"))),
        ),
    )

    val wall = ActorTypeDefinition(name = "Wall")

    /**
     * Stays when the Scene changes, counts its `frames`, and, while it is `reckless`, costs one of the [circus]' `lives` and restarts the
     * Scene as it touches a [wall].
     */
    val acrobat = ActorTypeDefinition(
        name = "Acrobat",
        staysBetweenScenes = true,
        properties = numbers("frames", "reckless"),
        events = listOf(
            EventDefinition(EventType.EVERY_FRAME, blocks = listOf(BlockDefinition.ChangeNumber("frames"))),
            EventDefinition(
                EventType.COLLISION,
                otherActorType = "Wall",
                blocks = whenNumber("reckless", 1, BlockDefinition.ChangeNumber("lives", NumberValue.Fixed(-1f), manager = "Circus"), BlockDefinition.RestartScene),
            ),
        ),
    )

    /**
     * Stays when the Scene changes and falls and flies on by 8 on every one of its `frames`, unless [turf] throws it back up and [cliffs]
     * send it back. None of them is solid, and touching one again changes nothing, as happens while the game is paused. It counts the
     * `presses` and `releases` of the space bar it hears.
     */
    val marble = ActorTypeDefinition(
        name = "Marble",
        staysBetweenScenes = true,
        properties = numbers("frames", "across", "down", "speed", "presses", "releases"),
        events = listOf(
            EventDefinition(EventType.ADDED_TO_SCENE, blocks = listOf(BlockDefinition.SetNumber("speed", NumberValue.Fixed(MARBLE_STEP)), BlockDefinition.SetNumber("down", NumberValue.Fixed(MARBLE_Y)))),
            EventDefinition(
                EventType.EVERY_FRAME,
                blocks = listOf(BlockDefinition.ChangeNumber("frames"), BlockDefinition.ChangeNumber("across", NumberValue.Property("speed")), BlockDefinition.ChangeNumber("down", NumberValue.Fixed(MARBLE_STEP)), goToItsPlace),
            ),
            EventDefinition(EventType.COLLISION, otherActorType = "WestCliff", blocks = listOf(BlockDefinition.SetNumber("speed", NumberValue.Fixed(MARBLE_STEP)))),
            EventDefinition(EventType.COLLISION, otherActorType = "EastCliff", blocks = listOf(BlockDefinition.SetNumber("speed", NumberValue.Fixed(-MARBLE_STEP)))),
            EventDefinition(EventType.COLLISION, otherActorType = "Turf", blocks = listOf(BlockDefinition.SetNumber("down", NumberValue.Fixed(MARBLE_Y + MARBLE_ROOM / 2)), goToItsPlace)),
            EventDefinition(EventType.KEY_PRESSED, key = KeyChoice.SPACE, blocks = listOf(BlockDefinition.ChangeNumber("presses"))),
            EventDefinition(EventType.KEY_RELEASED, key = KeyChoice.SPACE, blocks = listOf(BlockDefinition.ChangeNumber("releases"))),
        ),
    )
    private val goToItsPlace get() = BlockDefinition.JumpTo(NumberValue.Property("across"), NumberValue.Property("down"))
    val cliffs = listOf(ActorTypeDefinition(name = "WestCliff"), ActorTypeDefinition(name = "EastCliff"))
    val turf = ActorTypeDefinition(name = "Turf")

    /**
     * Stays when the Scene changes and touches nobody, as a sign that the next one is loading does, and counts its `frames`.
     */
    val lantern = ActorTypeDefinition(
        name = "Lantern",
        staysBetweenScenes = true,
        properties = numbers("frames"),
        events = listOf(EventDefinition(EventType.EVERY_FRAME, blocks = listOf(BlockDefinition.ChangeNumber("frames")))),
    )

    /**
     * Stays when the Scene changes and counts its `frames`, waiting only for the sake of its family's solid [menhir].
     */
    val cairn = lantern.copy(name = "Cairn")
    val menhir = ActorTypeDefinition(name = "Menhir", parent = "Cairn", isSolid = true)

    /**
     * Has the `lives`, counts its own `frames`, and sends [DRUMMED] on each.
     */
    val circus = ManagerTypeDefinition(
        name = "Circus",
        properties = numbers("frames", "lives"),
        events = listOf(EventDefinition(EventType.EVERY_FRAME, blocks = listOf(BlockDefinition.ChangeNumber("frames"), BlockDefinition.SendEvent(DRUMMED)))),
    )

    /**
     * Extends a hand-written class that hears the keys held on every frame.
     */
    val otter = ActorTypeDefinition(name = "Otter", parent = "${PlayableKotlin.PACKAGE}.Swimmer")

    val all: List<BlockTypeDefinition> = listOf(lemming, wall, acrobat, circus, otter, marble, turf, lantern, cairn, menhir) + cliffs

    val customEvents: List<CustomEventDefinition> = listOf(CustomEventDefinition(DRUMMED))

    /**
     * Each has a [wall], whose reading a test can slow down and break off: [CLIFF], [VALLEY], and [RIDGE] with two [lemming]s at it and what keeps a [marble], [PIT] with two
     * that restart it on their first frame, and [HEATH] alone.
     */
    val scenes: Map<String, List<SceneActorEntry>> = mapOf(
        CLIFF to twoAtAWall,
        VALLEY to twoAtAWall,
        RIDGE to twoAtAWall,
        PIT to listOf(entry("Lemming", "first", LEAPING), entry("Lemming", "second", LEAPING), entry("Wall", "wall")),
        HEATH to listOf(entry("Wall", "wall")),
    )

    const val CLIFF = "Cliff"
    const val VALLEY = "Valley"
    const val BEYOND = "Beyond"
    const val RIDGE = "Ridge"
    const val PIT = "Pit"
    const val HEATH = "Heath"

    const val WAY_ASTRAY = 9

    /**
     * Where a [marble] starts, as high above the turf as it is far from either cliff, and how far it moves on a frame.
     */
    const val MARBLE_Y = 2_000f
    const val MARBLE_ROOM = 300f
    private const val MARBLE_STEP = 8f

    /**
     * The Scenes a [lemming]'s `goal` names from 1 on, of which [BEYOND] has no file.
     */
    private val goals: List<String> get() = listOf(CLIFF, VALLEY, BEYOND, RIDGE)

    private val twoAtAWall: List<SceneActorEntry> get() = listOf(entry("Lemming", "first", SIZED), entry("Lemming", "second", SIZED), entry("Wall", "wall", SIZED)) +
        listOf(
            entry("WestCliff", "west", placed(x = -MARBLE_ROOM, y = MARBLE_Y, width = 100f, height = 1_000f)),
            entry("EastCliff", "east", placed(x = MARBLE_ROOM, y = MARBLE_Y, width = 100f, height = 1_000f)),
            entry("Turf", "turf", placed(x = 0f, y = MARBLE_Y + MARBLE_ROOM, width = 1_000f, height = 100f)),
        )

    private const val DRUMMED = "Drummed"

    /**
     * The state of an Actor that has a size, as only one that does touches others.
     */
    private const val SIZED = """{"body":{"size":{"width":80.0,"height":80.0}}}"""
    private fun placed(x: Float, y: Float, width: Float, height: Float) = """{"body":{"position":{"x":$x,"y":$y},"size":{"width":$width,"height":$height},"pivot":{"x":${width / 2},"y":${height / 2}}}}"""
    private const val LEAPING = """{"way":1}"""

    /**
     * Less than any frame takes, in seconds.
     */
    private const val INSTANT = 0.001f

    private fun entry(type: String, id: String, state: String = "{}") = SceneActorEntry(typeId = type, state = state, id = id)

    private fun whenNumber(property: String, value: Int, vararg blocks: BlockDefinition) =
        listOf(BlockDefinition.If(ConditionDefinition.Number(property, Comparison.EQUAL, NumberValue.Fixed(value.toFloat()))), *blocks, BlockDefinition.End)

    private fun leapOf(way: Int) = whenNumber("way", way, BlockDefinition.CallBlock("leap"))

    private fun onEveryFrame(blocks: List<BlockDefinition>) = listOf(TimeBlock.RepeatForever) + blocks + listOf(TimeBlock.Wait(NumberValue.Fixed(0f)), BlockDefinition.End)
}
