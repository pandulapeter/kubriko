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

/**
 * Sleeping far off screen ([com.pandulapeter.kubrikoCreator.actors.ActorTypeDefinition.sleepsFarAway]): Kubriko stops updating an
 * Actor that isn't always active, and what reaches one from outside its update (a collision, a key, an offer) asks whether it
 * is awake first. Kubriko's own list of the Actors it updates answers that, so the two never differ, and it is looked
 * through only once it changed.
 */
internal object SleepingCode {
    private const val ACTIVE_FIELD = "isAlwaysActive"
    private const val AWAKE_FUNCTION = "_isAwake"
    const val IS_ASLEEP = "!$AWAKE_FUNCTION()"
    const val GUARD = "        if ($IS_ASLEEP) return"
    const val DYNAMIC_IMPORT = "com.pandulapeter.kubriko.actor.traits.Dynamic"

    /**
     * What lets the Actors of the final class of a type sleep, whatever its family's base class or its hand-written parent says. One that
     * hasn't started is awake, since what it does then may bring it near the screen, and Kubriko only looks for that now and then. The base
     * class may have been changed by hand before Actors started on the frame, which [startsOnFrame] tells.
     */
    fun sleepsLine(startsOnFrame: Boolean) = "    override val $ACTIVE_FIELD ${if (startsOnFrame) "get() = !${StartsCode.STARTED_FIELD}" else "= false"}"

    /**
     * Keeps a Dynamic Actor updating while it is far outside the screen, as GameMaker's instances do: a Scene can be
     * larger than the screen, and its Timers, spawners, and chasers have to keep working there.
     */
    const val ALWAYS_ACTIVE_LINE = "    override val $ACTIVE_FIELD = true"

    fun StringBuilder.appendAwakeMembers() {
        appendLine()
        appendLine("    /**")
        appendLine("     * The Actors Kubriko updated when [$AWAKE_FUNCTION] was last asked, and whether this was one of them.")
        appendLine("     */")
        appendLine("    private var _awakeActors: List<Dynamic>? = null")
        appendLine("    private var _wasAwake = true")
        appendLine()
        appendLine("    /**")
        appendLine("     * Whether the Actor is near enough to the screen to do anything, rather than asleep.")
        appendLine("     */")
        appendLine("    private fun $AWAKE_FUNCTION(): Boolean {")
        appendLine("        if ($ACTIVE_FIELD) return true")
        appendLine("        val actors: List<Dynamic> = actorManager.activeDynamicActors.value")
        appendLine("        if (actors !== _awakeActors) {")
        appendLine("            _awakeActors = actors")
        appendLine("            _wasAwake = false")
        appendLine("            for (index in actors.indices) {")
        appendLine("                if (actors[index] === this) {")
        appendLine("                    _wasAwake = true")
        appendLine("                    break")
        appendLine("                }")
        appendLine("            }")
        appendLine("        }")
        appendLine("        return _wasAwake")
        appendLine("    }")
    }
}
