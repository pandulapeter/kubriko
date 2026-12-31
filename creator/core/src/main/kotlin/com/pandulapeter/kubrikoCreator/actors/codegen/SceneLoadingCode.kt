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
 * Blocks go to Scenes from the frame's thread, and a file is read on another, so the bookkeeping of a load
 * and the step that applies a read Scene hold one short lock, and only the last load started applies its Scene. That step
 * takes the camera's lock inside this one, never the other way round: it runs no Block, so nothing holding it goes to a Scene.
 * Reading the file happens outside it.
 *
 * After a Scene change's `removeAll` it adds a `_SceneStart`, which sets [SCENE_STARTED_FIELD] as Kubriko adds it: Actors are
 * added in the order they were queued, so one queued before the change, even if added after it, keeps the Scene before.
 * With a Scene's Actors, as the last of them, it adds a `_SceneEnd`, which removes itself once it starts, after every one of them
 * has ([StartsCode]), and settles the Scene as it goes ([SCENE_SETTLED_FIELD]). Kotlin adding one of its Actors again right after the
 * change may get it into the batch that removes it, which Kubriko takes for keeping it, telling it neither; the `_SceneEnd` then
 * tells it both.
 *
 * Kubriko adds the new Scene's Actors on a thread of its own, while the last Scene's are still ticked. A saved game's values wouldn't
 * survive that, so its Scene comes in two steps ([savingMembers]): the last one's Actors go first, and once the `_SceneStart` is
 * removed, which is after Kubriko's lists lost them, the next frame gives the values and adds the new one's. The screen is empty for
 * that frame or two.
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
     * @param hasCollidingStaying Whether any of those collides ([SceneHoldCode]).
     */
    fun members(delivery: CustomEventDelivery, countedTypes: List<String>, hasCast: Boolean, isSaving: Boolean, hasStaying: Boolean, hasCollidingStaying: Boolean) = lockMembers(countedTypes, hasCast, isSaving, hasStaying) + """
            |
            |    /**
            |     * What starts the Actors: the wiring's, or one of its own in a game wired by hand without it.
            |     */
            |    override lateinit var ${CustomEventDelivery.STARTS}: ${StartsCode.NAME}
            |        private set
            |
            |    override fun onInitialize(kubriko: Kubriko) {
            |        ${CustomEventDelivery.STARTS} = ${StartsCode.NAME}.of(kubriko)${if (hasCast) "\n        ${CastCode.FIELD} = ${CastCode.lookup("kubriko")}" else ""}${if (isSaving) "\n        ${SavingCode.FIELD} = ${SavingCode.lookup("kubriko")}" else ""}${delivery.lookups}
            |        if (isInSceneEditor) return
            |        // The game may have told of its instance itself.
            |        if (kubriko !in KubrikoWiring.${ManagerTypeCodeGenerator.RUNNING_INSTANCES}) {
            |            _toldInstance = kubriko
            |            KubrikoWiring.${ManagerTypeCodeGenerator.RUNNING_INSTANCES} += kubriko
            |        }
            |        if (firstScene != null) _withLoadLock { load(firstScene, isFirst = true) }
            |    }
            |
            |    /**
            |     * The Kubriko instance this told Kubriko Creator of.
            |     */
            |    private var _toldInstance: Kubriko? = null
            |
            |    override fun onDispose() {
            |        _toldInstance?.let { KubrikoWiring.${ManagerTypeCodeGenerator.RUNNING_INSTANCES} -= it }
            |        _toldInstance = null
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
            |            if (!_hasJustFailed(scene)) load(scene, isFirst = false)
            |        }
            |    }
            |
            |    /**
            |     * Loads the current Scene again, as it was placed, unless it is still being loaded, or couldn't be within the last second.
            |     */
            |    fun restart() {
            |        if (isInSceneEditor) return
            |        _withLoadLock {
            |            val scene = currentScene ?: return
            |            if (${if (isSaving) "!_isGoingAnew && " else ""}loading?.isActive != true && !${SceneHoldCode.IS_ASKED_NOW} && !_hasJustFailed(scene)) load(scene, isFirst = false${if (hasCast) ", isRestart = true" else ""})
            |        }
            |    }
            |
            |    private fun _hasJustFailed(scene: String): Boolean {
            |        val failedAt = _failedScenes[scene] ?: return false
            |        return failedAt.elapsedNow().inWholeMilliseconds < 1_000
            |    }
            |
            |    /**
            |     * Starts loading [scene], under the load lock.
            |     */
            |    private fun load(scene: String, isFirst: Boolean${if (hasCast) ", isRestart: Boolean = false" else ""}${if (isSaving) ", onLeft: (() -> Unit)? = null, onArriving: ((List<Actor>) -> List<Actor>)? = null" else ""}) {
            |        currentScene = scene
            |        val load = ++_loads
            |        loading?.cancel()
            |        // One that wasn't there before is looked for again beside the game.
            |        if (!isFirst && scene !in _failedScenes) ${SceneHoldCode.HOLD_FUNCTION}()
            |        ${SceneHoldCode.OVER_FIELD} = false${if (isSaving && hasStaying) "\n        ${SceneHoldCode.NOBODY_STAYS_FIELD} = onLeft != null" else ""}
            |        loading = scope.launch {${if (isSaving) "\n            // A saved game may start in another Scene.\n            if (isFirst) ${SavingCode.AWAIT_FIRST_SCENE}" else ""}
            |            val actors = try {
            |                // The settings fit the view, so they come first, for the camera to be there before the Actors.
            |                serializationManager.deserializeActors(Res.readBytes("$SCENE_DIRECTORY/${'$'}scene.json").decodeToString())
            |                    .sortedBy { it !is ${SceneSettingsCodeGenerator.SETTINGS_NAME} }
            |            } catch (exception: Throwable) {
            |                // What breaks off a download on the web is no Exception.
            |                if (!isActive) return@launch
            |                val isReported = _withLoadLock {
            |                    // Going to it again tries again, since it isn't the Scene shown.
            |                    if (_loads == load) {
            |                        currentScene = loadedScene
            |                        loading = null${if (isSaving) "\n                        _isGoingAnew = false" else ""}
            |                        if ($SETTLED_SCENE_FIELD < 0) $SETTLED_SCENE_FIELD = 0
            |                        ${SceneHoldCode.OVER_FIELD} = true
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
            |                    ${SceneHoldCode.HOLD_FUNCTION}()
            |                    ${SceneHoldCode.ARRIVED_LINE}${if (hasStaying) "\n                    ${SceneStayingCode.startCode(isSaving)}" else ""}
            |                    ${CameraCode.START_SCENE_FUNCTION}()${if (hasCast) "\n                    ${CastCode.FIELD}.onSceneChange($SCENE_CHANGES_FIELD, isRestart${if (hasStaying) ", staying" else ""})" else ""}
            |                    actorManager.removeAll()
            |                    actorManager.add(_SceneStart($SCENE_CHANGES_FIELD))
            |                    actorManager.add(managerActors)${if (hasStaying) "\n                    ${SceneStayingCode.ADD_CODE}" else ""}
            |                }
            |${if (isSaving) savedArrivingCode() else arrivingCode(hasCast, isSaving, hasStaying).prependIndent("                ")}
            |            }
            |        }
            |    }
    """.trimMargin() + SceneHoldCode.scenesMembers(isSaving, hasStaying, hasCollidingStaying) + (if (isSaving) savingMembers(arrivingCode(hasCast, isSaving, hasStaying)) else "") + if (hasStaying) "\n${SceneStayingCode.scenesMembers(hasCast)}" else ""

    private fun arrivingCode(hasCast: Boolean, isSaving: Boolean, hasStaying: Boolean): String {
        // Who stays goes first, so that the cast expects nobody who doesn't come.
        val placed = if (hasStaying) SceneStayingCode.arriving("actors") else "actors"
        val actors = if (hasCast) "${CastCode.FIELD}.arrivingWithScene($placed)" else placed
        val arriving = if (isSaving) "$actors.let { _actors -> onArriving?.invoke(_actors) ?: _actors }" else actors
        return """
            actorManager.add($arriving + _SceneEnd($SCENE_CHANGES_FIELD))
            // Only now, so that a frame that shows it comes after its Actors were handed to Kubriko.
            loadedScene = scene
        """.trimIndent()
    }

    private fun savedArrivingCode() = """
        if (onLeft == null) {
            arrive(scene, actors)
        } else {
            _arrival = {
                onLeft()
                arrive(scene, actors, onArriving)
            }
        }
    """.trimIndent().prependIndent("                ")

    /**
     * What `onUpdate` runs in a game that saves.
     */
    const val ARRIVE_ANEW_CALL = "_arriveAnew()"

    /**
     * @param arriving What adds a Scene's Actors.
     */
    private fun savingMembers(arriving: String) = """
            |
            |    private lateinit var ${SavingCode.FIELD}: ${SavingCode.NAME}
            |
            |    /**
            |     * Whether a Scene is being loaded.
            |     */
            |    internal val isLoading: Boolean get() = _withLoadLock { loading != null }
            |
            |    /**
            |     * Whether a saved game's Scene is on its way, until the last Scene's Actors are gone, whose Blocks go nowhere else.
            |     */
            |    private var _isGoingAnew = false
            |
            |    /**
            |     * What adds a saved game's Scene's Actors, once the last Scene's are gone.
            |     */
            |    @Volatile
            |    private var _arrival: (() -> Unit)? = null
            |
            |    /**
            |     * The Scene change whose last Scene's Actors are surely in none of Kubriko's lists any more.
            |     */
            |    @Volatile
            |    private var _leftWith = -1
            |
            |    /**
            |     * Loads [scene] whatever is shown, for a saved game: [onLeft] once the last Scene's Actors are gone, between two frames,
            |     * and then with what [onArriving] makes of its own.
            |     */
            |    internal fun goToAnew(scene: String, onLeft: () -> Unit, onArriving: (List<Actor>) -> List<Actor>) {
            |        if (isInSceneEditor) return
            |        _withLoadLock {
            |            _isGoingAnew = true
            |            load(scene, isFirst = false, onLeft = onLeft, onArriving = onArriving)
            |        }
            |    }
            |
            |    /**
            |     * Adds a saved game's Scene's Actors on the first frame none of the last Scene's is ticked on.
            |     */
            |    private fun _arriveAnew() {
            |        if (_arrival == null || _leftWith != $SCENE_CHANGES_FIELD) return
            |        _withLoadLock {
            |            val arrival = _arrival ?: return
            |            _arrival = null
            |            _isGoingAnew = false
            |            arrival()
            |        }
            |    }
            |
            |    /**
            |     * Adds [actors], just read from [scene], under the load lock.
            |     */
            |    private fun arrive(scene: String, actors: List<Actor>, onArriving: ((List<Actor>) -> List<Actor>)? = null) {
            |${arriving.prependIndent("        ")}
            |    }
    """.trimMargin()

    private fun lockMembers(countedTypes: List<String>, hasCast: Boolean, isSaving: Boolean, hasStaying: Boolean) = """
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
            |        }${if (isSaving) "\n\n        override fun onRemoved() {\n            _leftWith = number\n        }" else ""}
            |    }
            |
            |    /**
            |     * Added as the last of the Actors of the Scene [number]; it removes itself again as it starts, after they all did,
            |     * and the Scene is settled once it is gone. Never in the view, it is there for Kubriko to look again for who is, or is near,
            |     * once it goes.
            |     */
            |    private inner class _SceneEnd(private val number: Int) : ${StartsCode.LAST_INTERFACE}, com.pandulapeter.kubriko.actor.traits.Visible, com.pandulapeter.kubriko.actor.traits.Dynamic {
            |        override val body = com.pandulapeter.kubriko.actor.body.BoxBody(initialPosition = SceneOffset(Float.MAX_VALUE.sceneUnit, Float.MAX_VALUE.sceneUnit))
            |        private lateinit var kubriko: Kubriko
            |        override var ${StartsCode.STARTED_FIELD} = false
            |        override var ${StartsCode.ADDED_AT_FIELD} = 0L
            |
            |        override fun onAdded(kubriko: Kubriko) {
            |            this.kubriko = kubriko${linesOf(ActorCountCode.endLinesOf(countedTypes))}
            |            ${StartsCode.NAME}.start(this, kubriko)
            |        }
            |
            |        override fun ${StartsCode.BEGIN_FUNCTION}(kubriko: Kubriko) {
            |            ${StartsCode.STARTED_FIELD} = true
            |            actorManager.remove(this)
            |        }
            |
            |        override fun update(deltaTimeInMilliseconds: Int) = Unit
            |
            |        override fun androidx.compose.ui.graphics.drawscope.DrawScope.draw() = Unit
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
