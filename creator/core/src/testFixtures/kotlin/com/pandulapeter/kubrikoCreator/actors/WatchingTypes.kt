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

/**
 * The types the behavior tests of watching and cadence play: if Blocks running only as their condition becomes true, and
 * ones checking it every so often, each changing a Property of its own.
 */
object WatchingTypes {

    /**
     * Falls as its `hp` becomes 0 or less, in every way an if Block may watch it: with an else (`stands`), in a section
     * that runs only while its `wariness` is above 0, and checked every [CADENCE_SECONDS].
     */
    val fighter = ActorTypeDefinition(
        name = "Fighter",
        properties = listOf(PropertyDefinition.Number("hp", initialValue = 10f)) + numbers("falls", "stands", "wariness", "waryFalls", "rareFalls", "rareStands", "downs", "ups"),
        events = listOf(
            EventDefinition(
                EventType.EVERY_FRAME,
                blocks = listOf(
                    BlockDefinition.If(noHp, whenBecomesTrue = true),
                    BlockDefinition.ChangeNumber("falls"),
                    BlockDefinition.Else,
                    BlockDefinition.ChangeNumber("stands"),
                    BlockDefinition.End,
                    BlockDefinition.If(ConditionDefinition.Number("wariness")),
                    BlockDefinition.If(noHp, whenBecomesTrue = true),
                    BlockDefinition.ChangeNumber("waryFalls"),
                    BlockDefinition.End,
                    BlockDefinition.End,
                    BlockDefinition.If(noHp, checkedEvery = NumberValue.Fixed(CADENCE_SECONDS), whenBecomesTrue = true),
                    BlockDefinition.ChangeNumber("rareFalls"),
                    BlockDefinition.Else,
                    BlockDefinition.ChangeNumber("rareStands"),
                    BlockDefinition.End,
                    BlockDefinition.If(noHp, checkedEvery = NumberValue.Fixed(CADENCE_SECONDS)),
                    BlockDefinition.ChangeNumber("downs"),
                    BlockDefinition.Else,
                    BlockDefinition.ChangeNumber("ups"),
                    BlockDefinition.End,
                ),
            ),
        ),
    )

    /**
     * Checks the expensive function of the hand-written `Horizon` ([PlayableKotlin]), so every quarter of a second,
     * counting the frames its answer was yes.
     */
    val lookout = ActorTypeDefinition(
        name = "Lookout",
        properties = numbers("sightings"),
        events = listOf(
            EventDefinition(
                EventType.EVERY_FRAME,
                blocks = listOf(BlockDefinition.If(ConditionDefinition.Result("${PlayableKotlin.PACKAGE}.Horizon.showsShip")), BlockDefinition.ChangeNumber("sightings"), BlockDefinition.End),
            ),
        ),
    )

    /**
     * Counts, across the Scenes, how often there came to be any Pebbles, checked on every frame and every [LONG_CADENCE_SECONDS],
     * and none, with the frames without any and all `frames`, how many it found when there came to be any (`met`), and how
     * often its `level` rose above 0.
     */
    val census = ManagerTypeDefinition(
        name = "Census",
        properties = numbers("arrivals", "rareArrivals", "clearings", "emptyFrames", "met", "level", "starts", "frames"),
        events = listOf(
            EventDefinition(
                EventType.EVERY_FRAME,
                blocks = listOf(
                    BlockDefinition.ChangeNumber("frames"),
                    BlockDefinition.If(ConditionDefinition.ActorCount(PEBBLE, Comparison.GREATER), whenBecomesTrue = true),
                    BlockDefinition.ChangeNumber("arrivals"),
                    BlockDefinition.WithActors(PEBBLE),
                    BlockDefinition.ChangeNumber("met"),
                    BlockDefinition.End,
                    BlockDefinition.End,
                    BlockDefinition.If(ConditionDefinition.ActorCount(PEBBLE, Comparison.GREATER), checkedEvery = NumberValue.Fixed(LONG_CADENCE_SECONDS), whenBecomesTrue = true),
                    BlockDefinition.ChangeNumber("rareArrivals"),
                    BlockDefinition.End,
                    BlockDefinition.If(noPebbles, whenBecomesTrue = true),
                    BlockDefinition.ChangeNumber("clearings"),
                    BlockDefinition.End,
                    BlockDefinition.If(noPebbles),
                    BlockDefinition.ChangeNumber("emptyFrames"),
                    BlockDefinition.End,
                    BlockDefinition.If(ConditionDefinition.Number("level"), whenBecomesTrue = true),
                    BlockDefinition.ChangeNumber("starts"),
                    BlockDefinition.End,
                ),
            ),
        ),
    )

    /**
     * Counts the frames it found no Pebbles in its Scene.
     */
    val seeker = ActorTypeDefinition(
        name = "Seeker",
        properties = numbers("emptyFrames"),
        events = listOf(EventDefinition(EventType.EVERY_FRAME, blocks = listOf(BlockDefinition.If(noPebbles), BlockDefinition.ChangeNumber("emptyFrames"), BlockDefinition.End))),
    )

    val all: List<BlockTypeDefinition> = listOf(fighter, lookout, census, seeker)

    /**
     * How often a [fighter]'s rare checks are made, in seconds.
     */
    const val CADENCE_SECONDS = 0.5f

    /**
     * How often a [census]'s are.
     */
    const val LONG_CADENCE_SECONDS = 60f

    private const val PEBBLE = "Pebble"

    private val noHp get() = ConditionDefinition.Number("hp", Comparison.LESS_OR_EQUAL)

    private val noPebbles get() = ConditionDefinition.ActorCount(PEBBLE)
}
