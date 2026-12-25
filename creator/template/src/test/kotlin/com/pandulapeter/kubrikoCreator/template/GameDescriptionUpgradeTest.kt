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

class GameDescriptionUpgradeTest {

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
    fun theEntryPointTellsWhereTheStoryIsAfterWhatEachActorIsDoing() {
        val before = "package com.example.mygame\n\nimport com.example.mygame.generated.KubrikoWiring\nimport com.pandulapeter.kubriko.actor.Actor\nimport com.pandulapeter.kubriko.creator.CreatorEntryPoint\n\n" +
            "class GameEntryPoint : CreatorEntryPoint {\n    override fun getRunningInstances() = KubrikoWiring.runningInstances\n\n    override fun describeActor(actor: Actor) = KubrikoWiring.describe(actor)\n}\n"
        assertFalse(GameDescriptionUpgrade.isDone(before, context))
        val after = GameDescriptionUpgrade.change(before, context)!!
        assertEquals(
            "package com.example.mygame\n\nimport com.example.mygame.generated.KubrikoWiring\nimport com.pandulapeter.kubriko.Kubriko\nimport com.pandulapeter.kubriko.actor.Actor\nimport com.pandulapeter.kubriko.creator.CreatorEntryPoint\n\n" +
                "class GameEntryPoint : CreatorEntryPoint {\n    override fun getRunningInstances() = KubrikoWiring.runningInstances\n\n    override fun describeActor(actor: Actor) = KubrikoWiring.describe(actor)\n\n" +
                "    override fun describeGame(instance: Kubriko) = KubrikoWiring.describeGame(instance)\n}\n",
            after,
        )
        assertTrue(GameDescriptionUpgrade.isDone(after, context))
    }

    @Test
    fun anEntryPointOfTheUsersOwnIsLeftToThem() {
        val withoutActors = "class GameEntryPoint : CreatorEntryPoint {\n    override fun getRunningInstances(): List<Kubriko> = KubrikoWiring.runningInstances\n}"
        assertContains(GameDescriptionUpgrade.change(withoutActors, context)!!, "    override fun describeGame(instance: Kubriko) = KubrikoWiring.describeGame(instance)\n")
        val own = "class GameEntryPoint : CreatorEntryPoint {\n    override fun getRunningInstances() = instances\n}"
        assertFalse(GameDescriptionUpgrade.isDone(own, context))
        assertNull(GameDescriptionUpgrade.change(own, context))
        assertTrue(GameDescriptionUpgrade.isDone("class GameEntryPoint : CreatorEntryPoint", context))
    }

    @Test
    fun aFunctionGoingOnOnTheNextLineIsNotSplit() {
        val instances = "    override fun getRunningInstances() = KubrikoWiring.runningInstances\n"
        val actors = "    override fun describeActor(actor: Actor) = KubrikoWiring.describe(actor)\n        ?: describeOwn(actor)\n"
        val changed = GameDescriptionUpgrade.change("class GameEntryPoint : CreatorEntryPoint {\n$instances\n$actors}\n", context)!!
        assertContains(changed, "$instances\n    override fun describeGame(instance: Kubriko) = KubrikoWiring.describeGame(instance)\n\n$actors")
        val both = "class GameEntryPoint : CreatorEntryPoint {\n    override fun getRunningInstances() = KubrikoWiring.runningInstances\n        .filter { it.isShown }\n\n$actors}\n"
        assertNull(GameDescriptionUpgrade.change(both, context))
    }

    @Test
    fun whatItOverridesAndWhatItCallsHaveToBeThere() {
        assertFalse(GameDescriptionUpgrade.isPossible(contextWith("0.10.0")))
        assertFalse(GameDescriptionUpgrade.isPossible(contextWith(null)))
        assertTrue(GameDescriptionUpgrade.isPossible(contextWith("0.10.1-creator")))
        assertFalse(GameDescriptionUpgrade.isPossible(contextWith("0.10.1", wiring = "object KubrikoWiring\n")))
        assertTrue(GameDescriptionUpgrade.isPossible(contextWith("0.10.1", wiring = "object KubrikoWiring {\n    fun describeGame(kubriko: Kubriko) = null\n}\n")))
    }
}
