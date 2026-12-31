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
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class ScenesCodeGeneratorTest {

    private val code = ScenesCodeGenerator.generate("com.example.game")

    @Test
    fun aSavedGamesSceneIsLoadedWhateverTheLastOnesBlocksAskFor() {
        val code = ScenesCodeGenerator.generate("com.example.game", isSaving = true)
        assertContains(code, "            if (_isGoingAnew || scene == currentScene) return\n")
        assertContains(code, "    internal val firstScene: String? = null,\n")
        assertContains(code, "            if (!_isGoingAnew && loading?.isActive != true && !(!_isHoldOver && _heldAt == metadataManager.totalRuntimeInMilliseconds)) load(scene, isFirst = false)\n")
        assertContains(code, "        shownScene = loadedScene\n        _arriveAnew()\n")
        assertFalse("_arriveAnew" in this.code)
        assertEquals(3, code.split("_isGoingAnew = false").size - 1, "It starts so, and ends once the Scene arrives or can't.")
        assertContains(code, "        loading = scope.launch {\n            // A saved game may start in another Scene.\n            if (isFirst) _progress.awaitFirstScene()\n")
    }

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
        assertContains(code, "    fun goTo(scene: String) {\n        if (isInSceneEditor) return\n        _withLoadLock {\n            if (scene == currentScene) return\n")
        assertContains(code, "    private fun load(scene: String, isFirst: Boolean) {\n        currentScene = scene\n        val load = ++_loads\n        loading?.cancel()\n")
        assertContains(code, "    @Volatile\n    var currentScene: String? = null\n        private set\n")
        assertContains(code, "    @Volatile\n    var settings: SceneSettings? = null\n")
        assertContains(code, "import kotlin.concurrent.Volatile\n")
    }

    @Test
    fun aSceneThatCouldNotBeLoadedLeavesTheShownOneCurrentSoGoingToItTriesAgain() {
        assertContains(code, "                    if (_loads == load) {\n                        currentScene = loadedScene\n                        loading = null\n                        if (_settledScene < 0) _settledScene = 0\n                        _isHoldOver = true\n                    }\n")
        assertContains(code, "                if (_loads != load) return@launch\n                loading = null\n")
    }

    @Test
    fun aSceneThatBreaksOffInAnyWayIsTakenForMissingAndOneKnownToBeHoldsNobody() {
        // What breaks off a download on the web is no Exception.
        assertContains(code, "            } catch (exception: Throwable) {\n")
        assertContains(code, "        if (!isFirst && scene !in _failedScenes) _holdScene()\n        _isHoldOver = false\n        loading = scope.launch {\n")
        assertFalse("_isHoldingAll" in code)
        assertContains(ScenesCodeGenerator.generate("com.example.game", isSaving = true, hasStaying = true), "        _isHoldingAll = onLeft != null\n")
    }

    @Test
    fun theSceneShownIsPublicAndNamesALoadedSceneFromTheFrameAfterItsActorsWereQueued() {
        assertContains(code, "    @Volatile\n    var shownScene: String? = null\n        private set\n")
        assertContains(code, "    override fun onUpdate(deltaTimeInMilliseconds: Int) {\n        if (isInSceneEditor) return\n        _starts.startWaiting()\n        if (_heldAt >= 0) _releaseScene()\n        shownScene = loadedScene\n")
        assertContains(code, "                actorManager.add(actors + _SceneEnd(sceneChanges))\n                // Only now, so that a frame that shows it comes after its Actors were handed to Kubriko.\n                loadedScene = scene\n            }\n")
    }

    @Test
    fun aSceneThatCouldNotBeLoadedIsReportedOnceAndTriedAgainOnlyASecondAfterUntilAnySceneLoads() {
        assertContains(code, "    private val _failedScenes = kotlin.collections.HashMap<String, kotlin.time.TimeSource.Monotonic.ValueTimeMark>()\n")
        assertContains(code, "            val failedAt = _failedScenes[scene]\n            if (failedAt == null || failedAt.elapsedNow().inWholeMilliseconds >= 1_000) load(scene, isFirst = false)\n")
        assertContains(code, "                    _failedScenes.put(scene, kotlin.time.TimeSource.Monotonic.markNow()) != null\n                }\n                if (isReported) return@launch\n                Logger.log(")
        assertContains(code, "                loading = null\n                _failedScenes.clear()\n")
        assertEquals(1, Regex("Logger\\.log\\(").findAll(code).count())
    }

    @Test
    fun onlyLaterScenesRemoveTheActorsBeforeThemCountingTheChangeAndManagersThatAreActorsStay() {
        assertContains(code, "    @Volatile\n    var sceneChanges = 0\n        private set\n")
        assertContains(code, "if (!isFirst) {\n                    _holdScene()\n                    _heldBefore = metadataManager.totalRuntimeInMilliseconds\n                    startScene()\n                    actorManager.removeAll()\n                    actorManager.add(_SceneStart(sceneChanges))\n                    actorManager.add(managerActors)\n                }\n                actorManager.add(actors + _SceneEnd(sceneChanges))\n")
        assertContains(code, "                    .sortedBy { it !is SceneSettings }\n")
        assertContains(code, "        if (isInSceneEditor) return\n        // The game may have told of its instance itself.\n")
        assertContains(code, "        if (firstScene != null) _withLoadLock { load(firstScene, isFirst = true) }\n")
        assertContains(code, "    fun restart() {\n        if (isInSceneEditor) return\n        _withLoadLock {\n            val scene = currentScene ?: return\n            if (loading?.isActive != true && !(!_isHoldOver && _heldAt == metadataManager.totalRuntimeInMilliseconds)) load(scene, isFirst = false)\n        }\n    }\n")
    }

    @Test
    fun aSceneIsSettledOnceTheLastOfItsActorsWasAdded() {
        assertContains(code, "    @Volatile\n    private var _settledScene = if (firstScene == null) 0 else -1\n")
        assertContains(code, "    val isSceneSettled get() = _settledScene == sceneChanges\n")
        assertContains(code, "    val isSceneThere get() = _settledScene >= 0\n")
        assertContains(code, "            this.kubriko = kubriko\n            GeneratedStarts.start(this, kubriko)\n        }\n\n        override fun _begin(kubriko: Kubriko) {\n            _isStarted = true\n            actorManager.remove(this)\n        }\n\n        override fun update(deltaTimeInMilliseconds: Int) = Unit\n\n        override fun androidx.compose.ui.graphics.drawscope.DrawScope.draw() = Unit\n\n        override fun onRemoved() {\n            try {\n")
    }

    @Test
    fun loadsAreBookedUnderOneLockAndOnlyTheLastOneStartedAppliesItsSceneReadOutsideIt() {
        assertContains(code, "    private val _loadLock = kotlin.concurrent.atomics.AtomicInt(0)\n")
        assertContains(code, "    private inline fun <T> _withLoadLock(action: () -> T): T {\n        while (!_loadLock.compareAndSet(0, 1)) Unit\n")
        val job = code.substringAfter("        loading = scope.launch {\n").substringBefore("\n    }\n")
        assertTrue(job.indexOf("Res.readBytes(") in 0 until job.indexOf("_withLoadLock {"), job)
        assertTrue(job.indexOf("if (_loads != load) return@launch") in job.indexOf("_withLoadLock {") until job.indexOf("startScene()"), job)
    }

    @Test
    fun theActorsAddedAfterASceneChangeAreOfTheNewSceneAndThoseQueuedBeforeItOfTheLastOne() {
        assertContains(code, "    @Volatile\n    var sceneStarted = 0\n        private set\n")
        assertContains(code, "    private inner class _SceneStart(private val number: Int) : Actor {\n        override fun onAdded(kubriko: Kubriko) {\n            sceneStarted = number\n            actorManager.remove(this)\n        }\n    }\n")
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
