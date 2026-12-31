/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.sceneRuntime.generated

import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.pandulapeter.kubriko.Kubriko
import com.pandulapeter.kubriko.actor.Actor
import com.pandulapeter.kubriko.actor.traits.Positionable
import com.pandulapeter.kubriko.helpers.extensions.get
import com.pandulapeter.kubriko.helpers.extensions.sceneUnit
import com.pandulapeter.kubriko.manager.Manager
import com.pandulapeter.kubriko.types.SceneOffset
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlin.concurrent.Volatile

/**
 * Saves the game, loads it, and starts it over, all at the start of the next frame, so that what asks for it may run anywhere.
 * There is one saved game. A storyline saves by itself whenever a beat is over, but never over a saved game from an earlier run
 * the player neither loaded nor started over, so opening the game loses nothing.
 *
 * The game goes through the [Phase]s in order: it only starts once it is known whether there is a saved game, which the storage
 * tells a few frames after the game is shown.
 */
abstract class GeneratedSavedGame(protected val isInSceneEditor: Boolean) : Manager() {

    private enum class Phase {

        /**
         * Nothing of the game has started, since the storage wasn't read yet.
         */
        WAITING,

        /**
         * The game started, and what its first Blocks asked for comes on the next frame, before the first Scene is loaded. Played from a
         * beat or a Scene in Kubriko Creator, it lasts until that Scene is there, and takes the game nowhere else.
         */
        OPENING,

        PLAYING,

        /**
         * The Scene of a saved or a new game is being loaded, which nothing the last Scene still asks for changes.
         */
        STARTING,
    }

    @Volatile
    private var phase = if (isInSceneEditor) Phase.OPENING else Phase.WAITING
    private val isFirstSceneWanted = MutableStateFlow(isInSceneEditor)

    /**
     * Whether a viewport shows the game, without which the storage is never opened.
     */
    @Volatile
    private var isShown = false
    private var framesWaited = 0
    private var millisecondsWaited = 0
    private lateinit var storage: GeneratedSaveStorage

    /**
     * Whether what [storage] holds was read.
     */
    private var isRead = false
    private var saved by mutableStateOf<GeneratedSavedValues?>(null)

    /**
     * Whether [saved] is a game the player hasn't taken up, which only one they ask to save may replace.
     */
    private var isProtected = false

    /**
     * Whether a Block saved the game before the storage was read, which then replaces what that holds.
     */
    private var isSavedUnread = false

    @Volatile
    private var isSaveWanted = false

    @Volatile
    private var isLoadWanted = false

    @Volatile
    private var newGameScene: String? = null

    /**
     * What the game starts with once its Scene arrives, or null while nothing starts.
     */
    @Volatile
    private var startingValues: GeneratedSavedValues? = null
    private var startingScene = ""
    private var triesLeft = 0
    private var millisecondsSinceTry = 0

    /**
     * Whether what started goes to [firstScene], since its own Scene is gone.
     */
    private var isElsewhere = false

    /**
     * The members of the cast who weren't in the Scene a saved game started in, but have values in it ([owedValues]): they are given
     * those once they come.
     */
    private val owed = ArrayList<String>()
    private var owedValues = GeneratedSavedValues()

    /**
     * The Actors of [owed] members that came on the last frame: what one does as it starts, which it may only do on the frame after
     * it came, would replace what it is given before.
     */
    private val arrived = HashMap<String, Actor>()
    private lateinit var cast: GeneratedCast

    /**
     * Whether there is a saved game to load.
     */
    val isThere: Boolean get() = saved != null

    /**
     * Whether the game may start, as it is known whether there is a saved game. The Manager types wait for it.
     */
    val isOpen: Boolean get() = phase != Phase.WAITING

    /**
     * Whether Kubriko Creator plays the game from a beat or a Scene. It then keeps what it saves only while it runs, since the story
     * before it never happened.
     */
    protected abstract val isTrial: Boolean

