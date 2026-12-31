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

import com.pandulapeter.kubrikoCreator.actors.ActorNames
import com.pandulapeter.kubrikoCreator.actors.BlockDefinition
import com.pandulapeter.kubrikoCreator.actors.BlockScope
import com.pandulapeter.kubrikoCreator.actors.BlockTypeKind
import com.pandulapeter.kubrikoCreator.actors.EventDefinition
import com.pandulapeter.kubrikoCreator.actors.OtherActor
import com.pandulapeter.kubrikoCreator.actors.PropertyKind
import com.pandulapeter.kubrikoCreator.actors.PropertyReference
import com.pandulapeter.kubrikoCreator.actors.TextValue
import com.pandulapeter.kubrikoCreator.actors.WhichActors
import com.pandulapeter.kubrikoCreator.actors.amongActorsOf
import com.pandulapeter.kubrikoCreator.actors.codegen.BlockCodeGenerator.BOUNCE_OFF_FUNCTION
import com.pandulapeter.kubrikoCreator.actors.codegen.BlockCodeGenerator.REMOVED_FIELD

/**
 * The code of the Blocks that reach the other Actor ([OtherActor]), which is `other` everywhere: a parameter of the Event's
 * function, or of the section running for it.
 */
internal object OtherActorCode {
    const val OTHER = OtherActor.NAME
    private const val EVERY_FUNCTION = "withEvery"
    private const val NEAREST_FUNCTION = "withNearest"
    private const val RANDOM_FUNCTION = "withRandom"
    private const val NAMED_FUNCTION = "withNamed"
    private const val MARK_REMOVED_FUNCTION = "markRemoved"
    private const val EVENT_OTHER = "_eventOther"

