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
 * The types and the cast the behavior tests of the cast play: villagers ([villager]) of whom two are members, a member in a
 * family ([sage]), and who acts on them ([crier]) and watches them ([gossip]).
 */
object CastTypes {

    /**
     * Resting or working, counting the [CHEER]s it hears (`cheers`) and what [crier]'s sections give it (`visits`), and noting
     * whether it is the farrier (`isFarrier`). From order 1 it works, and from [REMOVE_ORDER] it removes itself, noting whether it was gone
     * by then (`wasGone`).
     */
    val villager = ActorTypeDefinition(
        name = "Villager",
        states = listOf("resting", "working"),
        properties = numbers("order", "hp", "cheers", "visits", "isFarrier", "wasGone"),
        events = listOf(
            EventDefinition(
                EventType.EVERY_FRAME,
                blocks = order(1, BlockDefinition.SwitchState("working")) + order(REMOVE_ORDER, BlockDefinition.RemoveSelf) + noted("isFarrier", ConditionDefinition.CastMember("Farrier", CastCheck.THIS_ACTOR)),
            ),
            EventDefinition(EventType.REMOVED_FROM_SCENE, blocks = noted("wasGone", ConditionDefinition.CastMember("Farrier", CastCheck.GONE))),
            EventDefinition(EventType.CUSTOM_EVENT, customEvent = CHEER, blocks = listOf(BlockDefinition.ChangeNumber("cheers"))),
        ),
    )

    val hermit = ActorTypeDefinition(name = "Hermit", properties = numbers("wisdom"))
    val sage = ActorTypeDefinition(name = "Sage", parent = "Hermit", properties = numbers("age"))

    /**
     * Notes on every frame what it can tell of the farrier, and does one thing about a member per order, in the order of [orders]; its
     * `kind` names who the last two are about.
     */
    val crier = ActorTypeDefinition(
        name = "TownCrier",
        properties = numbers("order", "distance", "direction", "time", "sees", "isNear", "works", "rests", "others") + PropertyDefinition.ActorType("kind", "Farrier"),
        events = listOf(
            EventDefinition(
                EventType.EVERY_FRAME,
                blocks = listOf(
                    BlockDefinition.SetNumber("distance", NumberValue.DistanceTo("Farrier")),
                    BlockDefinition.SetNumber("direction", NumberValue.DirectionTo("Farrier")),
                    BlockDefinition.SetNumber("time", NumberValue.TimeInState("Farrier")),
                ) + noted("sees", ConditionDefinition.CanSee("Farrier", NumberValue.Fixed(SIGHT)), checkedEvery = NumberValue.Fixed(0f)) +
                    noted("isNear", ConditionDefinition.Distance(ActorTypeValue.Fixed("Farrier"), Comparison.LESS, NumberValue.Fixed(SIGHT))) +
                    noted("works", ConditionDefinition.InState("working", actorType = "Farrier")) +
                    noted("rests", ConditionDefinition.InState("working", isIn = false, actorType = "Farrier")) +
                    orders.flatMapIndexed { index, blocks -> order(index + 1, *blocks.toTypedArray()) },
            ),
            EventDefinition(EventType.ROUTINE, routine = "walk", blocks = listOf(MovingBlock.WalkTo(PlaceValue.Nearest("Farrier"), NumberValue.Fixed(SPEED)))),
        ),
    )

    private val orders: List<List<BlockDefinition>>
        get() = listOf(
            listOf(BlockDefinition.WithActors("Farrier"), BlockDefinition.ChangeNumber("visits", manager = "Villager"), BlockDefinition.End),
            listOf(BlockDefinition.SendEvent(CHEER, EventReceivers.ACTORS_OF_TYPE, "Farrier")),
            listOf(BlockDefinition.AddActor(ActorTypeValue.Fixed("Farrier"), NumberValue.Fixed(ADDED_X), isRelative = false, arguments = listOf(BlockArgument.Number("cheers", NumberValue.Fixed(7f))))),
            listOf(BlockDefinition.WithActors("Farrier"), BlockDefinition.RemoveOther, BlockDefinition.End),
            listOf(RoutineBlock.StartRoutine("walk")),
            listOf(BlockDefinition.MoveTowardsNearest(ActorTypeValue.Fixed("Farrier"), NumberValue.Fixed(SPEED))),
            listOf(
                BlockDefinition.WithActors("Villager"),
                BlockDefinition.If(ConditionDefinition.CastMember("Baker", CastCheck.OTHER_ACTOR, isSo = false)),
                BlockDefinition.ChangeNumber("visits", manager = "Villager"),
                BlockDefinition.End,
                BlockDefinition.End,
            ),
            listOf(BlockDefinition.AddActor(ActorTypeValue.Property("kind"), NumberValue.Fixed(ADDED_X), isRelative = false)),
            listOf(BlockDefinition.MoveTowardsNearest(ActorTypeValue.Property("kind"), NumberValue.Fixed(SPEED))),
        )

