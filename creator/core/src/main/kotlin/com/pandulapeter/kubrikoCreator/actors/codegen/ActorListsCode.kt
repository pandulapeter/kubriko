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

import com.pandulapeter.kubrikoCreator.actors.BlockTypeNaming

/**
 * The registry's list of each Actor type's Actors, which the Blocks finding Actors of a type go through rather than every
 * Actor of the Scene. A list is built only once something asks for it after the Scene's Actors changed, which is when the
 * engine builds a new list of its own, so a frame adding or removing no Actor allocates nothing. It is handed over in one
 * read of a field, since an Actor's added Event runs its Blocks on Kubriko's own thread.
 */
internal object ActorListsCode {
    /**
     * The registry's function giving the Actors of [actorType] (or of a type inheriting from it) among [actors], the Scene's.
     */
    fun callOf(actorType: String, actors: String) = "${ActorTypeCodeGenerator.REGISTRY_NAME}.${functionOf(actorType)}($actors)"

    private fun functionOf(actorType: String) = "actorsOf$actorType"

    /**
     * The function giving the Actors of the type at an index of [actorTypeNames], sorted, as the lookups by name number them.
     */
    const val BY_INDEX_FUNCTION = "_actorsAt"

    /**
     * The fields and functions keeping the lists of [actorTypeNames], of whose classes those in [baseClassNames] are
     * their base classes, since they have children.
     */
    fun StringBuilder.appendLists(actorTypeNames: List<String>, baseClassNames: Set<String>) {
        val names = actorTypeNames.sorted()
        names.forEach { name ->
            val actorClass = if (name in baseClassNames) name + BlockTypeNaming.BASE_SUFFIX else name
            val field = "_${functionOf(name)}"
            appendLine()
            appendLine("    /**")
            appendLine("     * The Scene's Actors when they were last looked through for [$actorClass] Actors, and those.")
            appendLine("     */")
            appendLine("    @kotlin.concurrent.Volatile")
            appendLine("    private var $field = kotlin.Pair<List<Actor>?, List<$actorClass>>(null, emptyList())")
            appendLine()
            appendLine("    /**")
            appendLine("     * The [$actorClass] Actors among [actors], looked through again only once they changed.")
            appendLine("     */")
            appendLine("    fun ${functionOf(name)}(actors: List<Actor>): List<$actorClass> {")
            appendLine("        val kept = $field")
            appendLine("        if (kept.first === actors) return kept.second")
            appendLine("        val found = kotlin.collections.ArrayList<$actorClass>()")
            appendLine("        for (index in actors.indices) {")
            appendLine("            val actor = actors[index]")
            appendLine("            if (actor is $actorClass) found.add(actor)")
            appendLine("        }")
            appendLine("        $field = kotlin.Pair(actors, found)")
            appendLine("        return found")
            appendLine("    }")
        }
        appendLine()
        appendLine("    /**")
        appendLine("     * The Actors among [actors] of the type at [type] among the Actor types' names in order, or none for -1.")
        appendLine("     */")
        appendLine("    private fun $BY_INDEX_FUNCTION(actors: List<Actor>, type: Int): List<Actor> = when (type) {")
        names.forEachIndexed { index, name -> appendLine("        $index -> ${functionOf(name)}(actors)") }
        appendLine("        else -> emptyList()")
        appendLine("    }")
    }
}
