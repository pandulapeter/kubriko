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
import com.pandulapeter.kubrikoCreator.actors.EventDefinition
import com.pandulapeter.kubrikoCreator.actors.EventType
import com.pandulapeter.kubrikoCreator.actors.OtherActor
import com.pandulapeter.kubrikoCreator.actors.StateNaming
import com.pandulapeter.kubrikoCreator.actors.codegen.BlockCodeGenerator.REMOVED_FIELD
import com.pandulapeter.kubrikoCreator.actors.codegen.BlockCodeGenerator.stringLiteral
import com.pandulapeter.kubrikoCreator.actors.customBlockCalls

/**
 * The states of an Actor type's family in its generated class: an `Int` field holding one of a constant per state, a
 * function switching it that runs the ended and started Events, and, for each kind of Event some of whose Events are
 * limited to a state, a function that runs them for the state the Actor is in, so whatever calls Events of one kind
 * still calls one function.
 *
 * A state carrying an Actor ([com.pandulapeter.kubrikoCreator.actors.CarriedActor]) keeps it in a field of its own while
 * the Actor is in it, null otherwise, and hands it to its Events as `other`. A switch to it without an Actor of its type,
 * or with a removed one, does nothing, and one to the state the Actor is in only changes what it carries. The update ends
 * it, back to the first state, once a Block removed what it carries.
 *
 * States whose started Events may switch again ([boundsStarts]) start at most [startLimit] times before the first of them is
 * done, and the update starts the one the Actor is in then, so states switching to each other neither hang the game nor
 * overflow its stack. The first Actor of the class that has a state wait logs the states that do so, once.
 *
 * @param states The states of the family, from its topmost type down, numbered in that order.
 * @param startingState The state the Actors of the class start in, or null for none.
 * @param otherStartingStates The family's final classes whose Actors start in another state, and that state.
 * @param functions The functions the class runs its Events in.
 * @param rules The rules deciding the state of the class's Actors ([RuleCode]), and of the family's other final classes.
 * @param otherRules The family's final classes whose rules differ from [rules], and theirs.
 * @param keepsStates Whether a rule keeps the Actor in its state for a minimum time ([RuleCode.keepsStates]).
 * @param readsTime Whether a Block reads the time in the state ([TimeInStateCode]), which keeping states counts too.
 */
