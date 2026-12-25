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

import com.pandulapeter.kubrikoCreator.actors.ActorTypeValue
import com.pandulapeter.kubrikoCreator.actors.BlockScope
import com.pandulapeter.kubrikoCreator.actors.BlockTypeNaming
import com.pandulapeter.kubrikoCreator.actors.CastMemberDefinition
import com.pandulapeter.kubrikoCreator.actors.codegen.BlockCodeGenerator.REMOVED_FIELD
import com.pandulapeter.kubrikoCreator.actors.codegen.BlockCodeGenerator.stringLiteral
import com.pandulapeter.kubrikoCreator.actors.propertyReference

/**
 * What the Blocks taking an [ActorTypeValue] need when it reads a Property, whose type is known only while the game
 * runs: the registry of Actor types looks the type up by its name, with a `when` over every name, which allocates
 * nothing.
 */
internal object ActorTypeValueCode {
    private const val METADATA_FUNCTION = "metadataOf"
    const val NEAREST_FUNCTION = "nearestActiveOf"
    private const val DISTANCE_FUNCTION = "distanceToNearestOf"

    /**
     * The Kotlin expression of the name of the type [value] reads from its Property, or null if that Property doesn't
     * exist (renamed, deleted, or not chosen yet).
     */
    fun nameExpression(value: ActorTypeValue.Property, scope: BlockScope) =
        value.propertyReference?.takeIf { scope.hasProperty(it) }?.let { BlockCodeGenerator.propertyExpression(it, scope) }

    /**
     * The metadata of the Actor type named by [name] (a Kotlin expression), or null for a name no type has.
     */
    fun metadataCall(name: String) = "${ActorTypeCodeGenerator.REGISTRY_NAME}.$METADATA_FUNCTION($name)"

    /**
     * The nearest Actor to [from] (a Kotlin expression) other than it, of the type named by [name] (one) or a type
     * inheriting from it, that no Block has removed, or null if there is none.
     */
    fun nearestCall(name: String, from: String) = "${ActorTypeCodeGenerator.REGISTRY_NAME}.$NEAREST_FUNCTION($ACTORS_OF_TYPE_FUNCTION($name), $name, $from)"

    /**
     * The distance from [from] to the Actor [nearestCall] finds, or `Float.MAX_VALUE` if there is none.
     */
    fun distanceCall(name: String, from: String) = "${ActorTypeCodeGenerator.REGISTRY_NAME}.$DISTANCE_FUNCTION($ACTORS_OF_TYPE_FUNCTION($name), $name, $from)"

    /**
     * What the lookups by name need: the Actor's function narrowing the Scene's Actors to a type's, and what it reads.
     */
    val needs = setOf(BlockNeed.ACTORS_OF_TYPE, BlockNeed.ACTOR_LISTS, BlockNeed.ACTOR_MANAGER)

    private const val ACTORS_OF_TYPE_FUNCTION = "_actorsOfType"

    /**
     * The Actor's function giving the Actors of the type, or the member of the cast, called by a name [scope] knows through their lists, so
     * that the registry's lookups look through those alone while taking a list of Actors, as every released registry's
     * do, so one changed by hand still compiles. A name the class doesn't know, such as a type added after it was converted to code, gives every Actor
     * of the Scene, which the registry still tells apart by their classes.
     */
    fun StringBuilder.appendActorsOfType(scope: BlockScope, visibility: String) {
        appendLine()
        appendLine("    $visibility fun $ACTORS_OF_TYPE_FUNCTION(name: String): List<com.pandulapeter.kubriko.actor.Actor> = when (name) {")
        (scope.actorTypeNames + scope.cast.keys).sorted().forEach { name -> appendLine("        ${stringLiteral(name)} -> ${CastCode.actorsOf(name, scope)}") }
        appendLine("        else -> actorManager.allActors.value")
        appendLine("    }")
    }

