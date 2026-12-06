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
import com.pandulapeter.kubrikoCreator.actors.EventType
import com.pandulapeter.kubrikoCreator.actors.StateNaming
import com.pandulapeter.kubrikoCreator.actors.codegen.BlockCodeGenerator.REMOVED_FIELD

/**
 * The states of an Actor type's family in its generated class: an `Int` field holding one of a constant per state, a
 * function switching it that runs the ended and started Events, and, for each kind of Event some of whose Events are
 * limited to a state, a function that runs them for the state the Actor is in, so whatever calls Events of one kind
 * still calls one function.
 *
 * @param states The states of the family, from its topmost type down, numbered in that order.
 * @param startingState The state the Actors of the class start in, or null for none.
 * @param otherStartingStates The family's final classes whose Actors start in another state, and that state.
 * @param functions The functions the class runs its Events in.
 */
internal class StateCode(
    val states: List<String>,
    private val startingState: String?,
    private val otherStartingStates: List<Pair<String, String>>,
    events: List<EventDefinition>,
    private val functions: List<EventFunctions.Function>,
    private val scope: BlockScope,
) {
    /**
     * A function running the Events of one kind: [unlimited], if the class has it, then the one limited to the state the
     * Actor is in, each of [branches] by its state, and the removed check between the two unless [isRemoval].
     */
    class Dispatch(
        val unlimited: EventFunctions.Function,
        val hasUnlimited: Boolean,
        val branches: List<Pair<String, EventFunctions.Function>>,
        val isRemoval: Boolean,
    )

    private val startedCalls = callsOf(events, EventType.STATE_STARTED)
    private val endedCalls = callsOf(events, EventType.STATE_ENDED)

    /**
     * The functions of the kinds of Events with any limited to a state the class has a function for, by the function the
     * Events of that kind run in otherwise.
     */
    val dispatches: Map<EventFunctions.Function, Dispatch> = events
        .filter { it.type.canBeLimitedToState && it.trigger.state in states }
        .groupBy { EventFunctions.unlimitedOf(it, scope) }
        .mapNotNull { (unlimited, limited) ->
            val branches = states.mapNotNull { state ->
                limited.firstOrNull { it.trigger.state == state }?.let { EventFunctions.of(it, scope) }?.takeIf { it in functions }?.let { state to it }
            }
            if (unlimited == null || branches.isEmpty()) null else unlimited to Dispatch(unlimited, unlimited in functions, branches, limited.first().type == EventType.REMOVED_FROM_SCENE)
        }
        .toMap()

    /**
     * The call that runs the first of [events] (all of one kind) the class has a function for, in the state the Actor is in.
     */
    fun callOf(events: List<EventDefinition>): String? {
        events.firstNotNullOfOrNull { event -> EventFunctions.unlimitedOf(event, scope)?.let(dispatches::get) }?.let { return EventFunctions.dispatcherOf(it.unlimited).call }
        return events.firstNotNullOfOrNull { event -> EventFunctions.of(event, scope)?.takeIf { it in functions && event.trigger.state == null }?.call }
    }

    /**
     * The call starting the state the Actor is in, run once it is added, or null if no state has a started Event.
     */
    val startCall: String? get() = if (startedCalls.isEmpty()) null else START_FUNCTION_CALL

    fun StringBuilder.appendField(visibility: String) {
        appendLine()
        appendLine("    /**")
        appendLine("     * The state the Actor is in, one of the `STATE_` constants; Switch to Blocks change it through `${StateNaming.SWITCH_FUNCTION}`.")
        appendLine("     */")
        val starting = startingState?.let(StateNaming::constantOf) ?: NO_STATE.toString()
        if (otherStartingStates.isEmpty()) {
            appendLine("    $visibility var ${StateNaming.CURRENT_STATE_FIELD} = $starting")
        } else {
            appendLine("    $visibility var ${StateNaming.CURRENT_STATE_FIELD} = when (this) {")
            otherStartingStates.forEach { (className, state) -> appendLine("        is $className -> ${StateNaming.constantOf(state)}") }
            appendLine("        else -> $starting")
            appendLine("    }")
        }
        if (visibility != "private") appendLine("        private set")
        if (endedCalls.isNotEmpty()) {
            appendLine("    private var $NEXT_STATE_FIELD = $NO_STATE")
            appendLine("    private var $IS_ENDING_FIELD = false")
        }
    }

    /**
     * The function switching the state, and those of [dispatches].
     */
    fun StringBuilder.appendFunctions(visibility: String) {
        appendLine()
        appendLine("    $visibility fun ${StateNaming.SWITCH_FUNCTION}(state: Int) {")
        if (endedCalls.isNotEmpty()) {
            // A switch in a state's ended Event picks the state that starts instead of starting it inside the ending one.
            appendLine("        if ($IS_ENDING_FIELD) {")
            appendLine("            $NEXT_STATE_FIELD = state")
            appendLine("            return")
            appendLine("        }")
        }
        appendLine("        if (state == ${StateNaming.CURRENT_STATE_FIELD}) return")
        if (endedCalls.isEmpty()) {
            appendLine("        ${StateNaming.CURRENT_STATE_FIELD} = state")
        } else {
            appendLine("        $NEXT_STATE_FIELD = state")
            appendLine("        $IS_ENDING_FIELD = true")
            appendWhen(endedCalls, indent = "        ")
            appendLine("        $IS_ENDING_FIELD = false")
            // Switching back to the state being left keeps it, so it doesn't start again.
            appendLine("        if ($NEXT_STATE_FIELD == ${StateNaming.CURRENT_STATE_FIELD}) return")
            appendLine("        ${StateNaming.CURRENT_STATE_FIELD} = $NEXT_STATE_FIELD")
        }
        if (startedCalls.isNotEmpty()) appendLine("        if (!$REMOVED_FIELD) $START_FUNCTION_CALL")
        appendLine("    }")
        if (startedCalls.isNotEmpty()) {
            appendLine()
            appendLine("    private fun $START_FUNCTION_CALL {")
            appendWhen(startedCalls, indent = "        ")
            appendLine("    }")
        }
        dispatches.values.forEach { appendDispatch(it) }
    }

    private fun StringBuilder.appendDispatch(dispatch: Dispatch) {
        appendLine()
        appendLine("    private fun ${EventFunctions.dispatcherOf(dispatch.unlimited).signature} {")
        if (dispatch.hasUnlimited) {
            appendLine("        ${dispatch.unlimited.call}")
            if (!dispatch.isRemoval) appendLine(ActorClassCode.REMOVED_GUARD)
        }
        appendWhen(dispatch.branches.map { (state, function) -> state to function.call }, indent = "        ")
        appendLine("    }")
    }

    private fun StringBuilder.appendWhen(calls: List<Pair<String, String>>, indent: String) {
        appendLine("${indent}when (${StateNaming.CURRENT_STATE_FIELD}) {")
        calls.forEach { (state, call) -> appendLine("$indent    ${StateNaming.constantOf(state)} -> $call") }
        appendLine("$indent}")
    }

    /**
     * The constants naming the states, for the class's companion object.
     */
    fun StringBuilder.appendConstants() = states.forEachIndexed { index, state -> appendLine("        const val ${StateNaming.constantOf(state)} = $index") }

    private fun callsOf(events: List<EventDefinition>, type: EventType) = states.mapNotNull { state ->
        events.firstOrNull { it.type == type && it.trigger.state == state }?.let { EventFunctions.of(it, scope) }?.takeIf { it in functions }?.let { state to it.call }
    }

    private companion object {
        const val NO_STATE = -1
        const val START_FUNCTION_CALL = "_startState()"
        const val NEXT_STATE_FIELD = "_nextState"
        const val IS_ENDING_FIELD = "_isEndingState"
    }
}
