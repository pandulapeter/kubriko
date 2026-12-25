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

import com.pandulapeter.kubrikoCreator.actors.CustomBlockSentence.Part
import com.pandulapeter.kubrikoCreator.actors.codegen.KotlinBodies
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class CustomBlockSentenceTest {
    private val strength = PropertyDefinition.Number("strength")
    private val seconds = PropertyDefinition.Number("seconds")

    @Test
    fun aSentenceIsCutIntoWordsAndTheFieldsOfItsParameters() {
        assertEquals(
            listOf(Part.Words("Shake by "), Part.Parameter(strength), Part.Words(" for "), Part.Parameter(seconds), Part.Words(" seconds")),
            CustomBlockSentence.partsOf("Shake by {strength} for {seconds} seconds", listOf(strength, seconds)),
        )
        assertEquals(listOf(Part.Parameter(strength), Part.Words(" and {gone} {Game.score}")), CustomBlockSentence.partsOf("{strength} and {gone} {Game.score}", listOf(strength)))
        assertEquals(listOf(seconds), CustomBlockSentence.parametersAfter("Shake by {strength}", listOf(strength, seconds)))
        assertEquals(listOf(strength, seconds), CustomBlockSentence.parametersAfter(null, listOf(strength, seconds)))
    }

    @Test
    fun aParametersRenameAndRemovalReachTheSentence() {
        assertEquals("Shake by {power}, {Game.strength}", CustomBlockSentence.withParameterRenamed("Shake by {strength}, {Game.strength}", "strength", "power"))
        assertEquals("Shake by strength", CustomBlockSentence.withParameterAsText("Shake by {strength}", "strength"))
    }

    @Test
    fun aCategoryIsStoredAsThePalettesIdOrTheProjectsSpelling() {
        assertNull(CustomBlockCategories.canonicalOf("  ", emptyList()))
        assertNull(CustomBlockCategories.canonicalOf("Custom", emptyList()))
        assertEquals("camera", CustomBlockCategories.canonicalOf("Camera", emptyList()))
        assertEquals("Combat", CustomBlockCategories.canonicalOf(" combat ", listOf("Combat")))
        assertEquals("Weather", CustomBlockCategories.canonicalOf("Weather", listOf("Combat")))
        assertEquals("story", CustomBlockCategories.canonicalOf("Story", listOf("Combat")))
        val types = listOf(
            ActorTypeDefinition("Enemy", events = listOf(EventDefinition(EventType.CUSTOM_BLOCK, name = "a", category = "Weather"), EventDefinition(EventType.CUSTOM_BLOCK, name = "b", category = "flow"))),
            ManagerTypeDefinition("Game", events = listOf(EventDefinition(EventType.CUSTOM_BLOCK, name = "c", category = "combat"), EventDefinition(EventType.EVERY_FRAME, category = "Ignored"))),
        )
        assertEquals(listOf("combat", "Weather"), CustomBlockCategories.ownCategoriesOf(types))
    }

    @Test
    fun aKotlinBodysDeclarationIsFoundPastCommentsAndStrings() {
        val text = "// was: fun Game.half(of: Float)\nfun Game.half(of: Float, label: String = \")\"): Float {\n    return of\n}\n"
        assertEquals(
            "// was: fun Game.half(of: Float)\nfun Game.half(value: Float): Float {\n    return value\n}\n",
            KotlinBodies.withSignature(text, "Game", "half", "fun Game.half(value: Float): Float", mapOf("of" to "value")),
        )
    }
}
