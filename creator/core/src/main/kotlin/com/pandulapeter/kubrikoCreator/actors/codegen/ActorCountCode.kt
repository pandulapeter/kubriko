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

import com.pandulapeter.kubrikoCreator.actors.ActorTypeDefinition
import com.pandulapeter.kubrikoCreator.actors.ActorTypeFamily
import com.pandulapeter.kubrikoCreator.actors.BlockScope
import com.pandulapeter.kubrikoCreator.actors.BlockTypeDefinition
import com.pandulapeter.kubrikoCreator.actors.actorTypeReferences
import com.pandulapeter.kubrikoCreator.actors.checkedCondition
import com.pandulapeter.kubrikoCreator.actors.codegen.BlockCodeGenerator.SCENES_FIELD

/**
 * The counts of Actors the actorCount condition reads, so that a count costs the same however many Actors there are:
 * `GeneratedScenes` keeps one per counted Actor type, and the Actors of that type (and of those inheriting from it) add
 * themselves once they are added and take themselves away once a Block marks them removed (`isRemoved`) or Kubriko
 * removes them, whichever comes first. The two run on different threads, so a guard per Actor lets only one of them
 * take it away.
 *
 * Each Scene has counts of its own, which are read only once all its Actors were added, and the Actors a Scene change
 * removes stay in those of theirs, so no frame finds the type gone, or the last Scene's Actors among the new one's, while
 * one Scene takes the other's place.
 */
internal object ActorCountCode {

    private const val COUNTS_FIELD = "actorCounts"
    private const val STARTED_COUNTS_FIELD = "_startedActorCounts"
    private const val COUNT_FUNCTION = "actorCount"
    private const val CHANGE_FUNCTION = "change"
    private const val GUARD_CLASS = "ActorCountGuard"
    const val GUARD_FIELD = "actorCountGuard"
    private const val STOP_FUNCTION = "stopCounting"

    /**
     * The Actor types the actorCount conditions whose code is generated count, among [definitions], whose Actor types make
     * up [family], sorted.
     */
    fun countedTypesOf(
        definitions: List<BlockTypeDefinition>,
        actorTypeNames: Collection<String>,
        family: ActorTypeFamily = ActorTypeFamily(definitions.filterIsInstance<ActorTypeDefinition>()),
    ) = definitions.flatMap { definition ->
        definition.events.filter { GeneratedCode.isGenerated(it, definition.kind, actorTypeNames, GeneratedCode.stateNamesOf(definition, family)) }.flatMap { event ->
            event.blocks.flatMap { block -> block.checkedCondition?.actorTypeReferences.orEmpty() }.filter { it in actorTypeNames }
        }
    }.distinct().sorted()

    /**
     * The constant of `GeneratedScenes` naming the count of [actorType]: `ACTORS_BIG_BRICK` for `BigBrick`. Names that differ
     * in more than case, which is all the types of a project, never make the same one.
     */
    fun constantOf(actorType: String) = "ACTORS_" + buildString {
        actorType.forEachIndexed { index, character ->
            if (index > 0 && character.isUpperCase() && !actorType[index - 1].isUpperCase()) append('_')
            append(character.uppercaseChar())
        }
    }

    /**
     * How a condition reads the count of [actorType].
     */
    fun countOf(actorType: String) = "$SCENES_FIELD.$COUNT_FUNCTION(${ScenesCodeGenerator.SCENES_NAME}.${constantOf(actorType)})"

    /**
     * What starts the counts of a new Scene, as Kubriko is about to add its Actors, for [countedTypes].
     */
    fun startLinesOf(countedTypes: List<String>) = if (countedTypes.isEmpty()) emptyList() else listOf("$STARTED_COUNTS_FIELD = ${newCountsOf(countedTypes)}")

    /**
     * What makes the counts of a new Scene the ones that are read, once its Actors were added.
     */
    fun endLinesOf(countedTypes: List<String>) = if (countedTypes.isEmpty()) emptyList() else listOf("$COUNTS_FIELD = $STARTED_COUNTS_FIELD")

    private fun newCountsOf(countedTypes: List<String>) = "${AtomicsCode.PACKAGE}.AtomicIntArray(${countedTypes.size})"

