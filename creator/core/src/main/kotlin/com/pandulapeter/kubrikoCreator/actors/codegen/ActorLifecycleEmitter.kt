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
import com.pandulapeter.kubrikoCreator.actors.EventDefinition
import com.pandulapeter.kubrikoCreator.actors.codegen.ActorClassCode.LEFT_FIELD
import com.pandulapeter.kubrikoCreator.actors.codegen.ActorClassImports.IS_IN_SCENE_EDITOR_LOCAL
import com.pandulapeter.kubrikoCreator.actors.codegen.ActorCountCode.appendStart
import com.pandulapeter.kubrikoCreator.actors.codegen.BlockCodeGenerator.REMOVED_FIELD
import com.pandulapeter.kubrikoCreator.actors.codegen.BlockCodeGenerator.SCENES_FIELD
import com.pandulapeter.kubrikoCreator.actors.codegen.KotlinParentCode.appendCall
import com.pandulapeter.kubrikoCreator.actors.codegen.ScenesCodeGenerator.SCENE_CHANGES_WHEN_ADDED_FIELD

/**
 * Writes what an Actor class does as it is added and removed, for [ActorClassEmitter]: looking its Managers up, running its
 * added Event and starting its first state ([startCall]), telling the Managers watching it, and what marking it removed does.
 *
 * @param callOf How the class calls the function of the first of some Events it has one for.
 * @param interactorGuard The class of the Actor type that interacts where only those of the class's Actors interact.
 */
