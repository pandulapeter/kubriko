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
 * The types the behavior tests of saving play, beside the storyline of [StorylineTypes], which every saved game keeps: a Manager type
 * saved games keep ([ledger]) and one they don't ([weather]), a member of the cast in a Scene of their own ([wanderer]), who saves,
 * loads, and starts over on the test's order ([scribe]), and what a game does as it starts ([prompter]).
 */
object SavingTypes {

    val ledger = ManagerTypeDefinition(
        name = "Ledger",
        isSaved = true,
        properties = listOf(
            PropertyDefinition.Number("coins", COINS),
            PropertyDefinition.Text("motto", "Save often"),
            PropertyDefinition.Toggle("isOpen", true),
            PropertyDefinition.Color("ink"),
            PropertyDefinition.NumberList("marks", listOf(1f, 2f)),
            PropertyDefinition.TextList("names", listOf("Ann, Bo")),
        ),
    )

    val weather = ManagerTypeDefinition(name = "Weather", properties = numbers("rain"))

    /**
     * Has 1 `luck` as it starts.
     */
    val wanderer = ActorTypeDefinition(
        name = "Wanderer",
        properties = numbers("miles", "luck"),
        events = listOf(EventDefinition(EventType.ADDED_TO_SCENE, blocks = listOf(BlockDefinition.SetNumber("luck", NumberValue.Fixed(1f))))),
    )

    /**
     * Saves on order 1, loads on 2, starts over in [SHRINE] on 3, adds the wanderer on 4, and removes them for good on 5, noting on every
     * frame whether there is a saved game (`isSaved`).
     */
    val scribe = ActorTypeDefinition(
        name = "Scribe",
        properties = numbers("order", "isSaved"),
        events = listOf(
            EventDefinition(
                EventType.EVERY_FRAME,
                blocks = listOf(
                    BlockDefinition.SetNumber("isSaved"),
                    BlockDefinition.If(ConditionDefinition.SavedGame()),
                    BlockDefinition.SetNumber("isSaved", NumberValue.Fixed(1f)),
                    BlockDefinition.End,
                ) + order(1, SavingBlock.SaveGame) + order(2, SavingBlock.LoadGame) + order(3, SavingBlock.StartNewGame(SceneValue.Fixed(SHRINE))) +
                    order(4, BlockDefinition.AddActor(ActorTypeValue.Fixed(PALMER))) +
                    order(5, BlockDefinition.WithActors(PALMER), BlockDefinition.RemoveOther, BlockDefinition.End),
            ),
        ),
    )

    /**
     * Does what its `plan` is as the game starts: goes on with the saved game or starts a new one in [SHRINE] if there is none (1), always
     * starts a new one (2), or asks for the saved game on every frame (3).
     */
    val usher = ManagerTypeDefinition(
        name = "Prompter",
        properties = numbers("plan"),
        events = listOf(
            EventDefinition(
                EventType.GAME_STARTED,
                blocks = plan(
                    1,
                    BlockDefinition.If(ConditionDefinition.SavedGame()),
                    SavingBlock.LoadGame,
                    BlockDefinition.Else,
                    SavingBlock.StartNewGame(SceneValue.Fixed(SHRINE)),
                    BlockDefinition.End,
                ) + plan(2, SavingBlock.StartNewGame(SceneValue.Fixed(SHRINE))),
            ),
            EventDefinition(EventType.EVERY_FRAME, blocks = plan(3, SavingBlock.LoadGame)),
        ),
    )

    val all: List<BlockTypeDefinition> = listOf(ledger, weather, wanderer, scribe, usher)

    val cast: List<CastMemberDefinition> = listOf(CastMemberDefinition(PALMER, wanderer.name, values = listOf(PropertyDefinition.Number("miles", 5f))))

    /**
     * [SHRINE] has the member and a wanderer who is nobody in particular, and [ROAD] neither, but the coins the game has there.
     */
    val scenes: Map<String, List<SceneActorEntry>> = mapOf(
        SHRINE to listOf(
            SceneActorEntry(wanderer.name, """{"body":{"position":{"x":10.0,"y":20.0}},"miles":5.0,"${CastMembers.PROPERTY}":"$PALMER"}""", id = "palmer"),
            SceneActorEntry(wanderer.name, """{"body":{"position":{"x":-10.0,"y":0.0}},"miles":1.0}""", id = "other"),
            scribe(id = "scribe"),
        ),
        ROAD to listOf(scribe(id = "scribe"), SceneActorEntry(ledger.name, """{"coins":0.0}""", id = "ledger")),
    )

    private fun scribe(id: String) = SceneActorEntry(scribe.name, """{"body":{"position":{"x":0.0,"y":0.0}}}""", id = id)

    private fun plan(number: Int, vararg blocks: BlockDefinition): List<BlockDefinition> = listOf(
        BlockDefinition.If(ConditionDefinition.Number("plan", Comparison.EQUAL, NumberValue.Fixed(number.toFloat()))),
        *blocks,
        BlockDefinition.End,
    )

    private const val PALMER = "Palmer"
    private const val SHRINE = "Shrine"
    private const val ROAD = "Road"
    private const val COINS = 3f
}
