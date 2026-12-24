/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.template

import com.pandulapeter.kubrikoCreator.project.VersionCatalog
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class ActorDescriptionUpgradeTest {

    private fun contextWith(kubrikoVersion: String?) = TemplateContext(
        packageName = "com.example.mygame",
        sourceDirectory = "src/commonMain/kotlin",
        reader = { path -> kubrikoVersion?.takeIf { path == VersionCatalog.FILE }?.let { "[versions]\nkubriko = \"$it\"\n" } },
        projectName = { "my-game" },
    )

    private val context = contextWith("0.10.1")

    @Test
    fun theEntryPointTellsWhatEachActorIsDoing() {
        val before = "package com.example.mygame\n\nimport com.example.mygame.generated.KubrikoWiring\nimport com.pandulapeter.kubriko.creator.CreatorEntryPoint\n\n" +
            "class GameEntryPoint : CreatorEntryPoint {\n    override fun getRunningInstances() = KubrikoWiring.runningInstances\n}\n"
        assertFalse(ActorDescriptionUpgrade.isDone(before, context))
        val after = ActorDescriptionUpgrade.change(before, context)
        assertEquals(
            "package com.example.mygame\n\nimport com.example.mygame.generated.KubrikoWiring\nimport com.pandulapeter.kubriko.actor.Actor\n" +
                "import com.pandulapeter.kubriko.creator.CreatorEntryPoint\n\nclass GameEntryPoint : CreatorEntryPoint {\n" +
                "    override fun getRunningInstances() = KubrikoWiring.runningInstances\n\n    override fun describeActor(actor: Actor) = KubrikoWiring.describe(actor)\n}\n",
            after,
        )
        assertTrue(ActorDescriptionUpgrade.isDone(after, context))
    }

    @Test
    fun anEntryPointUnlikeTheTemplatesIsLeftAsItIsAndCountsAsDone() {
        val text = "class GameEntryPoint : CreatorEntryPoint {\n    override fun getRunningInstances() = instances\n}"
        assertTrue(ActorDescriptionUpgrade.isDone(text, context))
        assertEquals(text, ActorDescriptionUpgrade.change(text, context))
    }

    @Test
    fun aProjectWhoseKubrikoLacksTheFunctionWaitsForIt() {
        assertFalse(ActorDescriptionUpgrade.isPossible(contextWith("0.10.0")))
        assertTrue(ActorDescriptionUpgrade.isPossible(contextWith("0.10.1-creator")))
        assertTrue(ActorDescriptionUpgrade.isPossible(contextWith(null)))
    }
}
