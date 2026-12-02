/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.commands.customEvents

import com.pandulapeter.kubrikoCreator.actors.ActorTypeDefinition
import com.pandulapeter.kubrikoCreator.actors.ActorTypeFamily
import com.pandulapeter.kubrikoCreator.actors.BlockDefinition
import com.pandulapeter.kubrikoCreator.actors.BlockScope
import com.pandulapeter.kubrikoCreator.actors.BlockTypeKind
import com.pandulapeter.kubrikoCreator.actors.CustomEventDefinition
import com.pandulapeter.kubrikoCreator.actors.CustomEvents
import com.pandulapeter.kubrikoCreator.actors.EventDefinition
import com.pandulapeter.kubrikoCreator.actors.EventReceivers
import com.pandulapeter.kubrikoCreator.actors.EventType
import com.pandulapeter.kubrikoCreator.actors.PlacementProblem
import com.pandulapeter.kubrikoCreator.actors.PropertyDefinition
import com.pandulapeter.kubrikoCreator.actors.PropertyKind
import com.pandulapeter.kubrikoCreator.actors.customBlockCalls
import com.pandulapeter.kubrikoCreator.actors.receives
import com.pandulapeter.kubrikoCreator.commands.CommandContext
import com.pandulapeter.kubrikoCreator.commands.CommandProblem
import com.pandulapeter.kubrikoCreator.commands.LookupProblem
import com.pandulapeter.kubrikoCreator.commands.Rejection
import com.pandulapeter.kubrikoCreator.commands.SimilarNames
import com.pandulapeter.kubrikoCreator.commands.actorTypes.requireBlockTypes
import com.pandulapeter.kubrikoCreator.commands.actorTypes.requireType
import com.pandulapeter.kubrikoCreator.commands.actorTypes.scopeOf
import com.pandulapeter.kubrikoCreator.commands.actorTypes.serialName
import com.pandulapeter.kubrikoCreator.commands.actorTypes.validateParameters

/**
 * The project's custom Event called [name], which the command has validated to exist.
 */
internal fun CommandContext.requireCustomEvent(name: String) = checkNotNull(blockTypes?.customEvent(name))

/**
 * Why there is no custom Event called [name] to change.
 */
internal fun CommandContext.validateCustomEvent(name: String): Rejection? = when (val blockTypes = blockTypes) {
    null -> Rejection(CommandProblem.NO_ACTOR_TYPES)
    else -> if (blockTypes.customEvent(name) != null) null else unknownCustomEvent(name, blockTypes.customEvents.value.map { it.name })
}

private fun unknownCustomEvent(name: String, names: Collection<String>) =
    SimilarNames.rejection(LookupProblem.CUSTOM_EVENT_UNKNOWN, LookupProblem.CUSTOM_EVENT_UNKNOWN_SIMILAR, name, names, name)

/**
 * Why the custom Event [customEvent] has no parameter called [parameter] to change.
 */
internal fun CommandContext.validateCustomEventParameter(customEvent: String, parameter: String): Rejection? = validateCustomEvent(customEvent) ?: run {
    val names = requireCustomEvent(customEvent).parameters.map { it.name }
    if (parameter in names) {
        null
    } else {
        SimilarNames.rejection(LookupProblem.CUSTOM_EVENT_PARAMETER_UNKNOWN, LookupProblem.CUSTOM_EVENT_PARAMETER_UNKNOWN_SIMILAR, parameter, names, customEvent, parameter)
    }
}

/**
 * The types with an Event receiving the custom Event [name].
 */
internal fun CommandContext.receiversOf(name: String) = requireBlockTypes.types.value.filter { type -> type.events.any { it.receives(name) } }

/**
 * Why [parameters] can't be those of [event]: the kinds and names a custom Block's take, starting values that exist, and,
 * for each type receiving it, no Property of its family and no local value of the Events receiving it of one of their
 * names.
 */
