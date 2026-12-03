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

import com.pandulapeter.kubrikoCreator.actors.BlockDefinition
import com.pandulapeter.kubrikoCreator.actors.BlockScope
import com.pandulapeter.kubrikoCreator.actors.BlockTypeKind
import com.pandulapeter.kubrikoCreator.actors.OtherActor
import com.pandulapeter.kubrikoCreator.actors.PropertyKind
import com.pandulapeter.kubrikoCreator.actors.PropertyReference
import com.pandulapeter.kubrikoCreator.actors.WhichActors
import com.pandulapeter.kubrikoCreator.actors.codegen.BlockCodeGenerator.BOUNCE_OFF_FUNCTION
import com.pandulapeter.kubrikoCreator.actors.codegen.BlockCodeGenerator.REMOVED_FIELD
import com.pandulapeter.kubrikoCreator.actors.codegen.BlockCodeGenerator.stringLiteral

/**
 * The code of the Blocks that reach the other Actor ([OtherActor]), which is `other` everywhere: a parameter of the Event's
 * function, or of the section running for it.
 */
internal object OtherActorCode {
    const val OTHER = "other"
    private const val EVERY_FUNCTION = "withEvery"
    private const val NEAREST_FUNCTION = "withNearest"
    private const val RANDOM_FUNCTION = "withRandom"
    private const val MARK_REMOVED_FUNCTION = "markRemoved"
    private const val REGISTRY = ActorTypeCodeGenerator.REGISTRY_NAME

    /**
     * Where what an Event's Blocks do with the other Actor's Properties happens: only while [check] holds (always, if it is
     * null), in [scope], which knows the other Actor is of the types checked.
     */
    class Narrowed(val check: String?, val scope: BlockScope) {

        fun condition(expression: String) = if (check == null || expression == "false") expression else "$check && $expression"
    }

    /**
     * What the other Actor has to be for [references] to be its Properties, or null if it can't be all of it at once.
     */
    fun narrowed(references: List<PropertyReference>, scope: BlockScope): Narrowed? {
        val checks = ArrayList<String>()
        val narrowed = references.mapNotNull { reference -> reference.manager?.takeIf { it in scope.actorTypeNames && !scope.isOwn(it) } }.fold(scope) { current, actorType ->
            when {
                current.isOtherAlways(actorType) -> current
                !current.canOtherBe(actorType) -> return null
                else -> {
                    checks += checkOf(actorType, scope)
                    current.copy(otherActor = OtherActor(actorType))
                }
            }
        }
        return Narrowed(checks.joinToString(" && ").ifEmpty { null }, narrowed)
    }

    /**
     * The other Actor's Property [reference] as one operand: its kind's default while the other Actor isn't of its type.
     */
    fun propertyExpression(reference: PropertyReference, scope: BlockScope): String {
        val actorType = checkNotNull(reference.manager)
        val property = "$OTHER.${reference.name}"
        return if (scope.isOtherAlways(actorType)) property else "(if (${checkOf(actorType, scope)}) $property else ${defaultOf(reference.kind)})"
    }

    private fun checkOf(actorType: String, scope: BlockScope) = "$OTHER is ${scope.classOf(actorType)}"

    private fun defaultOf(kind: PropertyKind) = when (kind) {
        PropertyKind.NUMBER -> "0f"
        PropertyKind.TOGGLE -> "false"
        PropertyKind.COLOR -> "Color.White"
        PropertyKind.KEY -> "Key.Unknown"
        PropertyKind.TEXT, PropertyKind.ACTOR_TYPE, PropertyKind.SOUND, PropertyKind.MUSIC, PropertyKind.SCENE -> "\"\""
    }

    /**
     * Any Actor may have sent a custom Event, and only the registry knows the classes whose Actors it can mark as removed.
     */
    fun removeOther(scope: BlockScope) = BlockCode(
        lines = listOf(
            if (scope.otherActor?.actorType == null) "$REGISTRY.$MARK_REMOVED_FUNCTION($OTHER)" else "$OTHER.$REMOVED_FIELD = true",
            "actorManager.remove($OTHER)",
        ),
        needs = setOf(BlockNeed.ACTOR_MANAGER),
    )

    fun bounceOffOther(scope: BlockScope) = BlockCode(
        lines = listOf((if (scope.otherActor?.actorType == null) "if ($OTHER is $VISIBLE) " else "") + "$BOUNCE_OFF_FUNCTION($OTHER)"),
        needs = setOf(BlockNeed.MOVEMENT, BlockNeed.BOUNCE_OFF),
    )

