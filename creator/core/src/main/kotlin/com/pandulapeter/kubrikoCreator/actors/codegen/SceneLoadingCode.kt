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

import com.pandulapeter.kubrikoCreator.actors.codegen.ScenesCodeGenerator.SCENES_NAME
import com.pandulapeter.kubrikoCreator.actors.codegen.ScenesCodeGenerator.SCENE_CHANGES_FIELD
import com.pandulapeter.kubrikoCreator.actors.codegen.ScenesCodeGenerator.SCENE_DIRECTORY
import com.pandulapeter.kubrikoCreator.actors.codegen.ScenesCodeGenerator.SCENE_STARTED_FIELD

/**
 * How `GeneratedScenes` ([ScenesCodeGenerator]) loads Scenes: the first one, the ones Blocks go to, and the current one
 * again.
 *
 * Blocks go to Scenes from the frame's thread and, in an Actor's added Event, from Kubriko's, so the bookkeeping of a load
 * and the step that applies a read Scene hold one short lock, and only the last load started applies its Scene. That step
 * takes the camera's and the queues' locks inside this one, never the other way round: neither runs a Block, so nothing
 * holding them goes to a Scene. Reading the file happens outside it.
 *
 * After a Scene change's `removeAll` it adds a `_SceneStart`, which sets [SCENE_STARTED_FIELD] as Kubriko adds it: Actors are
 * added in the order they were queued, so one queued before the change, even if added after it, keeps the Scene before.
 */
internal object SceneLoadingCode {

    fun members(delivery: CustomEventDelivery) = lockMembers() + """
            |
            |    override fun onInitialize(kubriko: Kubriko) {${delivery.lookups}
            |        if (!isInSceneEditor && firstScene != null) _withLoadLock { load(firstScene, isFirst = true) }
            |    }
            |
            |    /**
            |     * Removes every Actor and adds the Actors of [scene] instead, once its file is read. Asking for the Scene that is
            |     * shown or being loaded again (from an Event that runs every frame, for example) doesn't start it over; asking
            |     * again for one that couldn't be loaded tries again once a second passed since it failed.
            |     */
            |    fun goTo(scene: String) {
            |        if (isInSceneEditor) return
            |        _withLoadLock {
            |            if (scene == currentScene) return
            |            val failedAt = _failedScenes[scene]
            |            if (failedAt == null || failedAt.elapsedNow().inWholeMilliseconds >= 1_000) load(scene, isFirst = false)
            |        }
            |    }
            |
            |    /**
            |     * Loads the current Scene again, as it was placed, unless it is still being loaded.
            |     */
            |    fun restart() {
            |        if (isInSceneEditor) return
            |        _withLoadLock {
            |            val scene = currentScene ?: return
            |            if (loading?.isActive != true) load(scene, isFirst = false)
            |        }
            |    }
            |
            |    /**
            |     * Starts loading [scene], under the load lock.
            |     */
            |    private fun load(scene: String, isFirst: Boolean) {
            |        currentScene = scene
            |        val load = ++_loads
            |        loading?.cancel()
            |        loading = scope.launch {
            |            val actors = try {
            |                // The settings fit the view, so they come first, before an Actor's added Event can zoom the camera.
            |                serializationManager.deserializeActors(Res.readBytes("$SCENE_DIRECTORY/${'$'}scene.json").decodeToString())
            |                    .sortedBy { it !is ${SceneSettingsCodeGenerator.SETTINGS_NAME} }
            |            } catch (exception: CancellationException) {
            |                throw exception
            |            } catch (exception: Exception) {
            |                val isReported = _withLoadLock {
            |                    // Going to it again tries again, since it isn't the Scene shown.
            |                    if (_loads == load) {
            |                        currentScene = loadedScene
            |                        loading = null
            |                    }
            |                    _failedScenes.put(scene, kotlin.time.TimeSource.Monotonic.markNow()) != null
            |                }
            |                if (isReported) return@launch
            |                Logger.log(message = "The Scene ${'$'}scene couldn't be loaded.", details = exception.message, source = "$SCENES_NAME")
            |                println("[$SCENES_NAME] The Scene ${'$'}scene couldn't be loaded. ${'$'}{exception.message}")
            |                return@launch
            |            }
            |            _withLoadLock {
            |                if (_loads != load) return@launch
            |                loading = null
            |                _failedScenes.clear()
            |                // The first Scene keeps what the Managers added when the game started.
            |                if (!isFirst) {
            |                    ${CameraCode.START_SCENE_FUNCTION}()${delivery.clearingQueued}
            |                    actorManager.removeAll()
            |                    actorManager.add(_SceneStart($SCENE_CHANGES_FIELD))
            |                    actorManager.add(managerActors)
            |                }
            |                actorManager.add(actors)
            |                // Only now, so that a frame that shows it comes after its Actors were handed to Kubriko.
            |                loadedScene = scene
            |            }
            |        }
            |    }
    """.trimMargin()

    private fun lockMembers() = """
            |
            |    private val _loadLock = ${AtomicsCode.PACKAGE}.AtomicInt(0)
            |
            |    /**
            |     * How many loads were started: a load applies its Scene only if no other started since.
            |     */
            |    private var _loads = 0
            |
            |    /**
            |     * The Scenes that couldn't be loaded since one last was, with when each last failed: each is reported once, and
            |     * tried again only a second after it failed, so an Event asking for one every frame reads its file once a second,
            |     * and still finds it once it is there.
            |     */
            |    private val _failedScenes = kotlin.collections.HashMap<String, kotlin.time.TimeSource.Monotonic.ValueTimeMark>()
            |
            |    /**
            |     * Held for a load's bookkeeping and for queueing a read Scene's Actors, none of which waits, so spinning costs less
            |     * than a lock.
            |     */
            |    private inline fun <T> _withLoadLock(action: () -> T): T {
            |        while (!_loadLock.compareAndSet(0, 1)) Unit
            |        try {
            |            return action()
            |        } finally {
            |            _loadLock.store(0)
            |        }
            |    }
            |
            |    /**
            |     * Added right after a Scene change's removeAll, to start the Scene [number] for the Actors Kubriko adds after it;
            |     * it removes itself again, so the game's Actors are only its own.
            |     */
            |    private inner class _SceneStart(private val number: Int) : Actor {
            |        override fun onAdded(kubriko: Kubriko) {
            |            $SCENE_STARTED_FIELD = number
            |            actorManager.remove(this)
            |        }
            |    }
    """.trimMargin()
}