    /**
     * The cast, each member with the name it is saved under.
     */
    protected abstract val members: Map<String, String>

    /**
     * The name of the Scene shown, as it is saved.
     */
    protected abstract val shownScene: String?

    /**
     * Whether the shown Scene's Actors are all in the game, and no other is being loaded.
     */
    protected abstract val isSceneThere: Boolean

    /**
     * The Scene the game starts in, or null for none.
     */
    protected abstract val firstScene: String?

    /**
     * What the Scene saved as [saved] is called.
     */
    protected abstract fun sceneNamed(saved: String): String

    /**
     * Goes to [scene], even if it is the one shown: [onLeft] once the last Scene's Actors are gone, between two frames, and then with
     * what [onArriving] makes of its own.
     */
    protected abstract fun goTo(scene: String, onLeft: () -> Unit, onArriving: (List<Actor>) -> List<Actor>)

    /**
     * Whether [actor] goes on to the next Scene while one is being loaded, rather than leaving with the last one.
     */
    protected abstract fun stays(actor: Actor): Boolean

    /**
     * Whether [actor] only gives Manager types whose values are saved what they have as its Scene starts.
     */
    protected abstract fun givesSavedValues(actor: Actor): Boolean

    /**
     * Saves what the Manager types keep.
     */
    protected abstract fun save(values: GeneratedSavedValues)

    /**
     * Gives the Manager types what [values] holds, or what they start with.
     */
    protected abstract fun load(values: GeneratedSavedValues)

    /**
     * Has every storyline wait while [isHeld], and then start its beat over.
     */
    protected abstract fun holdStorylines(isHeld: Boolean)
    protected abstract fun saveMember(member: String, actor: Actor, name: String, values: GeneratedSavedValues)
    protected abstract fun loadMember(member: String, actor: Actor, name: String, values: GeneratedSavedValues)

    /**
     * A new Actor that is [member], or null for one no Block ever adds.
     */
    protected abstract fun newMember(member: String): Actor?

    override fun onInitialize(kubriko: Kubriko) {
        if (isInSceneEditor) return
        cast = GeneratedCast.of(kubriko)
        storage = GeneratedSaveStorage(kubriko.get())
    }

    @Composable
    override fun Composable(windowInsets: WindowInsets) {
        SideEffect { isShown = true }
    }

    /**
     * Has the game start at once, as one without a saved game: called before a game no viewport shows starts, as in a test, which would
     * otherwise find that out after a few frames.
     */
    fun startWithoutStorage() {
        if (phase == Phase.WAITING) phase = Phase.OPENING
    }

    /**
     * Waits until the first Scene may be loaded: what the game's first Blocks asked for may have gone to another.
     */
    suspend fun awaitFirstScene() {
        isFirstSceneWanted.first { it }
    }

    /**
     * Saves the game as it is. A storyline saved within a beat starts that beat over when it is loaded.
     */
    fun save() {
        isSaveWanted = true
    }

    /**
     * Goes back to the saved game, if there is one.
     */
    fun load() {
        if (phase != Phase.STARTING) isLoadWanted = true
    }

    /**
     * Starts the game over in [scene]: what a saved game keeps is as it was at first. The saved game stays until something is saved.
     */
    fun startNewGame(scene: String) {
        if (phase != Phase.STARTING) newGameScene = scene
    }

    /**
     * Saves the game because a beat is over, unless it is about to go elsewhere.
     */
    protected fun saveBeat() {
        if (phase == Phase.PLAYING && !isProtected && !isLoadWanted && newGameScene == null) write()
    }

