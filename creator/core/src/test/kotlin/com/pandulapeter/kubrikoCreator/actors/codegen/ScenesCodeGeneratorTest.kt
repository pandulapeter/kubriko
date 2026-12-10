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

import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertTrue

class ScenesCodeGeneratorTest {
    private val code = ScenesCodeGenerator.generate("com.example.game")

    @Test
    fun theManagerReadsScenesFromTheProjectsOwnResources() {
        assertTrue(GeneratedFile.isUnchanged(code))
        assertContains(code, "package com.example.game.generated\n")
        assertContains(code, "import com.example.game.resources.Res\n")
        assertContains(code, "class GeneratedScenes(\n")
        assertContains(code, "Res.readBytes(\"files/scenes/\$scene.json\")")
        assertContains(code, "source = \"GeneratedScenes\"")
    }

    @Test
    fun goingToTheSceneShownOrBeingLoadedDoesNotStartItOverAndTheSettingsAreSharedBetweenThreads() {
        assertContains(code, "    fun goTo(scene: String) {\n        if (!isInSceneEditor && scene != currentScene) load(scene, isFirst = false)\n    }\n")
        assertContains(code, "    private fun load(scene: String, isFirst: Boolean) {\n        currentScene = scene\n        loading?.cancel()\n")
        assertContains(code, "    @Volatile\n    var settings: SceneSettings? = null\n")
        assertContains(code, "import kotlin.concurrent.Volatile\n")
    }

    @Test
    fun aSceneThatCouldNotBeLoadedLeavesTheShownOneCurrentSoGoingToItTriesAgain() {
        assertContains(code, "                if (currentScene == scene) currentScene = loadedScene\n                return@launch\n            }\n            loadedScene = scene\n")
    }

    @Test
    fun theSceneShownIsPublicAndNamesALoadedSceneFromTheFrameAfterItsActorsWereQueued() {
        assertContains(code, "    @Volatile\n    var shownScene: String? = null\n        private set\n")
        assertContains(code, "    override fun onUpdate(deltaTimeInMilliseconds: Int) {\n        if (isInSceneEditor) return\n        shownScene = loadedScene\n")
    }

    @Test
    fun onlyLaterScenesRemoveTheActorsBeforeThemCountingTheChangeAndManagersThatAreActorsStay() {
        assertContains(code, "    @Volatile\n    var sceneChanges = 0\n        private set\n")
        assertContains(code, "if (!isFirst) {\n                startScene()\n                actorManager.removeAll()\n                actorManager.add(managerActors)\n            }\n")
        assertContains(code, "            actorManager.add(actors.sortedBy { it !is SceneSettings })\n")
        assertContains(code, "if (!isInSceneEditor && firstScene != null) load(firstScene, isFirst = true)")
        assertContains(code, "    fun restart() {\n        val scene = currentScene ?: return\n        if (!isInSceneEditor && loading?.isActive != true) load(scene, isFirst = false)\n    }\n")
    }

    @Test
    fun theSceneSettingsCanFindOutWhereTheyAreAndRegisterThemselves() {
        assertContains(code, "    val isInSceneEditor: Boolean = false,\n")
        assertContains(code, "    var settings: SceneSettings? = null\n")
    }

    @Test
    fun theAspectRatioFromBeforeTheFirstFittingSceneIsKeptUntilNoSceneFitsTheView() {
        assertContains(code, "        if (aspectRatioModeBeforeFit == null) aspectRatioModeBeforeFit = viewportManager.aspectRatioMode.value\n")
        assertContains(code, "        aspectRatioModeBeforeFit?.let(viewportManager::setAspectRatioMode)\n        aspectRatioModeBeforeFit = null\n")
    }

    @Test
    fun aSceneFitsTheViewToItsScaledAndRotatedBoundsAndOnlyIfTheyHaveAnArea() {
        assertContains(code, "        val width = bounds.maxXRaw - bounds.minXRaw\n        val height = bounds.maxYRaw - bounds.minYRaw\n        if (!(width > 0f && height > 0f)) return false\n")
        assertContains(code, "Fixed(ratio = width / height, width = width.sceneUnit)")
    }
}
