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

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.pandulapeter.kubriko.Kubriko
import com.pandulapeter.kubriko.actor.Actor
import com.pandulapeter.kubriko.actor.traits.Positionable
import com.pandulapeter.kubriko.helpers.extensions.get
import com.pandulapeter.kubriko.helpers.extensions.sceneUnit
import com.pandulapeter.kubriko.logger.Logger
import com.pandulapeter.kubriko.manager.ActorManager
import com.pandulapeter.kubriko.manager.Manager
import com.pandulapeter.kubriko.persistence.PersistenceManager
import com.pandulapeter.kubriko.types.SceneOffset
import kotlinx.coroutines.flow.MutableStateFlow
import kotlin.concurrent.Volatile

/**
 * Saves the game, loads it, and starts it over, all at the start of the next frame, so that what asks for it may run anywhere.
 * There is one saved game. A storyline saves by itself whenever a beat is over, but never over a saved game from an earlier run
 * the player neither loaded nor started over, so opening the game loses nothing.
 */
@OptIn(kotlin.concurrent.atomics.ExperimentalAtomicApi::class)
abstract class GeneratedSavedGame(protected val isInSceneEditor: Boolean) : Manager() {

    /**
     * What the storage holds: one text cut into parts, since a value it keeps may only be so long on some platforms.
     */
    private var parts: List<MutableStateFlow<String>> = emptyList()

    /**
     * Which of [parts] were read from the storage, a bit for each, which is only opened once the game is shown.
     */
    private val readParts = kotlin.concurrent.atomics.AtomicInt(0)
    private var isRead = false
    private var saved by mutableStateOf<GeneratedSavedValues?>(null)

    /**
     * Whether [saved] was written by this run of the game.
     */
    private var isWritten = false

    /**
     * Whether the player loaded the saved game, saved over it, or started a new one, so that beats may be saved over it too.
     */
    private var isTakenUp = false

    @Volatile
    private var isSaveWanted = false

    @Volatile
    private var isLoadWanted = false

    @Volatile
    private var newGameScene: String? = null
    private var isStarting = false

    /**
     * What the game starts with once its Scene arrives, or null while nothing starts.
     */
    @Volatile
    private var startingValues: GeneratedSavedValues? = null

    /**
     * Whether what started goes to [firstScene], since its own Scene is gone.
     */
    private var isScenelessStart = false
    private lateinit var cast: GeneratedCast

