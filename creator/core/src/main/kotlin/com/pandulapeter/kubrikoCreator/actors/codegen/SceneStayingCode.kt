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

import com.pandulapeter.kubrikoCreator.actors.BlockScope
import com.pandulapeter.kubrikoCreator.actors.CastMembers
import com.pandulapeter.kubrikoCreator.actors.codegen.ActorClassCode.LEFT_FIELD
import com.pandulapeter.kubrikoCreator.actors.codegen.ActorCountCode.appendStart
import com.pandulapeter.kubrikoCreator.actors.codegen.BlockCodeGenerator.REMOVED_FIELD
import com.pandulapeter.kubrikoCreator.actors.codegen.BlockCodeGenerator.SCENES_FIELD
import com.pandulapeter.kubrikoCreator.actors.codegen.ScenesCodeGenerator.SCENE_CHANGES_FIELD
import com.pandulapeter.kubrikoCreator.actors.codegen.ScenesCodeGenerator.SCENE_CHANGES_WHEN_ADDED_FIELD
import com.pandulapeter.kubrikoCreator.actors.codegen.ScenesCodeGenerator.SCENE_STARTED_FIELD

/**
 * Staying when the Scene changes ([com.pandulapeter.kubrikoCreator.actors.ActorTypeDefinition.staysBetweenScenes]), in a project
 * with such a type. `GeneratedScenes` adds these Actors again right after its `removeAll`. Kubriko tells them nothing of it if both are
 * in one batch, and that they were removed and added otherwise, so while [STAYING_FIELD] is set they take no notice of either, and are
 * moved into the next Scene ([ENTER_FUNCTION]) as its first Actors would be added.
 */
internal object SceneStayingCode {
    const val INTERFACE_NAME = "StayingActor"
    const val INTERFACE = "${ScenesCodeGenerator.SCENES_NAME}.$INTERFACE_NAME"

    /**
     * The type an Actor stays as, whose Actors the next Scene places don't come in then, but for other members of the cast.
     */
    private const val NAME_FIELD = "_stayingAs"
    private const val STAYING_FIELD = "_isStaying"
    private const val ENTER_FUNCTION = "_enterScene"
    private const val ACTORS_FIELD = "_stayingActors"
    private const val START_FUNCTION = "_startStaying"
    private const val END_FUNCTION = "_endStaying"
    private const val ARRIVING_FUNCTION = "_withoutStaying"
    private const val ARE_TWO_FUNCTION = "_areTwoMembers"

    /**
     * Whether [actor] goes on to the next Scene once the one shown changes.
     */
    fun stays(actor: String) = "($actor as? $INTERFACE)?.$NAME_FIELD != null"

    /**
     * The first line of `onAdded` and of `onRemoved`. One a Block removes as the Scene changes is removed as any other, once.
     */
    const val ADDED_GUARD = "        if ($STAYING_FIELD) return"
    const val REMOVED_GUARD = "        if ($LEFT_FIELD || ($STAYING_FIELD && !$REMOVED_FIELD)) return"

    /**
     * Whether the camera's target goes on to the next Scene.
     */
    const val IS_TARGET_STAYING = "(cameraTarget as? $INTERFACE_NAME)?.$STAYING_FIELD == true"

    /**
     * The members of the class of the types of [name], in a family its topmost's, each final class of which says who stays.
     */
    fun StringBuilder.appendMembers(name: String, isFamilyRoot: Boolean, countedTypes: List<String>, scope: BlockScope) {
        appendLine()
        if (isFamilyRoot) appendLine("    override val $NAME_FIELD: String? get() = null") else appendName(name)
        appendLine()
        appendLine("    @kotlin.concurrent.Volatile")
        appendLine("    final override var $STAYING_FIELD = false")
        appendLine()
        appendLine("    final override fun $ENTER_FUNCTION() {")
        appendLine("        if ($REMOVED_FIELD) return")
        appendLine("        $SCENE_CHANGES_WHEN_ADDED_FIELD = $SCENES_FIELD.$SCENE_STARTED_FIELD")
        if (countedTypes.isNotEmpty()) {
            appendLine("        ${ActorCountCode.STOP_CALL}")
            appendStart(name, countedTypes, scope)
            // A Block on the game's own thread may have removed it meanwhile.
            appendLine("        if ($REMOVED_FIELD) ${ActorCountCode.STOP_CALL}")
        }
        appendLine("    }")
    }

    /**
     * What the final class of a type that stays, in a family, says of its own.
     */
    fun StringBuilder.appendName(name: String) {
        appendLine("    override val $NAME_FIELD: String? get() = if ($REMOVED_FIELD) null else \"$name\"")
    }

