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
 * saved games keep ([ledger]) and one they don't ([weather]), a member of the cast in a Scene of their own ([wanderer]), and who saves,
 * loads, and starts over on the test's order ([scribe]).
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

    val wanderer = ActorTypeDefinition(name = "Wanderer", properties = numbers("miles"))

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

    val all: List<BlockTypeDefinition> = listOf(ledger, weather, wanderer, scribe)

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

    private const val PALMER = "Palmer"
    private const val SHRINE = "Shrine"
    private const val ROAD = "Road"
    private const val COINS = 3f
}