internal class ActorLifecycleEmitter(
    private val features: ActorTypeFeatures,
    private val scope: BlockScope,
    private val imports: MutableSet<String>,
    private val callOf: (List<EventDefinition>) -> String?,
    private val startCall: String?,
    private val interactorGuard: String?,
) {
    fun StringBuilder.appendOnAdded(name: String) {
        imports += "com.pandulapeter.kubriko.Kubriko"
        if (features.lookups.any { it.substringAfter(": ") !in OWN_LOOKUPS }) imports += "com.pandulapeter.kubriko.helpers.extensions.get"
        appendLine()
        appendLine("    override fun onAdded(kubriko: Kubriko) {")
        if (features.mayStay) appendLine(SceneStayingCode.ADDED_GUARD)
        appendLine("        $LEFT_FIELD = false")
        features.lookups.map { it.split(": ") }.forEach { (field, manager) ->
            appendLine("        ${KotlinManagerCode.conditionOf(manager, scope)}$field = ${OWN_LOOKUPS[manager] ?: "kubriko.get()"}")
        }
        if (features.isSolid) appendLine(SolidCode.ENTER_LINE)
        if (features.goesAround) appendLine(NavigationCode.ENTER_LINE)
        appendCall(features.kotlinParent, "onAdded", "kubriko")
        if (features.keepsStart) appendLine(MovingCode.START_LINE)
        if (features.keepsSceneChanges) appendLine("        $SCENE_CHANGES_WHEN_ADDED_FIELD = $SCENES_FIELD.${ScenesCodeGenerator.SCENE_STARTED_FIELD}")
        if (features.countedTypes.isNotEmpty()) appendStart(name, features.countedTypes, scope)
        appendNotifications(name, features.watches.filter { it.isAdded })
        val addedCall = callOf(features.addedEvents)
        // What onAdded notified before the start may have removed the Actor already.
        val calls = listOfNotNull(addedCall, startCall?.let { "if (!$REMOVED_FIELD) $it" })
        if (calls.isNotEmpty()) {
            // The Scene editor adds an Actor again whenever it changes, which must not run its Blocks each time.
            if (features.lookups.any { it.startsWith("$SCENES_FIELD:") }) {
                appendGuarded("!$SCENES_FIELD.isInSceneEditor", calls)
            } else {
                // A game whose Managers were wired by hand may lack GeneratedScenes, and then isn't the Scene editor.
                imports += "com.pandulapeter.kubriko.helpers.extensions.get"
                appendLine("        val $IS_IN_SCENE_EDITOR_LOCAL = try {")
                appendLine("            kubriko.get<${ScenesCodeGenerator.SCENES_NAME}>().isInSceneEditor")
                appendLine("        } catch (_: IllegalStateException) {")
                appendLine("            false")
                appendLine("        }")
                appendGuarded("!$IS_IN_SCENE_EDITOR_LOCAL", calls)
            }
        }
        if (features.kotlinEvents.isNotEmpty()) appendLine("        ${KotlinEventCode.IN_GAME_FIELD} = true")
        appendLine("    }")
    }

    private fun StringBuilder.appendGuarded(condition: String, calls: List<String>) {
        if (calls.size == 1) {
            appendLine("        if ($condition) ${calls.single()}")
        } else {
            appendLine("        if ($condition) {")
            calls.forEach { appendLine("            $it") }
            appendLine("        }")
        }
    }

    /**
     * Notes that the Actor left, stops counting it ([ActorCountCode]) and the camera following it ([CameraCode]), and tells the Managers whose
     * actorRemoved Events are about these Actors that one was removed, however it was, unless it left with its Scene,
     * which [ScenesCodeGenerator.SCENE_CHANGES_FIELD] tells.
     */
    fun StringBuilder.appendOnRemoved(name: String) {
        val watches = features.watches.filterNot { it.isAdded }
        appendLine()
        appendLine("    override fun onRemoved() {")
        if (features.mayStay) appendLine(SceneStayingCode.REMOVED_GUARD)
        appendLine("        $LEFT_FIELD = true")
        if (features.kotlinEvents.isNotEmpty()) appendLine("        ${KotlinEventCode.IN_GAME_FIELD} = false")
        appendCall(features.kotlinParent, "onRemoved")
        if (features.countedTypes.isNotEmpty()) appendLine("        ${ActorCountCode.STOP_CALL}")
        // Removed by Kotlin or with its Scene rather than by a Block, so what it was offered hears it left reach here.
        features.interactor?.let { appendLine("        ${InteractionCode.endLineOf(interactorGuard)}") }
        val leftWithScene = "$SCENE_CHANGES_WHEN_ADDED_FIELD != $SCENES_FIELD.${ScenesCodeGenerator.SCENE_CHANGES_FIELD}"
        if (features.usesCamera) {
            // Marked before the camera lets go of it, so that a Block of it still running can't make the camera follow it again.
            if (watches.isNotEmpty()) appendLine("        val hasLeftWithScene = $leftWithScene")
            appendLine("        $SCENE_CHANGES_WHEN_ADDED_FIELD = ${ScenesCodeGenerator.SCENES_NAME}.${CameraCode.NOT_IN_SCENE}")
            appendLine("        $SCENES_FIELD.${CameraCode.UNFOLLOW_FUNCTION}(this)")
        }
        if (watches.isNotEmpty()) {
            appendLine("        if (${if (features.usesCamera) "hasLeftWithScene" else leftWithScene}) return")
            appendNotifications(name, watches)
        }
        appendLine("    }")
    }

    /**
     * The calls of [watches]' notify functions, each only for the Actors of its Actor type (and its descendants) when
     * the class is a family's base class, whose other members it isn't about.
     */
    private fun StringBuilder.appendNotifications(name: String, watches: List<ActorWatch>) {
        watches.forEach { watch ->
            val call = "${KotlinManagerCode.conditionOf(watch.manager, scope)}${scope.managerField(watch.manager)}.${watch.notifyFunction}()"
            appendLine(if (watch.actorType == name) "        $call" else "        if (this is ${scope.classOf(watch.actorType)}) $call")
        }
    }

    /**
     * What marking the Actor removed does at once rather than once Kubriko removes it: it stops counting it, makes a member of the cast gone, and runs its
     * removed Event, only the first time, on the thread of the Block that removed it.
     */
    fun StringBuilder.appendRemovedFieldSetter() {
        val removedCalls = listOfNotNull(
            // Before its removed Event, whose Blocks may ask whether it is gone.
            CastCode.REMOVED_CALL.takeIf { features.mayBeCast },
            if (features.firesRemovedEvent) callOf(features.removedEvents) else null,
            features.interactor?.let { InteractionCode.endLineOf(interactorGuard) },
        )
        if (features.countedTypes.isEmpty() && removedCalls.isEmpty()) return
        appendLine("        set(value) {")
        if (removedCalls.isNotEmpty()) appendLine("            val wasRemoved = field")
        appendLine("            field = value")
        if (features.countedTypes.isNotEmpty()) appendLine("            if (value) ${ActorCountCode.STOP_CALL}")
        when (removedCalls.size) {
            0 -> Unit
            1 -> appendLine("            if (value && !wasRemoved) ${removedCalls.single()}")
            else -> {
                appendLine("            if (value && !wasRemoved) {")
                removedCalls.forEach { appendLine("                $it") }
                appendLine("            }")
            }
        }
        appendLine("        }")
    }

    private companion object {

        /**
         * How the generated Managers are looked up that stand in for themselves in a game wired by hand without them.
         */
        val OWN_LOOKUPS = mapOf(ActorListsCode.NAME to ActorListsCode.lookup("kubriko"), CastCode.NAME to CastCode.lookup("kubriko"), ConversationsCode.NAME to ConversationsCode.lookup("kubriko"), SavingCode.NAME to SavingCode.lookup("kubriko"))
    }
}