    /**
     * `GeneratedScenes`' members.
     *
     * @param hasCast Whether the project has a cast ([CastCode]), of whose members several of one type may be in a Scene.
     */
    fun scenesMembers(hasCast: Boolean) = """
            |
            |    /**
            |     * An Actor that may stay in the game when the Scene changes.
            |     */
            |    interface $INTERFACE_NAME : ${SceneLoadingCode.MEMBER_INTERFACE} {
            |
            |        /**
            |         * The name of its type, or null for one that leaves with its Scene, or was removed.
            |         */
            |        val $NAME_FIELD: String?
            |
            |        /**
            |         * Whether it is being taken to the next Scene, and hears nothing of Kubriko removing it and adding it again.
            |         */
            |        var $STAYING_FIELD: Boolean
            |
            |        /**
            |         * Makes it one of the Actors of the Scene being started.
            |         */
            |        fun $ENTER_FUNCTION()
            |    }
            |
            |    /**
            |     * The Actors being taken to the next Scene, until it is settled.
            |     */
            |    @Volatile
            |    private var $ACTORS_FIELD: List<$INTERFACE_NAME> = emptyList()
            |
            |    /**
            |     * Finds the Actors that stay in the game, none unless [canStay], under the load lock. Those still on their way from the
            |     * last change go on.
            |     */
            |    private fun $START_FUNCTION(canStay: Boolean): List<$INTERFACE_NAME> {
            |        val actors = if (canStay) ($ACTORS_FIELD + actorManager.allActors.value.filterIsInstance<$INTERFACE_NAME>()).distinct().filter { it.$NAME_FIELD != null } else emptyList()
            |        $ACTORS_FIELD.forEach { if (it !in actors) it.$STAYING_FIELD = false }
            |        actors.forEach { it.$STAYING_FIELD = true }
            |        $ACTORS_FIELD = actors
            |        return actors
            |    }
            |
            |    /**
            |     * Those of [actors], just read from a Scene, whose type nobody who stayed is of${if (hasCast) ",\n            |     * unless they are two different members of the cast" else ""}.
            |     */
            |    private fun $ARRIVING_FUNCTION(actors: List<Actor>): List<Actor> {
            |        val staying = $ACTORS_FIELD
            |        if (staying.isEmpty()) return actors
            |        return actors.filterNot { actor ->
            |            val type = (actor as? $INTERFACE_NAME)?.$NAME_FIELD ?: return@filterNot false
            |            staying.any { it.$NAME_FIELD == type${if (hasCast) " && !$ARE_TWO_FUNCTION(actor, it)" else ""} }
            |        }
            |    }
            |
            |    /**
            |     * Ends the staying of the Actors once they are in the Scene [number], unless another change already started. One removed
            |     * meanwhile goes now.
            |     */
            |    private fun $END_FUNCTION(number: Int) {
            |        val actors = _withLoadLock {
            |            if (number != $SCENE_CHANGES_FIELD) return
            |            $ACTORS_FIELD.also { actors ->
            |                $ACTORS_FIELD = emptyList()
            |                actors.forEach { it.$STAYING_FIELD = false }
            |            }
            |        }
            |        val present = actorManager.allActors.value
            |        actors.forEach { if (it.$NAME_FIELD == null) actorManager.remove(it) else if (it !in present) it.onRemoved() }
            |    }
    """.trimMargin() + if (hasCast) twoMembersFunction() else ""

    private fun twoMembersFunction() = """
            |
            |
            |    /**
            |     * Whether [first] and [second] are two different members of the cast.
            |     */
            |    private fun $ARE_TWO_FUNCTION(first: Actor, second: Actor): Boolean {
            |        val member = (first as? ${CastCode.INTERFACE})?.${CastMembers.PROPERTY}.orEmpty()
            |        val other = (second as? ${CastCode.INTERFACE})?.${CastMembers.PROPERTY}.orEmpty()
            |        return member.isNotEmpty() && other.isNotEmpty() && member != other
            |    }
    """.trimMargin()

    /**
     * What a Scene change runs before anything else, and what it adds again after the last Scene's Actors were removed. A saved game's
     * Scene starts as it was saved, so nobody stays then.
     */
    fun startCode(isSaving: Boolean) = "val staying = $START_FUNCTION(canStay = ${if (isSaving) "onLeft == null" else "true"})"
    const val ADD_CODE = "actorManager.add(staying)"

    /**
     * What a `_SceneStart` and a `_SceneEnd` run.
     */
    const val ENTER_CODE = "$ACTORS_FIELD.forEach { it.$ENTER_FUNCTION() }"
    const val END_CALL = "$END_FUNCTION(number)"

    fun arriving(actors: String) = "$ARRIVING_FUNCTION($actors)"
}