    /**
     * The other Actor among a call's arguments, never part of the name of the function called.
     */
    private val OTHER_ARGUMENT = Regex("(?<=[(, ])$OTHER(?=[,)])")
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
        return when {
            scope.isOtherAlways(actorType) -> property
            reference.kind.isList -> "(if (${checkOf(actorType, scope)}) $property else null).orEmpty()"
            else -> "(if (${checkOf(actorType, scope)}) $property else ${defaultOf(reference.kind)})"
        }
    }

    private fun checkOf(actorType: String, scope: BlockScope) = "$OTHER is ${scope.classOf(actorType)}"

    private fun defaultOf(kind: PropertyKind) = when (kind) {
        PropertyKind.NUMBER -> "0f"
        PropertyKind.TOGGLE -> "false"
        PropertyKind.COLOR -> "Color.White"
        PropertyKind.KEY -> "Key.Unknown"
        PropertyKind.TEXT, PropertyKind.ACTOR_TYPE, PropertyKind.SOUND, PropertyKind.MUSIC, PropertyKind.SCENE -> "\"\""
        PropertyKind.NUMBER_LIST, PropertyKind.TEXT_LIST, PropertyKind.ACTOR, PropertyKind.PLACE -> throw IllegalArgumentException("$kind has no default.")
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
     * An Actor also receives the custom Events it sends to everyone, and has nowhere to go towards itself.
     */
    fun moveTowardsOther(block: BlockDefinition.MoveTowardsOther, scope: BlockScope) = BlockCode(
        lines = listOf(
            (if (scope.otherActor?.actorType == null) "if ($OTHER is ${ActorTypeValueCode.POSITIONABLE} && $OTHER !== this) " else "") +
                "velocity = ($OTHER.body.position - body.position).normalized() * ${NumberValueCode.float(block.speed, scope)}",
        ),
        needs = setOf(BlockNeed.MOVEMENT),
        imports = setOf(BlockCodeGenerator.NORMALIZED_IMPORT, BlockCodeGenerator.SCENE_OFFSET_IMPORT),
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
            WhichActors.NAMED -> NAMED_FUNCTION
        }
        val from = if (scope.kind == BlockTypeKind.ACTOR) "this" else "null"
        val actorClass = scope.classOf(block.actorType)
        val named = if (block.which == WhichActors.NAMED) ", ${TextAndToggleValueCode.text(block.name ?: TextValue.Fixed(""), scope)}" else ""
        return BlockCode(
            lines = listOfNotNull(
                "@Suppress(\"NAME_SHADOWING\")".takeIf { scope.otherActor != null },
                "$REGISTRY.$function<$actorClass>(${CastCode.actorsOf(block.actorType, scope)}, $from, { ${StartsCode.isIdle("it")} }$named) { $OTHER ->",
            ),
            needs = setOf(CastCode.needOf(block.actorType, scope)),
        )
    }

    /**
     * How the code in [scope] runs its parent's Event: a With Actors section, whose own Actor hides the Event's, hands it the
     * Event's by the name [appendEventOther] gives it.
     */
    fun parentEventCallOf(scope: BlockScope): String? = if (scope.isAmongActors) scope.parentEventCall?.replace(OTHER_ARGUMENT, EVENT_OTHER) else scope.parentEventCall

    /**
     * The line naming the other Actor of [events], which run in one function in [scope], for the Blocks of their With Actors
     * sections that run the parent's Event, if there are any: never in a routine, which replaces its parent's.
     */
    fun StringBuilder.appendEventOther(events: List<EventDefinition>, scope: BlockScope) {
        if (scope.parentEventCall?.contains(OTHER_ARGUMENT) != true) return
        val isHidden = events.filterNot { it.type.isRoutine }.any { event -> event.blocks.zip(amongActorsOf(event.blocks)).any { (block, isAmongActors) -> isAmongActors && block == BlockDefinition.RunParentEvent } }
        if (isHidden) appendLine("        val $EVENT_OTHER = $OTHER")
    }

    /**
     * The registry's functions running those sections, and marking any Actor of [actorTypeNames] as removed. The sections
     * tell the Actors of a type by its class rather than its name, which the registry no longer has once the type is
     * converted to code, its own sections included.
     */
    fun StringBuilder.appendSections(actorTypeNames: List<String>, baseClassNames: Set<String>) {
        appendLine()
        appendLine("    /**")
        appendLine("     * Runs [action] for each of [actors] other than [from] that is a [T] no Block has removed by then.")
        appendLine("     */")
        appendLine("    inline fun <reified T : Actor> $EVERY_FUNCTION(actors: List<Actor>, from: Any?, isRemoved: (T) -> Boolean, action: (other: T) -> Unit) {")
        appendLine("        for (index in actors.indices) {")
        appendLine("            val actor = actors[index]")
        appendLine("            if (actor !== from && actor is T && !isRemoved(actor)) action(actor)")
        appendLine("        }")
        appendLine("    }")
        appendLine()
        appendLine("    /**")
        appendLine("     * Runs [action] for the one of the Actors [$EVERY_FUNCTION] runs for that is nearest to [from], if there is any.")
        appendLine("     */")
        appendLine("    inline fun <reified T : Actor> $NEAREST_FUNCTION(actors: List<Actor>, from: ${ActorTypeValueCode.POSITIONABLE}, isRemoved: (T) -> Boolean, action: (other: T) -> Unit) {")
        appendLine("        var nearest: T? = null")
        appendLine("        var nearestDistanceSquared = Float.MAX_VALUE")
        appendLine("        $EVERY_FUNCTION<T>(actors, from, isRemoved) { actor ->")
        appendLine("            if (actor is ${ActorTypeValueCode.POSITIONABLE}) {")
        appendLine("                val offset = actor.body.position - from.body.position")
        appendLine("                val distanceSquared = offset.x.raw * offset.x.raw + offset.y.raw * offset.y.raw")
        appendLine("                if (distanceSquared < nearestDistanceSquared) {")
        appendLine("                    nearest = actor")
        appendLine("                    nearestDistanceSquared = distanceSquared")
        appendLine("                }")
        appendLine("            }")
        appendLine("        }")
        appendLine("        nearest?.let(action)")
        appendLine("    }")
        appendLine()
        appendLine("    /**")
        appendLine("     * Runs [action] for one of the Actors [$EVERY_FUNCTION] runs for, picked at random, if there is any.")
        appendLine("     */")
        appendLine("    inline fun <reified T : Actor> $RANDOM_FUNCTION(actors: List<Actor>, from: Actor?, isRemoved: (T) -> Boolean, action: (other: T) -> Unit) {")
        appendLine("        var picked: T? = null")
        appendLine("        var count = 0")
        appendLine("        $EVERY_FUNCTION<T>(actors, from, isRemoved) { actor -> if (${NumberValueCode.RANDOM}.nextInt(++count) == 0) picked = actor }")
        appendLine("        picked?.let(action)")
        appendLine("    }")
        appendLine()
        appendLine("    /**")
        appendLine("     * Runs [action] for those of the Actors [$EVERY_FUNCTION] runs for whose name is [name]; an empty one is nobody's.")
        appendLine("     */")
        appendLine("    inline fun <reified T : Actor> $NAMED_FUNCTION(actors: List<Actor>, from: Actor?, isRemoved: (T) -> Boolean, name: String, action: (other: T) -> Unit) {")
        appendLine("        if (name.isNotEmpty()) $EVERY_FUNCTION<T>(actors, from, isRemoved) { actor -> if ((actor as? ${NamedActorCode.INTERFACE})?.${ActorNames.PROPERTY} == name) action(actor) }")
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
