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
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class ActorDescriptionUpgradeTest {

    private fun contextWith(kubrikoVersion: String?, wiring: String? = null) = TemplateContext(
        packageName = "com.example.mygame",
        sourceDirectory = "src/commonMain/kotlin",
        reader = { path ->
            when (path) {
                VersionCatalog.FILE -> kubrikoVersion?.let { "[versions]\nkubriko = \"$it\"\n" }
                "src/commonMain/kotlin/com/example/mygame/generated/KubrikoWiring.kt" -> wiring
                else -> null
            }
        },
        projectName = { "my-game" },
    )

    private val context = contextWith("0.10.1")

    @Test
    fun theEntryPointTellsWhatEachActorIsDoing() {
        val before = "package com.example.mygame\n\nimport com.example.mygame.generated.KubrikoWiring\nimport com.pandulapeter.kubriko.creator.CreatorEntryPoint\n\n" +
            "class GameEntryPoint : CreatorEntryPoint {\n    override fun getRunningInstances() = KubrikoWiring.runningInstances\n}\n"
        assertFalse(ActorDescriptionUpgrade.isDone(before, context))
        val after = ActorDescriptionUpgrade.change(before, context)!!
        assertEquals(
            "package com.example.mygame\n\nimport com.example.mygame.generated.KubrikoWiring\nimport com.pandulapeter.kubriko.actor.Actor\n" +
                "import com.pandulapeter.kubriko.creator.CreatorEntryPoint\n\nclass GameEntryPoint : CreatorEntryPoint {\n" +
                "    override fun getRunningInstances() = KubrikoWiring.runningInstances\n\n    override fun describeActor(actor: Actor) = KubrikoWiring.describe(actor)\n}\n",
            after,
        )
        assertTrue(ActorDescriptionUpgrade.isDone(after, context))
    }

    @Test
    fun anEntryPointReportingItsInstancesInItsOwnWayIsLeftToTheUser() {
        val typed = "class GameEntryPoint : CreatorEntryPoint {\n    override fun getRunningInstances(): List<Kubriko> = KubrikoWiring.runningInstances\n}"
        assertContains(ActorDescriptionUpgrade.change(typed, context)!!, "    override fun describeActor(actor: Actor) = KubrikoWiring.describe(actor)\n")
        val own = "class GameEntryPoint : CreatorEntryPoint {\n    override fun getRunningInstances() = instances\n}"
        assertFalse(ActorDescriptionUpgrade.isDone(own, context))
        assertNull(ActorDescriptionUpgrade.change(own, context))
        val goingOn = "class GameEntryPoint : CreatorEntryPoint {\n    override fun getRunningInstances() = KubrikoWiring.runningInstances\n        .filter { it.isShown }\n}"
        assertNull(ActorDescriptionUpgrade.change(goingOn, context))
    }

    @Test
    fun anEntryPointReportingNoInstancesCountsAsDone() {
        assertTrue(ActorDescriptionUpgrade.isDone("class GameEntryPoint : CreatorEntryPoint", context))
    }

    @Test
    fun aWiringChangedByHandHasToHaveTheFunction() {
        assertFalse(ActorDescriptionUpgrade.isPossible(contextWith("0.10.1", wiring = "object KubrikoWiring\n")))
        assertTrue(ActorDescriptionUpgrade.isPossible(contextWith("0.10.1", wiring = "object KubrikoWiring {\n    fun describe(actor: Actor) = null\n}\n")))
    }

    @Test
    fun aProjectWhoseKubrikoLacksTheFunctionWaitsForIt() {
        assertFalse(ActorDescriptionUpgrade.isPossible(contextWith("0.10.0")))
        assertTrue(ActorDescriptionUpgrade.isPossible(contextWith("0.10.1-creator")))
        assertFalse(ActorDescriptionUpgrade.isPossible(contextWith(null)))
    }
}