    /**
     * The registry's lookups over [actorTypeNames], whose types in [baseClassNames] have children, so their Actors
     * are instances of a base class. A type that is only a parent is among them: a value may have named it before it was. The
     * name of a member of the [cast] stands for its type, those of [createdMembers] having metadata of their own.
     */
    fun StringBuilder.appendLookups(actorTypeNames: List<String>, baseClassNames: Set<String>, cast: Collection<CastMemberDefinition>, createdMembers: Set<String>) {
        val names = actorTypeNames.sorted()
        appendLine()
        appendLine("    /**")
        appendLine("     * The Scene metadata of the Actor type called [name], or null if there is none, for the Blocks adding an Actor of a")
        appendLine("     * type an Actor type reference Property names.")
        appendLine("     */")
        appendLine("    fun $METADATA_FUNCTION(name: String): EditableMetadata<*>? = when (name) {")
        names.forEach { appendLine("        ${stringLiteral(it)} -> $it.metadata") }
        createdMembers.sorted().forEach { appendLine("        ${stringLiteral(it)} -> ${CastCode.metadataOf(it)}") }
        appendLine("        else -> null")
        appendLine("    }")
        appendLine()
        appendLine("    /**")
        appendLine("     * The nearest of [actors] to [from], other than it, of the Actor type called [name] or one inheriting from it, that no")
        appendLine("     * Block has removed, or null if there is none, for the Blocks moving towards a type an Actor type reference")
        appendLine("     * Property names.")
        appendLine("     */")
        appendLine("    fun $NEAREST_FUNCTION(actors: List<Actor>, name: String, from: $POSITIONABLE): $POSITIONABLE? {")
        appendNearestSearch(keepsActor = true, notFound = "null")
        appendLine("        return nearest")
        appendLine("    }")
        appendLine()
        appendLine("    /**")
        appendLine("     * The distance from [from] to the Actor [$NEAREST_FUNCTION] finds, between their positions, or Float.MAX_VALUE if there")
        appendLine("     * is none, for the conditions measuring it.")
        appendLine("     */")
        appendLine("    fun $DISTANCE_FUNCTION(actors: List<Actor>, name: String, from: $POSITIONABLE): Float {")
        appendNearestSearch(keepsActor = false, notFound = "Float.MAX_VALUE")
        appendLine("        return if (nearestDistanceSquared == Float.MAX_VALUE) Float.MAX_VALUE else kotlin.math.sqrt(nearestDistanceSquared)")
        appendLine("    }")
        appendLine()
        appendLine("    private fun typeIndexOf(name: String): Int = when (name) {")
        names.forEachIndexed { index, name -> appendLine("        ${stringLiteral(name)} -> $index") }
        cast.sortedBy { it.name }.forEach { appendLine("        ${stringLiteral(it.name)} -> ${names.indexOf(it.actorType)}") }
        appendLine("        else -> -1")
        appendLine("    }")
        appendLine()
        appendLine("    private fun isActiveOf(actor: Actor, type: Int): Boolean = when (type) {")
        names.forEachIndexed { index, name ->
            val actorClass = if (name in baseClassNames) name + BlockTypeNaming.BASE_SUFFIX else name
            appendLine("        $index -> actor is $actorClass && !actor.$REMOVED_FIELD")
        }
        appendLine("        else -> false")
        appendLine("    }")
    }

    /**
     * The search both lookups of the nearest Actor share, leaving its squared distance in `nearestDistanceSquared`, and the
     * Actor in `nearest` when [keepsActor]; it returns [notFound] for a name no type has. The name is matched once, rather
     * than for every candidate.
     */
    private fun StringBuilder.appendNearestSearch(keepsActor: Boolean, notFound: String) {
        appendLine("        val type = typeIndexOf(name)")
        appendLine("        if (type < 0) return $notFound")
        if (keepsActor) appendLine("        var nearest: $POSITIONABLE? = null")
        appendLine("        var nearestDistanceSquared = Float.MAX_VALUE")
        appendLine("        for (index in actors.indices) {")
        appendLine("            val candidate = actors[index]")
        appendLine("            if (candidate === from || candidate !is $POSITIONABLE || !isActiveOf(candidate, type)) continue")
        appendLine("            val offset = candidate.body.position - from.body.position")
        appendLine("            val distanceSquared = offset.x.raw * offset.x.raw + offset.y.raw * offset.y.raw")
        appendLine("            if (distanceSquared < nearestDistanceSquared) {")
        if (keepsActor) appendLine("                nearest = candidate")
        appendLine("                nearestDistanceSquared = distanceSquared")
        appendLine("            }")
        appendLine("        }")
    }

    /**
     * Named in full, since an Actor type may be called like it and its name isn't reserved.
     */
    const val POSITIONABLE = "com.pandulapeter.kubriko.actor.traits.Positionable"
}