    override fun onUpdate(deltaTimeInMilliseconds: Int) {
        if (isInSceneEditor) return
        if (!isRead && storage.isRead) onRead()
        when (phase) {
            Phase.WAITING -> {
                framesWaited++
                millisecondsWaited += deltaTimeInMilliseconds
                if (isRead || (if (isShown) millisecondsWaited >= MAXIMUM_WAIT else framesWaited >= FRAMES_UNTIL_SHOWN)) phase = Phase.OPENING
            }
            Phase.OPENING -> begin()
            Phase.PLAYING -> answer(isOpening = false)
            Phase.STARTING -> arrive(deltaTimeInMilliseconds)
        }
        // No Actor starts on a frame that takes no time.
        if (phase == Phase.PLAYING && owed.isNotEmpty() && deltaTimeInMilliseconds > 0) giveOwed()
    }

    private fun begin() {
        if (isTrial) {
            isLoadWanted = false
            newGameScene = null
        } else {
            answer(isOpening = true)
        }
        if (!isFirstSceneWanted.value) {
            isFirstSceneWanted.value = true
            if (phase == Phase.OPENING) holdStorylines(false)
        }
        if (phase == Phase.OPENING && (!isTrial || isSceneThere)) phase = Phase.PLAYING
    }

    /**
     * Does what was asked for since the last frame: what takes the game elsewhere comes first, and leaves nothing to save.
     */
    private fun answer(isOpening: Boolean) {
        val scene = newGameScene
        if (scene != null) {
            // The player had no say in one the game opens with.
            if (!isOpening) isProtected = false
            start(GeneratedSavedValues(), scene)
            return
        }
        if (isLoadWanted) {
            isLoadWanted = false
            val saved = saved
            if (saved != null) {
                isProtected = false
                start(saved, saved.text(SCENE, "").ifEmpty { null }?.let(::sceneNamed))
                return
            }
        }
        if (isSaveWanted) {
            isSaveWanted = false
            isProtected = false
            if (!isRead) isSavedUnread = true
            write()
        }
    }

    private fun onRead() {
        isRead = true
        val stored = storage.read()
        val current = saved
        if (current != null && (stored == null || isSavedUnread)) {
            if (!isTrial) storage.write(current)
        } else {
            saved = stored
            isProtected = stored != null
        }
    }

    private fun start(values: GeneratedSavedValues, scene: String?) {
        phase = Phase.STARTING
        isLoadWanted = false
        isSaveWanted = false
        newGameScene = null
        isElsewhere = false
        owed.clear()
        arrived.clear()
        startingValues = values
        holdStorylines(true)
        if (scene == null) {
            take(values)
            oweEveryone(values)
        } else {
            startingScene = scene
            triesLeft = TRIES - 1
            millisecondsSinceTry = 0
            goTo(scene, values)
        }
    }

    /**
     * Goes on once the Scene of what started is there, or with the first Scene if its own is gone, as one deleted since the game was
     * saved is. It is only taken for gone after a few tries, as on the web reading it may just have failed.
     */
    private fun arrive(deltaTimeInMilliseconds: Int) {
        if (!isSceneThere) return
        startingValues?.let { values ->
            if (triesLeft > 0) {
                millisecondsSinceTry += deltaTimeInMilliseconds
                if (millisecondsSinceTry >= TIME_BETWEEN_TRIES) {
                    millisecondsSinceTry = 0
                    triesLeft--
                    goTo(startingScene, values)
                }
                return
            }
            val scene = firstScene
            if (scene != null && !isElsewhere) {
                isElsewhere = true
                goTo(scene, values)
                return
            }
            // No Scene can be read, so the saved game may still be fine another time.
            if (!values.isEmpty) isProtected = true
            take(values)
            oweEveryone(values)
        }
        phase = Phase.PLAYING
        holdStorylines(false)
    }

    /**
     * Goes to [scene] with [values], which wait until the last Scene's Actors are gone, since those would still change them, and come
     * before its own. A loaded game keeps its own over what the Scene gives the Manager types.
     */
    private fun goTo(scene: String, values: GeneratedSavedValues) = goTo(
        scene = scene,
        onLeft = { take(values) },
        onArriving = { actors -> arriving(if (values.isEmpty) actors else actors.filterNot(::givesSavedValues), values) },
    )