internal class StateCode(
    val states: List<String>,
    private val startingState: String?,
    private val otherStartingStates: List<Pair<String, String>>,
    events: List<EventDefinition>,
    private val functions: List<EventFunctions.Function>,
    private val scope: BlockScope,
    private val rules: List<RuleCode.Rule> = emptyList(),
    private val otherRules: List<Pair<String, List<RuleCode.Rule>>> = emptyList(),
    val keepsStates: Boolean = false,
    readsTime: Boolean = false,
) {
    /**
     * Whether the update counts the time in the state ([TimeInStateCode]).
     */
    val countsTime: Boolean = keepsStates || readsTime

    /**
     * Whether rules decide the state, so a switch holds the state it switches to.
     */
    private val isDecided = rules.isNotEmpty() || otherRules.isNotEmpty()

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

    /**
     * The states carrying an Actor, with the class it is of.
     */
    private val carried = states.mapNotNull { state -> scope.carriedActors[state]?.let { state to scope.classOf(it.actorType) } }

    /**
     * Whether a state carries an Actor, so the switch takes one.
     */
    val carries: Boolean get() = carried.isNotEmpty()

    private val startedCalls = callsOf(events, EventType.STATE_STARTED)
    private val endedCalls = callsOf(events, EventType.STATE_ENDED)

    /**
     * The states whose start may switch again, so one may have to wait for the update, which then says so in the log.
     */
    private val switchingStates = startsThatMaySwitch(events).mapNotNull { it.trigger.state }.let { switching -> startedCalls.map { (state, _) -> state }.filter { it in switching } }

    /**
     * Whether a state may have to wait for the update to start.
     */
    val boundsStarts: Boolean = switchingStates.isNotEmpty()

    /**
     * Enough for a switch through every state, however many the family has.
     */
    private val startLimit = states.size.coerceAtLeast(MINIMUM_START_LIMIT)
    private val routineCalls = callsOf(events, EventType.STATE_ROUTINE)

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
        if (carries) {
            appendLine()
            appendLine("    /**")
            appendLine("     * The state the Actor starts in, and goes back to once a Block removes what its state carries.")
            appendLine("     */")
            appendStartingState("private val $FIRST_STATE_FIELD")
        }
        appendLine()
        appendLine("    /**")
        appendLine("     * The state the Actor is in, one of the `STATE_` constants; Switch to Blocks change it through `${StateNaming.SWITCH_FUNCTION}`,")
        appendLine("     * and other Actors' Blocks check it.")
        appendLine("     */")
        if (carries) {
            appendLine("    var ${StateNaming.CURRENT_STATE_FIELD} = $FIRST_STATE_FIELD")
        } else {
            appendStartingState("var ${StateNaming.CURRENT_STATE_FIELD}")
        }
        appendLine("        private set")
        if (endedCalls.isNotEmpty()) {
            appendLine("    private var $NEXT_STATE_FIELD = $NO_STATE")
            appendLine("    private var $IS_ENDING_FIELD = false")
            if (carries) appendLine("    private var $NEXT_CARRIED_FIELD: $ACTOR? = null")
        }
        if (boundsStarts) {
            appendLine()
            appendLine("    /**")
            appendLine("     * How many states started since the first of those switching to each other as they start, which is $startLimit at most, and")
            appendLine("     * whether the state the Actor is in waits for the next update to start.")
            appendLine("     */")
            appendLine("    private var $START_COUNT_FIELD = 0")
            appendLine("    private var $IS_START_WAITING_FIELD = false")
        }
        if (isDecided) with(RuleCode) { appendHolding(states, rules, otherRules, visibility) }
        if (countsTime) with(TimeInStateCode) { appendField() }
        if (routineCalls.isNotEmpty()) {
            appendLine()
            appendLine("    /**")
            appendLine("     * Where the routine of the state the Actor is in has got to, ${RoutineCode.ENDED} once it ended, and how many times it")
            appendLine("     * was started or stopped, which a run its own Blocks started again checks.")
            appendLine("     */")
            appendLine("    $visibility var ${RoutineCode.STEP_FIELD} = 0")
            appendLine("    $visibility var ${RoutineCode.RUN_FIELD} = 0")
        }
        if (keepsStates) with(RuleCode) { appendKeeping(visibility) }
        carried.forEach { (state, className) ->
            appendLine()
            appendLine("    /**")
            appendLine("     * The Actor $state carries while the Actor is in it, or null.")
            appendLine("     */")
            appendLine("    private var ${carriedFieldOf(state)}: $className? = null")
        }
    }

    private fun StringBuilder.appendStartingState(declaration: String) {
        val starting = startingState?.let(StateNaming::constantOf) ?: NO_STATE.toString()
        if (otherStartingStates.isEmpty()) {
            appendLine("    $declaration = $starting")
        } else {
            appendLine("    $declaration = when (this) {")
            otherStartingStates.forEach { (className, state) -> appendLine("        is $className -> ${StateNaming.constantOf(state)}") }
            appendLine("        else -> $starting")
            appendLine("    }")
        }
    }

    /**
     * The lines of the update ending the state the Actor is in once a Block removed the Actor it carries.
     */
    fun StringBuilder.appendCarriedChecks() {
        if (!carries) return
        carried.forEach { (state, _) -> appendLine("        ${carriedFieldOf(state)}.let { if (it != null && it.$REMOVED_FIELD) ${StateNaming.SWITCH_FUNCTION}($FIRST_STATE_FIELD) }") }
        appendLine(ActorClassCode.REMOVED_GUARD)
    }

    /**
     * The lines of the update starting the state the Actor is in, if it still waits for that.
     */
    fun StringBuilder.appendWaitingStart() {
        if (!boundsStarts) return
        appendLine("        if ($IS_START_WAITING_FIELD) $START_FUNCTION_CALL")
        appendLine(ActorClassCode.REMOVED_GUARD)
    }

    /**
     * The function switching the state, and those of [dispatches].
     */
    fun StringBuilder.appendFunctions(visibility: String) {
        appendLine()
        val byRule = if (isDecided) ", ${RuleCode.BY_RULE_PARAMETER}: Boolean = false" else ""
        appendLine("    $visibility fun ${StateNaming.SWITCH_FUNCTION}(state: Int${if (carries) ", carried: $ACTOR? = null" else ""}$byRule) {")
        if (endedCalls.isNotEmpty()) {
            // A switch in a state's ended Event picks the state that starts instead of starting it inside the ending one.
            appendLine("        if ($IS_ENDING_FIELD) {")
            appendLine("            $NEXT_STATE_FIELD = state")
            if (carries) appendLine("            $NEXT_CARRIED_FIELD = carried")
            if (isDecided) appendLine("            ${RuleCode.HOLD_LINE}")
            appendLine("            return")
            appendLine("        }")
        }
        if (carries) {
            // A rule hands the state back to the rules even when what it would carry is refused.
            if (isDecided) appendLine("        if (${RuleCode.BY_RULE_PARAMETER}) ${RuleCode.RELEASE_LINE}")
            appendLine("        if (!$CAN_CARRY_FUNCTION(state, carried)) return")
            if (isDecided) appendLine("        ${RuleCode.HOLD_LINE}")
            appendLine("        if (state == ${StateNaming.CURRENT_STATE_FIELD}) {")
            appendLine("            $CARRY_FUNCTION(state, carried)")
            appendLine("            return")
            appendLine("        }")
        } else {
            if (isDecided) appendLine("        ${RuleCode.HOLD_LINE}")
            appendLine("        if (state == ${StateNaming.CURRENT_STATE_FIELD}) return")
        }
        if (endedCalls.isEmpty()) {
            if (carries) appendLine("        $CARRY_FUNCTION(${StateNaming.CURRENT_STATE_FIELD}, null)")
            appendLine("        ${StateNaming.CURRENT_STATE_FIELD} = state")
            appendStateChanged()
            if (carries) appendLine("        $CARRY_FUNCTION(state, carried)")
        } else {
            appendEnding()
        }
        if (startedCalls.isNotEmpty()) appendLine("        if (!$REMOVED_FIELD) $START_FUNCTION_CALL")
        appendLine("    }")
        if (carries) appendCarryFunctions()
        if (startedCalls.isNotEmpty()) {
            appendLine()
            appendLine("    private fun $START_FUNCTION_CALL {")
            if (boundsStarts) {
                appendLine("        $IS_START_WAITING_FIELD = $START_COUNT_FIELD == $startLimit")
                appendLine("        if ($IS_START_WAITING_FIELD) {")
                appendWaitingLog()
                appendLine("            return")
                appendLine("        }")
                appendLine("        val _isFirst = $START_COUNT_FIELD++ == 0")
            }
            appendWhen(startedCalls, indent = "        ")
            if (boundsStarts) appendLine("        if (_isFirst) $START_COUNT_FIELD = 0")
            appendLine("    }")
        }
        with(ActorCreationCode) { appendStartFunction() }
        dispatches.values.forEach { appendDispatch(it) }
    }

    /**
     * The lines telling once, whatever the number of Actors and frames, that the class's states keep switching.
     */
    private fun StringBuilder.appendWaitingLog() {
        val message = "${scope.typeName} started $startLimit states one after the other, so it goes on in the next frame. The states that may switch as they start: ${switchingStates.joinToString()}."
        appendLine("            if (!$HAS_LOGGED_WAITING_FIELD) {")
        appendLine("                $HAS_LOGGED_WAITING_FIELD = true")
        appendLine("                Logger.log(message = ${stringLiteral(message)}, source = ${stringLiteral(scope.typeName)})")
        appendLine("                println(${stringLiteral("[${scope.typeName}] $message")})")
        appendLine("            }")
    }

    /**
     * The lines of the switch running the ended Events of the state being left, which may pick another state to start.
     */
    private fun StringBuilder.appendEnding() {
        appendLine("        $NEXT_STATE_FIELD = state")
        if (carries) appendLine("        $NEXT_CARRIED_FIELD = carried")
        appendLine("        $IS_ENDING_FIELD = true")
        appendWhen(endedCalls, indent = "        ")
        appendLine("        $IS_ENDING_FIELD = false")
        if (!carries) {
            // Switching back to the state being left keeps it, so it doesn't start again.
            appendLine("        if ($NEXT_STATE_FIELD == ${StateNaming.CURRENT_STATE_FIELD}) return")
            appendLine("        ${StateNaming.CURRENT_STATE_FIELD} = $NEXT_STATE_FIELD")
            appendStateChanged()
            return
        }
        // A state the ended Event picked without an Actor it can carry leaves the one switched to first.
        appendLine("        if (!$CAN_CARRY_FUNCTION($NEXT_STATE_FIELD, $NEXT_CARRIED_FIELD)) {")
        appendLine("            $NEXT_STATE_FIELD = state")
        appendLine("            $NEXT_CARRIED_FIELD = carried")
        if (isDecided) appendLine("            ${RuleCode.HOLD_LINE}")
        appendLine("        }")
        appendLine("        val _carried = $NEXT_CARRIED_FIELD")
        appendLine("        $NEXT_CARRIED_FIELD = null")
        // Switching back to the state being left keeps it, so it doesn't start again.
        appendLine("        if ($NEXT_STATE_FIELD == ${StateNaming.CURRENT_STATE_FIELD}) {")
        appendLine("            $CARRY_FUNCTION(${StateNaming.CURRENT_STATE_FIELD}, _carried)")
        appendLine("            return")
        appendLine("        }")
        appendLine("        $CARRY_FUNCTION(${StateNaming.CURRENT_STATE_FIELD}, null)")
        appendLine("        ${StateNaming.CURRENT_STATE_FIELD} = $NEXT_STATE_FIELD")
        appendStateChanged()
        appendLine("        $CARRY_FUNCTION(${StateNaming.CURRENT_STATE_FIELD}, _carried)")
    }

    private fun StringBuilder.appendStateChanged() {
        if (isDecided) appendLine("        ${RuleCode.STATE_LEFT_LINE}")
        if (countsTime) appendLine("        ${TimeInStateCode.RESET_LINE}")
        if (keepsStates) RuleCode.STATE_CHANGED_LINES.forEach { appendLine("        $it") }
        if (routineCalls.isNotEmpty()) RoutineCode.RESTART_LINES.forEach { appendLine("        $it") }
    }

    /**
     * The lines of the update running the routine of the state the Actor is in, if one has a routine, after the Events
     * whose Blocks may have removed the Actor if it [isAfterEvents].
     */
    fun StringBuilder.appendRoutines(isAfterEvents: Boolean) {
        if (routineCalls.isEmpty()) return
        if (isAfterEvents) appendLine(ActorClassCode.REMOVED_GUARD)
        appendWhen(routineCalls, indent = "        ")
    }

    /**
     * The lines of the update calling the rules through [call], once any minimum time a rule keeps the state for passed.
     */
    fun decideLinesOf(call: String): List<String> = if (keepsStates) RuleCode.keptCallLinesOf(call) else listOf(call)

    private fun StringBuilder.appendCarryFunctions() {
        appendLine()
        appendLine("    private fun $CAN_CARRY_FUNCTION(state: Int, carried: $ACTOR?) = when (state) {")
        carried.forEach { (state, className) -> appendLine("        ${StateNaming.constantOf(state)} -> carried is $className && !carried.$REMOVED_FIELD") }
        appendLine("        else -> true")
        appendLine("    }")
        appendLine()
        appendLine("    private fun $CARRY_FUNCTION(state: Int, carried: $ACTOR?) {")
        appendLine("        when (state) {")
        carried.forEach { (state, className) -> appendLine("            ${StateNaming.constantOf(state)} -> ${carriedFieldOf(state)} = carried as? $className") }
        appendLine("        }")
        appendLine("    }")
    }

    /**
     * How the class runs [function] of [state], handing it the Actor the state carries while it has one that isn't
     * removed; an ended or removed Event ([runsAsItGoes]) runs with it anyway, since it runs as the state or the Actor goes.
     */
    private fun callOf(state: String, function: EventFunctions.Function, runsAsItGoes: Boolean = false) = when {
        !function.carriesOther -> function.call
        runsAsItGoes -> "${carriedFieldOf(state)}?.let { ${OtherActor.NAME} -> ${function.call} }"
        else -> "${carriedFieldOf(state)}?.takeIf { !it.$REMOVED_FIELD }?.let { ${OtherActor.NAME} -> ${function.call} }"
    }

    private fun StringBuilder.appendDispatch(dispatch: Dispatch) {
        appendLine()
        appendLine("    private fun ${EventFunctions.dispatcherOf(dispatch.unlimited).signature} {")
        if (dispatch.hasUnlimited) {
            appendLine("        ${dispatch.unlimited.call}")
            if (!dispatch.isRemoval) appendLine(ActorClassCode.REMOVED_GUARD)
        }
        appendWhen(dispatch.branches.map { (state, function) -> state to callOf(state, function, runsAsItGoes = dispatch.isRemoval) }, indent = "        ")
        appendLine("    }")
    }

    private fun StringBuilder.appendWhen(calls: List<Pair<String, String>>, indent: String) {
        appendLine("${indent}when (${StateNaming.CURRENT_STATE_FIELD}) {")
        calls.forEach { (state, call) -> appendLine("$indent    ${StateNaming.constantOf(state)} -> $call") }
        appendLine("$indent}")
    }

    /**
     * The constants naming the states, and whether an Actor has logged that a state waits, for the class's companion object.
     */
    fun StringBuilder.appendCompanionMembers() {
        states.forEachIndexed { index, state -> appendLine("        const val ${StateNaming.constantOf(state)} = $index") }
        if (boundsStarts) appendLine("        private var $HAS_LOGGED_WAITING_FIELD = false")
    }

    private fun callsOf(events: List<EventDefinition>, type: EventType) = states.mapNotNull { state ->
        events.firstOrNull { it.type == type && it.trigger.state == state }?.let { EventFunctions.of(it, scope) }?.takeIf { it in functions }?.let { state to callOf(state, it, runsAsItGoes = type == EventType.STATE_ENDED) }
    }

    companion object {

        /**
         * The code of [block], which hands a state carrying an Actor the other one, where there may be one of its type, and
         * tells the switch whether a rule switches ([byRule]).
         */
        fun switchOf(block: BlockDefinition.SwitchState, scope: BlockScope, byRule: Boolean = false): BlockCode {
            if (block.state !in scope.stateNames) return BlockCode(listOf("// Choose one of this Actor type's states for this Block."))
            val carried = scope.carriedActors[block.state]
            if (!switches(block, scope)) return BlockCode(listOf("// Switching to ${block.state} hands it another Actor, of ${carried?.actorType}, and there is none here."))
            val arguments = listOfNotNull(StateNaming.constantOf(block.state), OtherActor.NAME.takeIf { carried != null }, "${RuleCode.BY_RULE_PARAMETER} = true".takeIf { byRule })
            return BlockCode(listOf("${StateNaming.SWITCH_FUNCTION}(${arguments.joinToString()})"))
        }

        /**
         * Whether [block] switches, rather than becoming a comment: it names a state of the family, and one carrying an
         * Actor where there may be one of its type.
         */
        fun switches(block: BlockDefinition.SwitchState, scope: BlockScope): Boolean =
            block.state in scope.stateNames && scope.carriedActors[block.state]?.let { scope.canOtherBe(it.actorType) } != false

        /**
         * Whether a started Event among [events] may switch the state again ([startsThatMaySwitch]), so the update has to be
         * there to start a state that waits.
         */
        fun boundsStarts(events: List<EventDefinition>): Boolean = startsThatMaySwitch(events).isNotEmpty()

        /**
         * The started Events among [events], all those of a family, with a Block that may switch the state again as it runs,
         * itself or through what it runs.
         *
         * Only the family's own Blocks and Kotlin Blocks reach its switch, which isn't public, so whatever a custom Event or
         * a custom Block runs elsewhere, hand-written functions included, switches only through another of [events].
         */
        private fun startsThatMaySwitch(events: List<EventDefinition>): List<EventDefinition> {
            // The rules of a Decide the state Event run in the update alone, never while a state starts.
            val isSwitchReachable = events.any { event -> event.type != EventType.DECIDE_STATE && event.blocks.any(::mayCallSwitch) }
            return if (!isSwitchReachable) emptyList() else events.filter { event ->
                event.type == EventType.STATE_STARTED && event.blocks.any { mayCallSwitch(it) || it is BlockDefinition.SendEvent || it.customBlockCalls.isNotEmpty() }
            }
        }

        private fun mayCallSwitch(block: BlockDefinition) = block is BlockDefinition.SwitchState || block is BlockDefinition.Kotlin

        /**
         * More states than are likely to start one after the other on purpose, and few enough for any stack.
         */
        private const val MINIMUM_START_LIMIT = 32
        private const val START_COUNT_FIELD = "_startCount"
        private const val IS_START_WAITING_FIELD = "_isStartWaiting"
        private const val HAS_LOGGED_WAITING_FIELD = "_hasLoggedWaiting"
        private const val NO_STATE = -1
        private const val START_FUNCTION_CALL = "_startState()"
        private const val NEXT_STATE_FIELD = "_nextState"
        private const val IS_ENDING_FIELD = "_isEndingState"
        private const val NEXT_CARRIED_FIELD = "_nextCarried"
        private const val FIRST_STATE_FIELD = "_firstState"
        private const val CAN_CARRY_FUNCTION = "_canCarry"
        private const val CARRY_FUNCTION = "_carry"
        private const val ACTOR = "Actor"

        private fun carriedFieldOf(state: String) = "_carried" + state.replaceFirstChar { it.uppercase() }
    }
}
