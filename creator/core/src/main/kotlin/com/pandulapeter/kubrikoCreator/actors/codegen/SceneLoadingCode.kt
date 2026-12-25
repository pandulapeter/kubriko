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
 * With a Scene's Actors, as the last of them, it adds a `_SceneEnd`, whose removal settles the Scene ([SCENE_SETTLED_FIELD]):
 * Kubriko runs every added Event of a batch before the lists of Actors have any of them, so only then do they surely hold
 * the Scene's. Kotlin adding one of its Actors again right after the change may get it into the batch that removes it, which
 * Kubriko takes for keeping it, telling it neither; the `_SceneEnd` then tells it both.
 */
internal object SceneLoadingCode {

    /**
     * Whether no Scene change, nor the first Scene's loading, is under way.
     */
    const val SCENE_SETTLED_FIELD = "isSceneSettled"

    /**
     * Whether there is a Scene at all, false only while the first one is loading.
     */
    const val SCENE_THERE_FIELD = "isSceneThere"
    private const val SETTLED_SCENE_FIELD = "_settledScene"

    /**
     * What the Actors that keep the Scene they were added in are ([ActorTypeFeatures.keepsSceneChanges]).
     */
    const val MEMBER_INTERFACE = "SceneMember"

    /**
     * What tells whether the Scene is settled.
     */
    fun settledMembers() = """
            |
            |    /**
            |     * An Actor that keeps the Scene it was added in: [sceneChangesWhenAdded] is what [$SCENE_STARTED_FIELD] was then.
            |     */
            |    interface $MEMBER_INTERFACE : Actor {
            |        val sceneChangesWhenAdded: Int
            |    }
            |
            |    /**
            |     * The Scene whose Actors were all added last, as [$SCENE_CHANGES_FIELD] counts them, or -1 until the first one's were.
            |     */
            |    @Volatile
            |    private var $SETTLED_SCENE_FIELD = if (firstScene == null) 0 else -1
            |
            |    /**
            |     * Whether the Actors in the game are the shown Scene's: false from when a Scene change starts removing the last
            |     * Scene's until the new one's were added, and until the first Scene's were.
            |     */
            |    val $SCENE_SETTLED_FIELD get() = $SETTLED_SCENE_FIELD == $SCENE_CHANGES_FIELD
            |
            |    /**
            |     * Whether there is a Scene whose Actors can be counted: false until the first one's were added.
            |     */
            |    val $SCENE_THERE_FIELD get() = $SETTLED_SCENE_FIELD >= 0
    """.trimMargin()

    /**
     * @param countedTypes The Actor types whose counts a Scene keeps ([ActorCountCode]).
     * @param hasCast Whether the project has a cast ([CastCode]).
     * @param isSaving Whether the game saves its progress ([SavingCode]), whose Scenes start as it was saved.
     * @param hasStaying Whether Actors may stay when the Scene changes ([SceneStayingCode]).
     */
    fun members(delivery: CustomEventDelivery, countedTypes: List<String>, hasCast: Boolean, isSaving: Boolean, hasStaying: Boolean) = lockMembers(countedTypes, hasCast, hasStaying) + """
            |
            |    override fun onInitialize(kubriko: Kubriko) {${if (hasCast) "\n        ${CastCode.FIELD} = ${CastCode.lookup("kubriko")}" else ""}${if (isSaving) "\n        ${SavingCode.FIELD} = ${SavingCode.lookup("kubriko")}" else ""}${delivery.lookups}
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
            |            if (${if (isSaving) "_isGoingAnew || " else ""}scene == currentScene) return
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
            |            if (loading?.isActive != true) load(scene, isFirst = false${if (hasCast) ", isRestart = true" else ""})
            |        }
            |    }
            |
            |    /**
            |     * Starts loading [scene], under the load lock.
            |     */
            |    private fun load(scene: String, isFirst: Boolean${if (hasCast) ", isRestart: Boolean = false" else ""}${if (isSaving) ", onLeaving: (() -> Unit)? = null, onArriving: ((List<Actor>) -> List<Actor>)? = null" else ""}) {
            |        currentScene = scene
            |        val load = ++_loads
            |        loading?.cancel()
            |        loading = scope.launch {${if (isSaving) "\n            // A saved game may start in another Scene.\n            if (isFirst) ${SavingCode.AWAIT_FIRST_SCENE}" else ""}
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
            |                        loading = null${if (isSaving) "\n                        _isGoingAnew = false" else ""}
            |                        if ($SETTLED_SCENE_FIELD < 0) $SETTLED_SCENE_FIELD = 0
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
            |                loading = null${if (isSaving) "\n                _isGoingAnew = false" else ""}
            |                _failedScenes.clear()
            |                // The first Scene keeps what the Managers added when the game started.
            |                if (!isFirst) {${if (hasStaying) "\n                    ${SceneStayingCode.startCode(isSaving)}" else ""}
            |                    ${CameraCode.START_SCENE_FUNCTION}()${delivery.clearingQueued}${if (hasCast) "\n                    ${CastCode.FIELD}.onSceneChange($SCENE_CHANGES_FIELD, isRestart${if (hasStaying) ", staying" else ""})" else ""}${if (isSaving) "\n                    onLeaving?.invoke()" else ""}
            |                    actorManager.removeAll()
            |                    actorManager.add(_SceneStart($SCENE_CHANGES_FIELD))
            |                    actorManager.add(managerActors)${if (hasStaying) "\n                    ${SceneStayingCode.ADD_CODE}" else ""}
            |                }
            |                actorManager.add(${arrivingCode(hasCast, isSaving, hasStaying)} + _SceneEnd($SCENE_CHANGES_FIELD))
            |                // Only now, so that a frame that shows it comes after its Actors were handed to Kubriko.
            |                loadedScene = scene
            |            }
            |        }
            |    }
    """.trimMargin() + (if (isSaving) savingMembers() else "") + if (hasStaying) "\n${SceneStayingCode.scenesMembers(hasCast)}" else ""