internal fun CommandContext.validateCustomEventParameters(event: String?, parameters: List<PropertyDefinition>): Rejection? {
    val types = requireBlockTypes.types.value
    val neutral = BlockScope(typeName = event.orEmpty(), actorTypeNames = types.filterIsInstance<ActorTypeDefinition>().map { it.name }, sceneNames = scenes.names(), audioFiles = audioFiles())
    validateParameters(parameters, neutral)?.let { return it }
    val receivers = event?.let(::receiversOf).orEmpty()
    val family = ActorTypeFamily(types.filterIsInstance<ActorTypeDefinition>())
    receivers.forEach { receiver ->
        validateParameters(parameters, scopeOf(receiver))?.let { return it }
        val members = if (receiver is ActorTypeDefinition) family.familyOf(family.rootOf(receiver.name)) else listOf(receiver.name)
        parameters.forEach { parameter ->
            members.firstOrNull { member -> requireType(member).properties.any { it.name.equals(parameter.name, ignoreCase = true) } }
                ?.let { return Rejection(CommandProblem.PARAMETER_IS_PROPERTY, it, parameter.name) }
            if (receiver.events.any { it.receives(checkNotNull(event)) && it.locals.any { local -> local.name.equals(parameter.name, ignoreCase = true) } }) {
                return Rejection(CommandProblem.CUSTOM_EVENT_PARAMETER_IS_LOCAL, receiver.name, parameter.name)
            }
        }
    }
    return null
}

/**
 * Why the type [typeName] (in the family it belongs to) can't have a Property called [propertyName]: it, or one of its
 * family, receives a custom Event with a parameter of that name, which would hide it.
 */
internal fun CommandContext.validatePropertyAgainstCustomEvents(typeName: String, propertyName: String): Rejection? {
    val definition = requireType(typeName)
    val family = ActorTypeFamily(requireBlockTypes.actorTypes.value)
    val members = if (definition is ActorTypeDefinition) family.familyOf(family.rootOf(typeName)) else listOf(typeName)
    val customEvents = requireBlockTypes.customEvents.value.associateBy { it.name }
    return members.firstOrNull { member ->
        requireType(member).events.any { event ->
            event.type.isCustomEvent && customEvents[event.customEvent]?.parameters?.any { it.name.equals(propertyName, ignoreCase = true) } == true
        }
    }?.let { Rejection(CommandProblem.PROPERTY_IS_CUSTOM_EVENT_PARAMETER, it, propertyName) }
}

/**
 * Why [event] can't receive what it does in the type [scope] is about: a custom Event that doesn't exist, or whose
 * parameters a Property of the type's family would clash with.
 */
internal fun validateReceivingEvent(event: EventDefinition, scope: BlockScope): Rejection? {
    if (!event.type.isCustomEvent) return Rejection(PlacementProblem.CUSTOM_EVENT_NOT_ALLOWED).takeIf { event.customEvent != null }
    val name = event.customEvent ?: return null
    val received = scope.customEvents[name] ?: return unknownCustomEvent(name, scope.customEvents.keys)
    return received.parameters.firstNotNullOfOrNull { parameter ->
        when {
            scope.properties.any { it.name.equals(parameter.name, ignoreCase = true) } -> Rejection(CommandProblem.PARAMETER_IS_PROPERTY, scope.typeName, parameter.name)
            event.locals.any { it.name.equals(parameter.name, ignoreCase = true) } -> Rejection(CommandProblem.CUSTOM_EVENT_PARAMETER_IS_LOCAL, scope.typeName, parameter.name)
            else -> null
        }
    }
}

/**
 * Why [block] can't send what it does from an Event of [eventType] whose Blocks run in [scope] (the Event's own,
 * [BlockScope.forEvent]): a custom Event that doesn't exist, receivers the Event has none of, an Actor type where it
 * sends to none, arguments its parameters don't take, or a loop.
 */
