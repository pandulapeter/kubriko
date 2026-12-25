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
 * The types and the Scenes the behavior tests about Actors staying when the Scene changes play: [traveler]s going from one to the other,
 * two of whom are members of the cast.
 */
object StayingTypes {

    /**
     * Counts its `frames`, the times it was `added`, and the `naps` of its state's routine. On order 1 it rests, on 2 the camera follows
     * it, on 3 it goes to [CHAPEL], and on 4 it is removed.
     */
    val traveler = ActorTypeDefinition(
        name = "Traveler",
        staysBetweenScenes = true,
        states = listOf("walking", "resting"),
        properties = numbers("order", "frames", "added", "naps"),
        events = listOf(
            EventDefinition(EventType.ADDED_TO_SCENE, blocks = listOf(BlockDefinition.ChangeNumber("added"))),
            EventDefinition(
                EventType.EVERY_FRAME,
                blocks = listOf(BlockDefinition.ChangeNumber("frames")) + order(1, BlockDefinition.SwitchState("resting")) + order(2, CameraBlock.FollowWithCamera) +
                    order(3, BlockDefinition.GoToScene(CHAPEL)) + order(4, BlockDefinition.RemoveSelf),
            ),
            EventDefinition(
                EventType.STATE_ROUTINE,
                state = "resting",
                blocks = listOf(TimeBlock.RepeatForever, TimeBlock.Wait(NumberValue.Fixed(NAP_SECONDS)), BlockDefinition.ChangeNumber("naps"), BlockDefinition.End),
            ),
        ),
    )

    /**
     * A traveler that leaves with its Scene.
     */
    val local = ActorTypeDefinition(name = "LocalTraveler", parent = "Traveler", staysBetweenScenes = false)

    /**
     * Counts the travelers it saw added and removed, and the frames there were none of them on, once there was one.
     */
    val gate = ManagerTypeDefinition(
        name = "TownGate",
        properties = numbers("arrivals", "departures", "empty"),
        events = listOf(
            EventDefinition(EventType.ACTOR_ADDED, otherActorType = "Traveler", blocks = listOf(BlockDefinition.ChangeNumber("arrivals"))),
            EventDefinition(EventType.ACTOR_REMOVED, otherActorType = "Traveler", blocks = listOf(BlockDefinition.ChangeNumber("departures"))),
            EventDefinition(
                EventType.EVERY_FRAME,
                blocks = listOf(
                    BlockDefinition.If(ConditionDefinition.Number("arrivals", Comparison.GREATER)),
                    BlockDefinition.If(ConditionDefinition.ActorCount("Traveler")),
                    BlockDefinition.ChangeNumber("empty"),
                    BlockDefinition.End,
                    BlockDefinition.End,
                ),
            ),
        ),
    )

    /**
     * A story whose first beat ends in another Scene, once its `sails` are set.
     */
    val voyage = ManagerTypeDefinition(
        name = "Voyage",
        properties = numbers("sails"),
        events = listOf(
            EventDefinition(EventType.BEAT, name = "Ashore", blocks = listOf(TimeBlock.WaitUntil(ConditionDefinition.Number("sails", Comparison.GREATER)), BlockDefinition.GoToScene(HARBOR))),
            EventDefinition(EventType.BEAT, name = "Aboard", blocks = listOf(TimeBlock.WaitUntil(ConditionDefinition.Number("sails", Comparison.EQUAL, NumberValue.Fixed(9f))))),
        ),
    )

    val all: List<BlockTypeDefinition> = listOf(traveler, local, gate, voyage)

    val cast: List<CastMemberDefinition> = listOf(CastMemberDefinition(ABBOT, traveler.name), CastMemberDefinition(PRIOR, traveler.name))

    /**
     * [TRAIL] and [CHAPEL] place a traveler, a local one, and one more Actor, [ABBEY] only the abbot, [PRIORY] both members and a
     * traveler who is nobody in particular, and [HARBOR] nobody.
     */
    val scenes: Map<String, List<SceneActorEntry>> = mapOf(
        TRAIL to listOf(placedAt(x = TRAIL_X, traveler.name), placedAt(x = -TRAIL_X, local.name), placedAt(x = 0f, "Pebble")),
        CHAPEL to listOf(placedAt(x = CHAPEL_X, traveler.name), placedAt(x = -CHAPEL_X, local.name), placedAt(x = 0f, "Pebble")),
        ABBEY to listOf(placedAt(x = 0f, traveler.name, ABBOT)),
        PRIORY to listOf(placedAt(x = 0f, traveler.name, PRIOR), placedAt(x = 50f, traveler.name, ABBOT), placedAt(x = -50f, traveler.name)),
        HARBOR to emptyList(),
    )

    private fun placedAt(x: Float, type: String, member: String? = null): SceneActorEntry {
        val castMember = member?.let { ""","${CastMembers.PROPERTY}":"$it"""" }.orEmpty()
        return SceneActorEntry(typeId = type, state = """{"body":{"position":{"x":$x,"y":0.0}}$castMember}""", id = type + member.orEmpty())
    }

    private const val ABBOT = "Abbot"
    private const val PRIOR = "Prior"
    const val TRAIL = "Trail"
    const val CHAPEL = "Chapel"
    private const val ABBEY = "Abbey"
    private const val PRIORY = "Priory"
    private const val HARBOR = "Harbor"
    const val TRAIL_X = 100f
    const val CHAPEL_X = 300f
    const val NAP_SECONDS = 0.5f
}