    private fun arrivingCode(hasCast: Boolean, isSaving: Boolean, hasStaying: Boolean): String {
        // Who stays goes first, so that the cast expects nobody who doesn't come.
        val placed = if (hasStaying) SceneStayingCode.arriving("actors") else "actors"
        val actors = if (hasCast) "${CastCode.FIELD}.arrivingWithScene($placed)" else placed
        return if (isSaving) "$actors.let { _actors -> onArriving?.invoke(_actors) ?: _actors }" else actors
    }

    private fun savingMembers() = """
            |
            |    private lateinit var ${SavingCode.FIELD}: ${SavingCode.NAME}
            |
            |    /**
            |     * Whether a Scene is being loaded.
            |     */
            |    internal val isLoading: Boolean get() = _withLoadLock { loading != null }
            |
            |    /**
            |     * Whether a saved game's Scene is being loaded, which the last Scene's Blocks can't change any more.
            |     */
            |    private var _isGoingAnew = false
            |
            |    /**
            |     * Loads [scene] whatever is shown, for a saved game: [onLeaving] once the last Scene's Actors are told to go, and
            |     * then with what [onArriving] makes of its own.
            |     */
            |    internal fun goToAnew(scene: String, onLeaving: () -> Unit, onArriving: (List<Actor>) -> List<Actor>) {
            |        if (isInSceneEditor) return
            |        _withLoadLock {
            |            _isGoingAnew = true
            |            load(scene, isFirst = false, onLeaving = onLeaving, onArriving = onArriving)
            |        }
            |    }
    """.trimMargin()

    private fun lockMembers(countedTypes: List<String>, hasCast: Boolean, hasStaying: Boolean) = """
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
            |            $SCENE_STARTED_FIELD = number${linesOf(ActorCountCode.startLinesOf(countedTypes) + listOfNotNull(SceneStayingCode.ENTER_CODE.takeIf { hasStaying }))}
            |            actorManager.remove(this)
            |        }
            |    }
            |
            |    /**
            |     * Added as the last of the Actors of the Scene [number]; it removes itself again, which is when the Scene is
            |     * settled, since Kubriko's lists have its Actors only after it added them all.
            |     */
            |    private inner class _SceneEnd(private val number: Int) : Actor {
            |        private lateinit var kubriko: Kubriko
            |
            |        override fun onAdded(kubriko: Kubriko) {
            |            this.kubriko = kubriko${linesOf(ActorCountCode.endLinesOf(countedTypes))}
            |            actorManager.remove(this)
            |        }
            |
            |        override fun onRemoved() {
            |            try {
            |                // One that Kotlin added again as the last Scene's Actors were removed may have stayed, told nothing.
            |                actorManager.allActors.value.forEach { actor ->
            |                    if (actor is $MEMBER_INTERFACE && actor.sceneChangesWhenAdded != $SCENE_STARTED_FIELD) {
            |                        actor.onRemoved()
            |                        actor.onAdded(kubriko)
            |                    }
            |                }
            |            } finally {
            |                ${if (hasCast) "${CastCode.FIELD}.onSceneSettled(number)\n                " else ""}$SETTLED_SCENE_FIELD = number${if (hasStaying) "\n                ${SceneStayingCode.END_CALL}" else ""}
            |            }
            |        }
            |    }
    """.trimMargin()

    /**
     * [lines] of a function's body after what it follows on.
     */
    private fun linesOf(lines: List<String>) = lines.joinToString("") { "\n            $it" }
}