    /**
     * Whether there is a saved game to load.
     */
    val isThere: Boolean get() = saved != null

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
     * Goes to [scene], even if it is the one shown: [onLeaving] once the last Scene's Actors are told to go, and then with what
     * [onArriving] makes of its own.
     */
    protected abstract fun goTo(scene: String, onLeaving: () -> Unit, onArriving: (List<Actor>) -> List<Actor>)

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
        val persistenceManager = kubriko.get<PersistenceManager>()
        parts = List(PART_COUNT) { index ->
            // The storage writes every value back once it was read, which is the only sign of one it doesn't hold.
            persistenceManager.generic(
                key = "$KEY$index",
                defaultValue = "",
                serializer = { text -> text.also { onPartRead(index) } },
                deserializer = { it },
            )
        }
    }

    private fun onPartRead(index: Int) {
        while (true) {
            val current = readParts.load()
            if (readParts.compareAndSet(current, current or (1 shl index))) return
        }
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
        isLoadWanted = true
    }

    /**
     * Starts the game over in [scene]: what a saved game keeps is as it was at first. The saved game stays until something is saved.
     */
    fun startNewGame(scene: String) {
        newGameScene = scene
    }

    /**
     * Saves the game because a beat is over.
     */
    protected fun saveBeat() {
        if (isStarting || (saved != null && !isWritten && !isTakenUp)) return
        write()
    }

    override fun onUpdate(deltaTimeInMilliseconds: Int) {
        if (isInSceneEditor) return
        if (!isRead && readParts.load() == (1 shl PART_COUNT) - 1) onRead()
        if (isStarting) {
            if (!isSceneThere) return
            startingValues?.let { values ->
                // Nothing arrived, so the Scene is gone: it was deleted since the game was saved.
                val scene = firstScene
                if (scene != null && !isScenelessStart) {
                    isScenelessStart = true
                    goTo(scene, values)
                    return
                }
                take(values)
            }
            isStarting = false
            holdStorylines(false)
        }
        val scene = newGameScene
        if (scene != null) {
            newGameScene = null
            isLoadWanted = false
            isSaveWanted = false
            start(GeneratedSavedValues(), scene)
            return
        }
        if (isSaveWanted) {
            isSaveWanted = false
            isLoadWanted = false
            isTakenUp = true
            write()
        }
        if (isLoadWanted) {
            val saved = saved
            // One asked for as the game opens waits until the storage was read.
            if (saved != null || isRead) isLoadWanted = false
            if (saved != null) start(saved, saved.text(SCENE, "").ifEmpty { null }?.let(::sceneNamed))
        }
    }

    private fun onRead() {
        isRead = true
        val stored = read()
        if (isWritten && (stored == null || isTakenUp)) {
            saved?.let(::store)
        } else {
            saved = stored
            isWritten = false
        }
    }

    private fun start(values: GeneratedSavedValues, scene: String?) {
        isTakenUp = true
        isStarting = true
        isScenelessStart = false
        startingValues = values
        holdStorylines(true)
        if (scene == null) take(values) else goTo(scene, values)
    }

    /**
     * Goes to [scene] with [values], which wait until its Actors arrive, since the last Scene's would still change them. A loaded
     * game keeps its own over what the Scene gives the Manager types.
     */
    private fun goTo(scene: String, values: GeneratedSavedValues) = goTo(
        scene = scene,
        onLeaving = { take(values) },
        onArriving = { actors -> listOf(Loading(values)) + arriving(if (values.isEmpty) actors else actors.filterNot(::givesSavedValues), values) },
    )

    private fun take(values: GeneratedSavedValues) {
        startingValues = null
        members.forEach { (member, name) -> cast.setGone(member, values.toggle("$name.$GONE", false)) }
        load(values)
    }

    /**
     * The first Actor of a Scene a saved game starts in, which gives the Manager types their values once more, as the last Scene's Actors
     * may have changed them until the frame they were in was over. It removes itself again.
     */
    private inner class Loading(private val values: GeneratedSavedValues) : Actor {
        override fun onAdded(kubriko: Kubriko) {
            load(values)
            kubriko.get<ActorManager>().remove(this)
        }
    }

    /**
     * The Actors of a Scene, [actors], with the cast as [values] has it.
     */
    private fun arriving(actors: List<Actor>, values: GeneratedSavedValues): List<Actor> {
        val missing = ArrayList<Actor>()
        members.forEach { (member, name) ->
            // Where they were was in the Scene that is gone.
            if (isScenelessStart || !values.toggle("$name.$HERE", false)) return@forEach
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

    private fun write() {
        val values = GeneratedSavedValues()
        shownScene?.let { values.putText(SCENE, it) }
        save(values)
        val isSceneThere = isSceneThere
        members.forEach { (member, name) ->
            values.putToggle("$name.$GONE", cast.isGone(member))
            // Those still here while another Scene is loaded are the last one's.
            val actor = if (isSceneThere) cast.actorsOf(member).firstOrNull() else null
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
        if (isRead && !store(values)) return
        saved = values
        isWritten = true
    }

    /**
     * Each part begins with what tells the parts of one save from those of another, since the storage writes them one by one.
     */
    private fun store(values: GeneratedSavedValues): Boolean {
        val pieces = piecesOf(values.toText())
        if (pieces.size > parts.size) {
            Logger.log(message = "The game keeps too much to be saved.", source = "GeneratedSavedGame")
            println("[GeneratedSavedGame] The game keeps too much to be saved.")
            return false
        }
        val stamp = (parts.first().value.substringBefore(' ').toLongOrNull() ?: 0L) + 1L
        for (index in pieces.indices.reversed()) parts[index].value = "$stamp ${pieces.size} ${pieces[index]}"
        return true
    }

    /**
     * [text] cut into parts, none within a character of two halves, which not every platform would store.
     */
    private fun piecesOf(text: String): List<String> = buildList {
        var start = 0
        do {
            var end = minOf(start + PART_LENGTH, text.length)
            if (end < text.length && text[end - 1].isHighSurrogate()) end--
            add(text.substring(start, end))
            start = end
        } while (start < text.length)
    }

    /**
     * What the storage holds, or null if it holds no saved game, or parts of two.
     */
    private fun read(): GeneratedSavedValues? {
        val first = parts.first().value.split(' ', limit = 3)
        val count = first.getOrNull(1)?.toIntOrNull()?.takeIf { it in 1..parts.size } ?: return null
        val pieces = parts.take(count).map { it.value.split(' ', limit = 3) }
        if (pieces.any { it.size < 3 || it[0] != first[0] }) return null
        return GeneratedSavedValues.of(pieces.joinToString("") { it[2] })
    }

    private companion object {
        const val KEY = "generated.save."
        const val PART_COUNT = 8
        const val PART_LENGTH = 8_000
        const val SCENE = ":scene"
        const val GONE = ":gone"
        const val HERE = ":here"
        const val X = ":x"
        const val Y = ":y"
    }
}