internal fun validateSend(block: BlockDefinition.SendEvent, eventType: EventType, scope: BlockScope): Rejection? {
    if (block.actorType != null && block.to != EventReceivers.ACTORS_OF_TYPE) return Rejection(PlacementProblem.SEND_ACTOR_TYPE_NOT_ALLOWED)
    if (block.event.isEmpty()) return null
    val event = scope.customEvents[block.event] ?: return unknownCustomEvent(block.event, scope.customEvents.keys)
    return when {
        event.hasSender && scope.kind != BlockTypeKind.ACTOR -> Rejection(PlacementProblem.SEND_WITH_SENDER_FROM_MANAGER, event.name)
        block.to == EventReceivers.THIS && scope.kind != BlockTypeKind.ACTOR -> Rejection(PlacementProblem.SEND_TO_THIS_FROM_MANAGER)
        block.to == EventReceivers.OTHER && scope.otherActor == null -> Rejection(PlacementProblem.SEND_TO_OTHER_NOT_ALLOWED)
        else -> validateArguments(block, event) ?: Rejection(CommandProblem.CUSTOM_EVENT_LOOP, event.name).takeIf {
            !CustomEvents.isSentNextFrame(eventType, scope.kind) && scope.wouldLoop(setOf(event.name))
        }
    }
}

/**
 * Why calling the custom Block [called] (of the type [scope] is about) from these Blocks would make a custom Event lead back
 * to itself, through what it sends.
 */
internal fun validateCallAgainstLoops(block: BlockDefinition, scope: BlockScope): Rejection? {
    val graph = scope.customEventGraph ?: return null
    val calls = scope.customBlockCalls ?: return null
    return block.customBlockCalls.firstNotNullOfOrNull { call ->
        val key = calls.calledBy(scope.typeName, call) ?: return@firstNotNullOfOrNull null
        graph.sendsOf(key).firstOrNull { scope.wouldLoop(setOf(it)) }?.let { Rejection(CommandProblem.CUSTOM_EVENT_LOOP, it) }
    }
}

/**
 * Why [block], in an Event of [eventType] whose Blocks run in [scope], would send a custom Event at once off the game's
 * frame: through a custom Block it calls from an Actor's added Event (whose own Sends wait for the next frame), or from a
 * custom Block such an Event runs, which can't wait, since it is one function for every caller.
 */
internal fun validateSendsOffTheFrame(block: BlockDefinition, eventType: EventType, scope: BlockScope): Rejection? {
    val graph = scope.customEventGraph ?: return null
    val sent = when {
        CustomEvents.isSentNextFrame(eventType, scope.kind) -> if (block is BlockDefinition.SendEvent) return null else graph.sendsOf(scope.typeName, listOf(block))
        scope.customBlock?.let(graph::isRunOffTheFrame) == true -> graph.sendsOf(scope.typeName, listOf(block))
        else -> return null
    }
    return sent.minOrNull()?.let { Rejection(CommandProblem.CUSTOM_EVENT_SENT_OFF_THE_FRAME, it) }
}

private fun validateArguments(block: BlockDefinition.SendEvent, event: CustomEventDefinition): Rejection? {
    block.arguments.forEachIndexed { index, argument ->
        val parameter = event.parameters.firstOrNull { it.name == argument.parameter } ?: return SimilarNames.rejection(
            LookupProblem.CUSTOM_EVENT_PARAMETER_UNKNOWN,
            LookupProblem.CUSTOM_EVENT_PARAMETER_UNKNOWN_SIMILAR,
            argument.parameter,
            event.parameters.map { it.name },
            event.name,
            argument.parameter,
        )
        if (PropertyKind.of(parameter) != argument.kind) return Rejection(CommandProblem.ARGUMENT_OF_OTHER_KIND, parameter.name, event.name, PropertyKind.of(parameter).serialName)
        if (block.arguments.take(index).any { it.parameter == argument.parameter }) return Rejection(CommandProblem.ARGUMENT_REPEATED, argument.parameter)
    }
    return null
}