    /**
     * The start of the section of [block], an inline call that allocates nothing, or one that never runs while the Block's
     * type isn't chosen. A section inside another, or in an Event with another Actor, has an `other` hiding the outer one.
     */
    fun withActors(block: BlockDefinition.WithActors, scope: BlockScope): BlockCode {
        if (!scope.runsFor(block)) return BlockCode(listOf("if (false) { // Choose an Actor type for this Block."))
        val function = when (block.which) {
            WhichActors.EVERY -> EVERY_FUNCTION
            WhichActors.NEAREST -> NEAREST_FUNCTION
            WhichActors.RANDOM -> RANDOM_FUNCTION
        }
        val from = if (scope.kind == BlockTypeKind.ACTOR) "this" else "null"
        return BlockCode(
            lines = listOfNotNull(
                "@Suppress(\"NAME_SHADOWING\")".takeIf { scope.otherActor != null },
                "$REGISTRY.$function<${scope.classOf(block.actorType)}>(actorManager.allActors.value, ${stringLiteral(block.actorType)}, $from) { $OTHER ->",
            ),
            needs = setOf(BlockNeed.ACTOR_MANAGER),
        )
    }

    /**
     * The registry's functions running those sections, and marking any Actor of [actorTypeNames] as removed. They are public,
     * as is what they call, since an inline function of the public registry calls nothing less.
     */
    fun StringBuilder.appendSections(actorTypeNames: List<String>, baseClassNames: Set<String>) {
        appendLine()
        appendLine("    /**")
        appendLine("     * Runs [action] for each of [actors] other than [from] of the Actor type called [name], or one inheriting from it, whose")
        appendLine("     * class is [T], that no Block has removed by then.")
        appendLine("     */")
        appendLine("    inline fun <reified T : Actor> $EVERY_FUNCTION(actors: List<Actor>, name: String, from: Actor?, action: (other: T) -> Unit) {")
        appendLine("        val type = typeIndexOf(name)")
        appendLine("        for (index in actors.indices) {")
        appendLine("            val actor = actors[index]")
        appendLine("            if (actor !== from && actor is T && isActiveOf(actor, type)) action(actor)")
        appendLine("        }")
        appendLine("    }")
        appendLine()
        appendLine("    /**")
        appendLine("     * Runs [action] for the one of the Actors [$EVERY_FUNCTION] runs for that is nearest to [from], if there is any.")
        appendLine("     */")
        appendLine("    inline fun <reified T : Actor> $NEAREST_FUNCTION(actors: List<Actor>, name: String, from: ${ActorTypeValueCode.POSITIONABLE}, action: (other: T) -> Unit) {")
        appendLine("        val nearest = ${ActorTypeValueCode.NEAREST_FUNCTION}(actors, name, from)")
        appendLine("        if (nearest is T) action(nearest)")
        appendLine("    }")
        appendLine()
        appendLine("    /**")
        appendLine("     * Runs [action] for one of the Actors [$EVERY_FUNCTION] runs for, picked at random, if there is any.")
        appendLine("     */")
        appendLine("    inline fun <reified T : Actor> $RANDOM_FUNCTION(actors: List<Actor>, name: String, from: Actor?, action: (other: T) -> Unit) {")
        appendLine("        val actor = randomActiveOf(actors, name, from)")
        appendLine("        if (actor is T) action(actor)")
        appendLine("    }")
        appendLine()
        appendLine("    fun randomActiveOf(actors: List<Actor>, name: String, from: Actor?): Actor? {")
        appendLine("        val type = typeIndexOf(name)")
        appendLine("        var count = 0")
        appendLine("        for (index in actors.indices) if (actors[index] !== from && isActiveOf(actors[index], type)) count++")
        appendLine("        if (count == 0) return null")
        appendLine("        var skipped = ${NumberValueCode.RANDOM}.nextInt(count)")
        appendLine("        for (index in actors.indices) if (actors[index] !== from && isActiveOf(actors[index], type) && skipped-- == 0) return actors[index]")
        appendLine("        return null")
        appendLine("    }")
        appendLine()
        appendLine("    /**")
        appendLine("     * Marks [actor] as removed, for the Blocks removing the sender of a custom Event, which any Actor may be.")
        appendLine("     */")
        appendLine("    fun $MARK_REMOVED_FUNCTION(actor: Actor) {")
        if (actorTypeNames.isNotEmpty()) {
            appendLine("        when (actor) {")
            actorTypeNames.sorted().forEach { name -> appendLine("            is ${if (name in baseClassNames) ActorFamilyCodeGenerator.baseNameOf(name) else name} -> actor.$REMOVED_FIELD = true") }
            appendLine("        }")
        }
        appendLine("    }")
    }

    /**
     * Named in full, so that the Actor types' files need no import for it.
     */
    private const val VISIBLE = "com.pandulapeter.kubriko.actor.traits.Visible"
}