    private fun take(values: GeneratedSavedValues) {
        startingValues = null
        // Only the last Scene can have asked for it.
        isSaveWanted = false
        members.forEach { (member, name) -> cast.setGone(member, values.toggle("$name.$GONE", false)) }
        load(values)
    }

    /**
     * The Actors of a Scene, [actors], with the cast as [values] has it.
     */
    private fun arriving(actors: List<Actor>, values: GeneratedSavedValues): List<Actor> {
        // Where everyone was, was in the Scene that is gone.
        if (isElsewhere) {
            oweEveryone(values)
            return actors
        }
        val missing = ArrayList<Actor>()
        members.forEach { (member, name) ->
            if (values.toggle("$name.$OWED", false)) owe(member, values)
            if (!values.toggle("$name.$HERE", false)) return@forEach
            val placed = actors.firstOrNull { it is GeneratedCastMember && it.castMember == member }
            val actor = placed ?: newMember(member)?.let(cast::bring) ?: return@forEach
            (actor as? Positionable)?.let { positioned ->
                val position = positioned.body.position
                positioned.body.position = SceneOffset(values.number("$name.$X", position.x.raw).sceneUnit, values.number("$name.$Y", position.y.raw).sceneUnit)
            }
            loadMember(member, actor, name, values)
            if (placed == null) missing += actor
        }
        return actors + missing
    }

    private fun oweEveryone(values: GeneratedSavedValues) = members.forEach { (member, name) ->
        if (values.toggle("$name.$HERE", false) || values.toggle("$name.$OWED", false)) owe(member, values)
    }

    private fun owe(member: String, values: GeneratedSavedValues) {
        owedValues = values
        owed += member
    }

    private fun giveOwed() {
        var index = owed.size
        while (--index >= 0) {
            val member = owed[index]
            val actors = cast.actorsOf(member)
            if (actors.isNotEmpty() && arrived.put(member, actors[0]) === actors[0]) {
                loadMember(member, actors[0], members.getValue(member), owedValues)
                owed.removeAt(index)
                arrived.remove(member)
            }
        }
    }

    private fun write() {
        val values = GeneratedSavedValues()
        shownScene?.let { values.putText(SCENE, it) }
        save(values)
        val isSceneThere = isSceneThere
        members.forEach { (member, name) ->
            if (member in owed) {
                values.putAll(owedValues, prefix = "$name.")
                values.putToggle("$name.$HERE", false)
                values.putToggle("$name.$OWED", true)
            }
            values.putToggle("$name.$GONE", cast.isGone(member))
            if (member in owed) return@forEach
            // Those still here while another Scene is loaded are the last one's, but for who goes on to it.
            val actor = cast.actorsOf(member).firstOrNull()?.takeIf { isSceneThere || stays(it) }
            if (actor != null) {
                values.putToggle("$name.$HERE", true)
                (actor as? Positionable)?.body?.position?.let { position ->
                    values.putNumber("$name.$X", position.x.raw)
                    values.putNumber("$name.$Y", position.y.raw)
                }
                saveMember(member, actor, name, values)
            }
        }
        // Until the storage was read, an earlier run's saved game may be in it.
        if (isRead && !isTrial && !storage.write(values)) return
        saved = values
    }

    private companion object {
        const val SCENE = ":scene"
        const val GONE = ":gone"
        const val HERE = ":here"
        const val OWED = ":owed"
        const val X = ":x"
        const val Y = ":y"

        /**
         * A game that is shown is composed within the first of its frames.
         */
        const val FRAMES_UNTIL_SHOWN = 10

        /**
         * How long the game waits for a storage that says nothing, in milliseconds.
         */
        const val MAXIMUM_WAIT = 5_000

        /**
         * How often the Scene of a saved game is read before it is taken for gone.
         */
        const val TRIES = 3
        const val TIME_BETWEEN_TRIES = 1_000
    }
}
