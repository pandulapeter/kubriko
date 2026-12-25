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

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import com.pandulapeter.kubriko.Kubriko
import com.pandulapeter.kubriko.actor.Actor
import com.pandulapeter.kubriko.actor.body.BoxBody
import com.pandulapeter.kubriko.actor.traits.Positionable
import com.pandulapeter.kubriko.helpers.extensions.get
import com.pandulapeter.kubriko.helpers.extensions.toOffset
import com.pandulapeter.kubriko.manager.ActorManager
import com.pandulapeter.kubriko.manager.Manager
import com.pandulapeter.kubriko.manager.StateManager
import com.pandulapeter.kubriko.manager.ViewportManager
import com.pandulapeter.kubriko.types.SceneOffset

/**
 * What [actor] says in passing.
 */
class GeneratedRemark(val actor: Positionable, val line: GeneratedLine, internal var secondsLeft: Float) {
    internal var wasHere = false
    internal var secondsAwaited = 0f
}

/**
 * What is said in the game, in the player's language, and what Actors say in passing, on the game's own time. What is asked of it is
 * done at the next frame, whichever thread asks.
 *
 * @param isInSceneEditor True in the Scene editor, where nobody speaks.
 */
@OptIn(kotlin.concurrent.atomics.ExperimentalAtomicApi::class)
abstract class GeneratedSpeech(protected val isInSceneEditor: Boolean) : Manager() {
    protected lateinit var _actorManager: ActorManager
        private set
    protected lateinit var _stateManager: StateManager
        private set
    internal val _lock = kotlin.concurrent.atomics.AtomicInt(0)

    /**
     * What Actors say in passing, each until its time is over or its Actor is gone.
     */
    var remarks by mutableStateOf(emptyList<GeneratedRemark>())
        private set

    /**
     * Whether [remarks] are drawn above their Actors ([GeneratedRemarks]). A game drawing them itself sets it to false.
     */
    var showsRemarks by mutableStateOf(true)
    private val askedRemarks = mutableListOf<GeneratedRemark>()

    /**
     * Follows where the Actors of [remarks] are, which isn't Compose state.
     */
    private var remarksFrame by mutableIntStateOf(0)
    private lateinit var viewportManager: ViewportManager

    /**
     * What [line] says, in the player's language where the game is translated to it.
     */
    @Composable
    fun textOf(line: GeneratedLine): String = translated(line.key, line.text, line.values)

    /**
     * What [speaker] is called, in the player's language where the game is translated to it.
     */
    @Composable
    fun nameOf(speaker: GeneratedLineSpeaker): String = translated(speaker.key, speaker.name, emptyList())

    /**
     * The string resource called [key] showing [values], or [text] without one.
     */
    @Composable
    protected open fun translated(key: String?, text: String, values: List<Any>): String = text

    /**
     * Does [action] while no other thread does one. Inline, since it is done on every frame, which allocates nothing.
     */
    internal inline fun <T> withLock(action: () -> T): T {
        while (!_lock.compareAndSet(0, 1)) Unit
        try {
            return action()
        } finally {
            _lock.store(0)
        }
    }

    override fun onInitialize(kubriko: Kubriko) {
        _actorManager = kubriko.get()
        _stateManager = kubriko.get()
        viewportManager = kubriko.get()
    }

    override fun onUpdate(deltaTimeInMilliseconds: Int) {
        if (!isInSceneEditor && _stateManager.isRunning.value) updateRemarks(deltaTimeInMilliseconds / 1_000f)
    }

    override fun onDispose() {
        remarks = emptyList()
    }

    /**
     * Shows [line] above [actor] for [seconds] in place of what it said before; an empty one only ends that.
     */
    fun sayAloud(actor: Positionable, line: GeneratedLine, seconds: Float) {
        if (!isInSceneEditor) withLock { askedRemarks += GeneratedRemark(actor, line, seconds) }
    }

    /**
     * Where the middle of the top of [remark]'s Actor is in the view, in pixels.
     */
    fun topOf(remark: GeneratedRemark): Offset {
        remarksFrame
        val body = remark.actor.body
        val top = (body as? BoxBody)?.axisAlignedBoundingBox?.top ?: body.position.y
        val size = viewportManager.size.value
        return (SceneOffset(body.position.x, top) - viewportManager.cameraPosition.value).toOffset(viewportManager.scaleFactor.value) + Offset(size.width / 2, size.height / 2)
    }

    private fun updateRemarks(seconds: Float) {
        val asked = withLock { if (askedRemarks.isEmpty()) null else askedRemarks.toList().also { askedRemarks.clear() } }
        if (asked == null && remarks.isEmpty()) return
        val actors = _actorManager.allActors.value
        var isOneOver = false
        for (index in remarks.indices) {
            val remark = remarks[index]
            remark.secondsLeft -= seconds
            if (!remark.wasHere) remark.secondsAwaited += seconds
            if (!remark.isLeft(actors)) isOneOver = true
        }
        if (asked != null || isOneOver) {
            val said = remarks + asked.orEmpty()
            remarks = said.filterIndexed { index, remark -> remark.isLeft(actors) && remark.line.text.isNotEmpty() && said.indexOfLast { it.actor === remark.actor } == index }
        }
        remarksFrame++
    }

    /**
     * Whether it is still said. An Actor whose added Event says something is in the game's list only a moment later, unless it is
     * removed before that.
     */
    private fun GeneratedRemark.isLeft(actors: List<Actor>): Boolean {
        val isHere = actors.contains(actor)
        if (isHere) wasHere = true
        return secondsLeft > 0f && (isHere || (!wasHere && secondsAwaited < LONGEST_ADDING))
    }

    protected companion object {
        /**
         * How many seconds an Actor may take to be in the game's list once its added Event ran.
         */
        const val LONGEST_ADDING = 0.5f
    }
}