    /**
     * Notes on every frame who of the cast is here and gone, and visits the sage, from a Manager type. While `watches` is 1 it counts
     * the frames that find the farrier isn't here (`missed`), and while `keeps` is, it adds him on every frame.
     */
    val gossip = ManagerTypeDefinition(
        name = "Gossip",
        properties = numbers("farrierIsHere", "farrierIsGone", "bakerIsHere", "sageAge", "watches", "missed", "keeps"),
        events = listOf(
            EventDefinition(
                EventType.EVERY_FRAME,
                blocks = noted("farrierIsHere", ConditionDefinition.CastMember("Farrier")) + noted("farrierIsGone", ConditionDefinition.CastMember("Farrier", CastCheck.GONE)) +
                    noted("bakerIsHere", ConditionDefinition.CastMember("Baker")) +
                    listOf(BlockDefinition.WithActors("Merlin"), BlockDefinition.SetNumber("sageAge", NumberValue.Property("age", "Sage")), BlockDefinition.End) +
                    whileOn("watches", BlockDefinition.If(ConditionDefinition.CastMember("Farrier", isSo = false)), BlockDefinition.ChangeNumber("missed"), BlockDefinition.End) +
                    whileOn("keeps", BlockDefinition.AddActor(ActorTypeValue.Fixed("Farrier"), NumberValue.Fixed(ADDED_X), isRelative = false)),
            ),
        ),
    )

    val all: List<BlockTypeDefinition> = listOf(villager, hermit, sage, crier, gossip)

    val cast: List<CastMemberDefinition> = listOf(
        CastMemberDefinition("Farrier", villager.name, title = "The old farrier", values = listOf(PropertyDefinition.Number("hp", FARRIER_HP))),
        CastMemberDefinition("Baker", villager.name),
        CastMemberDefinition("Merlin", sage.name, values = listOf(PropertyDefinition.Number("wisdom", 9f), PropertyDefinition.Number("age", 300f))),
    )

    val customEvents: List<CustomEventDefinition> = listOf(CustomEventDefinition(CHEER))

    /**
     * Farrier is at another place in each, and says less `hp` than the cast; [HAMLET] has Baker beside him.
     */
    val scenes: Map<String, List<SceneActorEntry>> = mapOf(
        HAMLET to listOf(memberAt(x = 100f, "Farrier"), memberAt(x = -100f, "Baker"), SceneActorEntry(crier.name, """{"body":{"position":{"x":0.0,"y":0.0}}}""", id = "crier")),
        PORT to listOf(memberAt(x = 200f, "Farrier")),
    )

    private fun memberAt(x: Float, name: String) =
        SceneActorEntry(typeId = villager.name, state = """{"body":{"position":{"x":$x,"y":0.0}},"hp":1.0,"${CastMembers.PROPERTY}":"$name"}""", id = name)

    /**
     * Blocks keeping the number [property] at 1 while [condition] holds, and at 0 otherwise.
     */
    private fun noted(property: String, condition: ConditionDefinition, checkedEvery: NumberValue? = null) = listOf(
        BlockDefinition.If(condition, checkedEvery = checkedEvery),
        BlockDefinition.SetNumber(property, NumberValue.Fixed(1f)),
        BlockDefinition.Else,
        BlockDefinition.SetNumber(property),
        BlockDefinition.End,
    )

    /**
     * [blocks] on every frame the number [property] is 1.
     */
    private fun whileOn(property: String, vararg blocks: BlockDefinition) =
        listOf(BlockDefinition.If(ConditionDefinition.Number(property, Comparison.EQUAL, NumberValue.Fixed(1f))), *blocks, BlockDefinition.End)

    const val CHEER = "Cheered"
    const val HAMLET = "Hamlet"
    const val PORT = "Port"
    const val REMOVE_ORDER = 9
    const val FARRIER_HP = 5f
    const val ADDED_X = 50f
    const val SIGHT = 150f
    const val SPEED = 100f
}
