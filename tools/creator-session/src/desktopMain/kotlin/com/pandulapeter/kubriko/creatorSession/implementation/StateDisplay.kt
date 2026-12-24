/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubriko.creatorSession.implementation

import com.pandulapeter.kubriko.Kubriko
import com.pandulapeter.kubriko.creatorSession.implementation.RunningGame.Companion.actors
import com.pandulapeter.kubriko.helpers.extensions.get
import com.pandulapeter.kubriko.manager.ActorManager
import java.util.IdentityHashMap
import javax.swing.Timer

/**
 * Shows the states of the Actors of [game] while it is asked to, through a [StateOverlay] in each of its instances: one that
 * appears later gets one too, and one whose Scene changed, which removes every Actor, gets it back. Used on the thread the
 * game ticks on only.
 */
internal class StateDisplay(private val game: RunningGame) {
    private val overlays = IdentityHashMap<Kubriko, StateOverlay>()
    private val timer = Timer(ActorReader.INTERVAL_IN_MILLISECONDS.toInt()) { refresh() }

    /**
     * Shows the states from now on, or no longer if not [isShown].
     *
     * @return False if the game doesn't report its instances, so there is nothing to show them in.
     */
    fun show(isShown: Boolean): Boolean {
        if (game.instances == null) return false
        if (isShown) {
            refresh()
            timer.start()
        } else {
            timer.stop()
            overlays.forEach { (instance, overlay) -> instance.changeActors { remove(overlay) } }
            overlays.clear()
        }
        return true
    }

    /**
     * Looks at the instances and the Actors' states again, which showing them does ten times a second.
     */
    fun refresh() {
        val instances = game.instances.orEmpty()
        overlays.keys.retainAll { overlaid -> instances.any { it === overlaid } }
        instances.forEach { instance ->
            val overlay = overlays.getOrPut(instance, ::StateOverlay)
            if (!overlay.isAdded) instance.changeActors { add(overlay) }
            overlay.refresh(instance.actors(), game::stateOf)
        }
    }

    /**
     * Makes [change], unless this instance was disposed meanwhile.
     */
    private fun Kubriko.changeActors(change: ActorManager.() -> Unit) = try {
        get<ActorManager>().change()
    } catch (_: IllegalStateException) {
        Unit
    }
}
