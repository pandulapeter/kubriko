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

import com.pandulapeter.kubrikoCreator.actors.ManagerTypeDefinition
import kotlin.test.Test
import kotlin.test.assertEquals

class SceneEditorLookupChecksTest {
    private val score = ManagerTypeDefinition("Score", parent = "game.Record")

    @Test
    fun anActorLookingTheManagerUpInTheSceneEditorIsFound() {
        assertEquals(listOf("Ball.kt"), filesFound("private lateinit var scoreManager: Score\noverride fun onAdded(kubriko: Kubriko) {\n    scoreManager = kubriko.get()\n}"))
        assertEquals(listOf("Ball.kt"), filesFound("override fun onAdded(kubriko: Kubriko) {\n    kubriko.get<Score>().points++\n}"))
        assertEquals(listOf("Ball.kt"), filesFound("override fun onAdded(kubriko: Kubriko) {\n    kubriko.get(Score::class)\n}"))
    }

    @Test
    fun anActorLookingItUpOnlyInTheGameIsNot() {
        assertEquals(emptyList(), filesFound("private lateinit var scoreManager: Score\noverride fun onAdded(kubriko: Kubriko) {\n    if (!generatedScenes.isInSceneEditor) scoreManager = kubriko.get()\n}"))
        assertEquals(emptyList(), filesFound("override fun onAdded(kubriko: Kubriko) {\n    if (scenes.isInSceneEditor) return\n    kubriko.get<Score>()\n}"))
        assertEquals(emptyList(), filesFound("override fun onAdded(kubriko: Kubriko) {\n    kubriko.get<ScoreBoard>() // kubriko.get<Score>()\n}"))
    }

    @Test
    fun noKotlinIsReadWithoutSuchAManagerType() =
        assertEquals(emptyList(), SceneEditorLookupChecks.of(listOf(score.copy(parent = null))) { error("The disk was read.") })

    private fun filesFound(members: String) = SceneEditorLookupChecks.of(listOf(score)) {
        mapOf("Ball.kt" to "class Ball : Editable<Ball> {\n$members\n}\n", "Hud.kt" to "fun hud(kubriko: Kubriko) = kubriko.get<Score>()\n")
    }.map { it.detail }
}
