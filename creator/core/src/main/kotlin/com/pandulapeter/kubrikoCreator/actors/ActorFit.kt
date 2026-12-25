/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.actors

/**
 * Whether an Actor is of a class a hand-written function takes.
 */
internal enum class ActorFit {
    ALWAYS,

    /**
     * Only the running game knows, so the call checks it.
     */
    SOMETIMES,
    NEVER,
}

/**
 * Whether [actor] is a [kotlinType] in the Blocks [this] scope is about: one of the Traits every generated Actor has, or a
 * generated class.
 */
internal fun BlockScope.fitOf(actor: ActorValue, kotlinType: String): ActorFit {
    val actorType = when (actor) {
        ActorValue.THIS -> if (kind == BlockTypeKind.ACTOR) typeName else return ActorFit.NEVER
        ActorValue.OTHER -> (otherActor ?: return ActorFit.NEVER).actorType
    }
    val ancestors = actorType?.let { family?.ancestorsOf(it) }.orEmpty()
    return when {
        kotlinType == KotlinWord.ACTOR_CLASS || (actorType != null && kotlinType in KotlinWord.actorTraits) -> ActorFit.ALWAYS
        kotlinType in KotlinWord.actorTraits -> ActorFit.SOMETIMES
        actorType != null && (kotlinType == classOf(actorType) || ancestors.any { kotlinType == classOf(it) }) -> ActorFit.ALWAYS
        else -> {
            val named = family?.let { KotlinWord.actorTypeOfClass(kotlinType, it) }
            if (named != null && (actorType == null || named == actorType || family.ancestorsOf(named).contains(actorType))) ActorFit.SOMETIMES else ActorFit.NEVER
        }
    }
}

/**
 * The Actors a call in the Blocks [this] scope is about can give the parameter called [parameter] of [word].
 */
public fun BlockScope.actorsFor(word: KotlinWord, parameter: String): List<ActorValue> {
    val kotlinType = word.parameters.firstOrNull { it.definition.name == parameter }?.kotlinType ?: return emptyList()
    return listOf(ActorValue.OTHER, ActorValue.THIS).filter { fitOf(it, kotlinType) != ActorFit.NEVER }
}

/**
 * The Actor a call giving [arguments] gives each parameter of [word] that takes one, by its name, or null for one that none
 * here, or not the one it names, can be. One the call leaves out gets the other Actor first, and one no other parameter
 * gets if it can; those with a default of the function's own aren't here.
 */
public fun BlockScope.actorsGivenTo(word: KotlinWord, arguments: List<BlockArgument>): Map<String, ActorValue?> {
    val named = arguments.filterIsInstance<BlockArgument.Actor>().associate { it.parameter to it.value }
    val given = LinkedHashMap<String, ActorValue?>()
    word.parameters.filter { it.definition is PropertyDefinition.Actor && (!it.hasDefault || it.definition.name in named) }.forEach { parameter ->
        val name = parameter.definition.name
        val actors = actorsFor(word, name)
        given[name] = if (name in named) named[name].takeIf { it in actors } else actors.firstOrNull { it !in named.values && it !in given.values } ?: actors.firstOrNull()
    }
    return given
}

/**
 * Whether every hand-written function [block] calls gets the Actors it takes here.
 */
public fun BlockScope.hasActorsFor(block: BlockDefinition): Boolean = actorsGivenBy(block).none { it == null }

/**
 * Whether [block] gives the other Actor here to a hand-written function, told to or not, or to a custom Block that needs one.
 */
public fun BlockScope.givesOther(block: BlockDefinition): Boolean = ActorValue.OTHER in actorsGivenBy(block)

private fun BlockScope.actorsGivenBy(block: BlockDefinition): List<ActorValue?> =
    block.customBlockCalls.flatMap { call ->
        val called = customBlockCalledBy(call)
        val given = called?.word?.let { actorsGivenTo(it, call.arguments).values }.orEmpty()
        if (called?.otherActorType == null) given else given + ActorValue.OTHER.takeIf { hasOtherFor(called) }
    }