    /**
     * What `GeneratedScenes` keeps the counts of [countedTypes] in, and how the Actors change them.
     */
    fun StringBuilder.appendScenesMembers(countedTypes: List<String>) {
        appendLine()
        appendLine("    /**")
        appendLine("     * The counts read, and those the Actors being added now are counted in, which are a new Scene's own until the")
        appendLine("     * last of its Actors was added.")
        appendLine("     */")
        appendLine("    @Volatile")
        appendLine("    private var $COUNTS_FIELD = ${newCountsOf(countedTypes)}")
        appendLine()
        appendLine("    @Volatile")
        appendLine("    private var $STARTED_COUNTS_FIELD = $COUNTS_FIELD")
        appendLine()
        appendLine("    /**")
        appendLine("     * How many Actors of a counted Actor type ([${constantOf(countedTypes.first())}], …) are in the Scene, those of the types inheriting")
        appendLine("     * from it included, leaving out those a Block removed. While a Scene change replaces them, it stays what it was.")
        appendLine("     */")
        appendLine("    fun $COUNT_FUNCTION(type: Int): Int = $COUNTS_FIELD.loadAt(type)")
        appendLine()
        appendLine("    /**")
        appendLine("     * Whether an Actor is counted: from when it is added until a Block or Kubriko removes it, whichever is first, so the")
        appendLine("     * threads they run on never both take it away. One leaving with its Scene stays counted in that Scene's counts.")
        appendLine("     */")
        appendLine("    class $GUARD_CLASS {")
        appendLine("        private val isCounted = ${AtomicsCode.PACKAGE}.AtomicBoolean(false)")
        appendLine()
        appendLine("        private var scenes: ${ScenesCodeGenerator.SCENES_NAME}? = null")
        appendLine("        private var counts: ${AtomicsCode.PACKAGE}.AtomicIntArray? = null")
        appendLine("        private var scene = 0")
        appendLine()
        appendLine("        /**")
        appendLine("         * Whether the Actor, being added to a Scene of [scenes], has to be counted from now on.")
        appendLine("         */")
        appendLine("        fun start(scenes: ${ScenesCodeGenerator.SCENES_NAME}): Boolean {")
        appendLine("            if (isCounted.load()) return false")
        appendLine("            this.scenes = scenes")
        appendLine("            counts = scenes.$STARTED_COUNTS_FIELD")
        appendLine("            scene = scenes.${ScenesCodeGenerator.SCENE_STARTED_FIELD}")
        appendLine("            return isCounted.compareAndSet(false, true)")
        appendLine("        }")
        appendLine()
        appendLine("        /**")
        appendLine("         * Whether the Actor, being removed, has to be taken away from the counts.")
        appendLine("         */")
        appendLine("        fun stop() = isCounted.compareAndSet(true, false) && scene == scenes?.${ScenesCodeGenerator.SCENE_CHANGES_FIELD}")
        appendLine()
        appendLine("        /**")
        appendLine("         * Counts the Actor among those of [type] ([by] 1), or no longer (-1), after [start] or [stop] said so.")
        appendLine("         */")
        appendLine("        fun $CHANGE_FUNCTION(type: Int, by: Int) {")
        appendLine("            counts?.fetchAndAddAt(type, by)")
        appendLine("        }")
        appendLine("    }")
    }

    /**
     * The constants naming the counts, for `GeneratedScenes`' companion.
     */
    fun constantsOf(countedTypes: List<String>) = countedTypes.mapIndexed { index, type -> "        const val ${constantOf(type)} = $index" }

    /**
     * The guard of a counted Actor.
     */
    fun StringBuilder.appendGuardField() {
        appendLine()
        appendLine("    private val $GUARD_FIELD = ${ScenesCodeGenerator.SCENES_NAME}.$GUARD_CLASS()")
    }

    /**
     * The lines of `onAdded` that start counting the Actor among each of [countedTypes] it belongs to: each only for the
     * Actors of its Actor type (and its descendants) in a family's base class, named [name].
     */
    fun StringBuilder.appendStart(name: String, countedTypes: List<String>, scope: BlockScope) {
        appendLine("        if ($GUARD_FIELD.start($SCENES_FIELD)) {")
        appendChanges(name, countedTypes, scope, by = 1)
        appendLine("        }")
    }

    /**
     * The line of `onRemoved` that stops counting the Actor, if a Block didn't already.
     */
    const val STOP_CALL = "$STOP_FUNCTION()"

    /**
     * The function that stops counting the Actor among each of [countedTypes] it belongs to, once.
     */
    fun StringBuilder.appendStopFunction(name: String, countedTypes: List<String>, scope: BlockScope) {
        appendLine()
        appendLine("    private fun $STOP_FUNCTION() {")
        appendLine("        if ($GUARD_FIELD.stop()) {")
        appendChanges(name, countedTypes, scope, by = -1)
        appendLine("        }")
        appendLine("    }")
    }

    private fun StringBuilder.appendChanges(name: String, countedTypes: List<String>, scope: BlockScope, by: Int) {
        countedTypes.forEach { type ->
            val call = "$GUARD_FIELD.$CHANGE_FUNCTION(${ScenesCodeGenerator.SCENES_NAME}.${constantOf(type)}, $by)"
            appendLine(if (type == name) "            $call" else "            if (this is ${scope.classOf(type)}) $call")
        }
    }
}
