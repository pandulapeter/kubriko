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
import com.pandulapeter.kubrikoCreator.actors.BlockArgument
import com.pandulapeter.kubrikoCreator.actors.BlockDefinition
import com.pandulapeter.kubrikoCreator.actors.ConditionDefinition
import com.pandulapeter.kubrikoCreator.actors.CustomBlockResult
import com.pandulapeter.kubrikoCreator.actors.EventDefinition
import com.pandulapeter.kubrikoCreator.actors.EventType
import com.pandulapeter.kubrikoCreator.actors.ManagerTypeDefinition
import com.pandulapeter.kubrikoCreator.actors.NumberValue
import com.pandulapeter.kubrikoCreator.actors.PropertyDefinition
import com.pandulapeter.kubrikoCreator.actors.SceneValue
import com.pandulapeter.kubrikoCreator.actors.TextValue
import com.pandulapeter.kubrikoCreator.actors.ToggleValue
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertFalse

class CustomBlockResultCodeTest {
    private val half = EventDefinition(
        type = EventType.CUSTOM_BLOCK,
        name = "half",
        parameters = listOf(PropertyDefinition.Number("of", 10f)),
        result = CustomBlockResult.NUMBER,
        blocks = listOf(BlockDefinition.ResultNumber(NumberValue.Property("of"))),
    )
    private val ready = EventDefinition(
        type = EventType.CUSTOM_BLOCK,
        name = "ready",
        result = CustomBlockResult.TOGGLE,
        blocks = listOf(BlockDefinition.If(ConditionDefinition.Toggle("isAlive")), BlockDefinition.ResultToggle(ToggleValue.Fixed(true)), BlockDefinition.End),
    )
    private val game = ManagerTypeDefinition(
        name = "Game",
        properties = listOf(PropertyDefinition.Text("title")),
        events = listOf(EventDefinition(type = EventType.CUSTOM_BLOCK, name = "greeting", result = CustomBlockResult.TEXT, blocks = listOf(BlockDefinition.ResultText(TextValue.Property("title"))))),
    )

    private fun generate(vararg events: EventDefinition) = ActorTypeCodeGenerator.generateActorType(
        ActorTypeDefinition(
            name = "Player",
            properties = listOf(PropertyDefinition.Number("speed"), PropertyDefinition.Text("name"), PropertyDefinition.Toggle("isAlive")),
            events = listOf(half, ready) + events,
        ),
        "com.example",
        managerTypes = listOf(game),
    )

    @Test
    fun aCustomBlockWithAResultReturnsItAndItsDefaultWhenNoResultBlockEndsIt() {
        val code = generate()
        assertContains(code, "fun half(of: Float): Float {\n        return of\n    }")
        assertContains(code, "fun ready(): Boolean {\n        if (isAlive) {\n            return true\n        }\n        return false\n    }")
    }

    @Test
    fun valuesAndConditionsReadResultsAndAManagersCustomBlockIsReachedThroughItsField() {
        val code = generate(
            EventDefinition(
                type = EventType.EVERY_FRAME,
                blocks = listOf(
                    BlockDefinition.SetNumber("speed", NumberValue.Result("half", arguments = listOf(BlockArgument.Number("of", NumberValue.Result("half"))))),
                    BlockDefinition.SetText("name", TextValue.Result("greeting", manager = "Game")),
                    BlockDefinition.If(ConditionDefinition.Result("ready", isOn = false)),
                    BlockDefinition.End,
                ),
            ),
        )
        assertContains(code, "speed = half(half(10f))")
        assertContains(code, "name = gameManager.greeting()")
        assertContains(code, "if (!ready()) {")
        assertContains(code, "private lateinit var gameManager: Game")
    }

    @Test
    fun aResultACustomBlockDoesNotHaveIsItsKindsDefault() {
        val code = generate(
            EventDefinition(
                type = EventType.EVERY_FRAME,
                blocks = listOf(
                    BlockDefinition.SetNumber("speed", NumberValue.Result("ready")),
                    BlockDefinition.SetText("name", TextValue.Result("missing", manager = "Game")),
                    BlockDefinition.If(ConditionDefinition.Result("half")),
                    BlockDefinition.End,
                    BlockDefinition.If(ConditionDefinition.Result("half", isOn = false)),
                    BlockDefinition.End,
                ),
            ),
        )
        assertContains(code, "speed = 0f")
        assertContains(code, "name = \"\"")
        assertContains(code, "if (false) {")
        assertContains(code, "if (true) {")
        assertFalse("gameManager" in code, code)
    }

    @Test
    fun aResultBlockOfAnotherKindIsAComment() {
        val code = generate(half.copy(name = "twice", blocks = listOf(BlockDefinition.ResultText(TextValue.Fixed("no")))))
        assertContains(code, "fun twice(of: Float): Float {\n        // This Result Block only works in a custom Block whose result is a text.\n        return 0f\n    }")
    }

    @Test
    fun aCallOfACustomBlockWhoseFunctionIsNotGeneratedLooksUpNoManager() {
        val broken = game.copy(events = listOf(game.events.single().copy(parameters = listOf(PropertyDefinition.Color("tint"), PropertyDefinition.Color("Tint")))))
        val code = ActorTypeCodeGenerator.generateActorType(
            ActorTypeDefinition(
                name = "Player",
                properties = listOf(PropertyDefinition.Text("name")),
                events = listOf(EventDefinition(type = EventType.EVERY_FRAME, blocks = listOf(BlockDefinition.SetText("name", TextValue.Result("greeting", manager = "Game"))))),
            ),
            "com.example",
            managerTypes = listOf(broken),
        )
        assertContains(code, "name = \"\"")
        assertFalse("gameManager" in code, code)
    }

    @Test
    fun aSceneParameterNamingNoneGoesNowhere() {
        val travel = EventDefinition(
            type = EventType.CUSTOM_BLOCK,
            name = "travel",
            parameters = listOf(PropertyDefinition.Scene("to")),
            blocks = listOf(BlockDefinition.GoToScene(SceneValue.Property("to")), BlockDefinition.GoToScene("cave")),
        )
        val code = generate(travel)
        assertContains(code, "to.let { _scene -> if (_scene.isNotEmpty()) generatedScenes.goTo(_scene) }")
        assertContains(code, "generatedScenes.goTo(\"cave\")")
    }
}
