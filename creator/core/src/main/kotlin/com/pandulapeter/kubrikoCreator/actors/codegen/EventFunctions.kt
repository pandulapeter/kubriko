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

import com.pandulapeter.kubrikoCreator.actors.BeatNaming
import com.pandulapeter.kubrikoCreator.actors.BlockDefinition
import com.pandulapeter.kubrikoCreator.actors.BlockNesting
import com.pandulapeter.kubrikoCreator.actors.BlockScope
import com.pandulapeter.kubrikoCreator.actors.BlockTypeKind
import com.pandulapeter.kubrikoCreator.actors.Conversations
import com.pandulapeter.kubrikoCreator.actors.CustomBlockResult
import com.pandulapeter.kubrikoCreator.actors.EventDefinition
import com.pandulapeter.kubrikoCreator.actors.EventType
import com.pandulapeter.kubrikoCreator.actors.KeyChoice
import com.pandulapeter.kubrikoCreator.actors.OtherActor
import com.pandulapeter.kubrikoCreator.actors.PropertyDefinition
import com.pandulapeter.kubrikoCreator.actors.PropertyKind
import com.pandulapeter.kubrikoCreator.actors.RoutineNaming
import com.pandulapeter.kubrikoCreator.actors.RuleGroupNaming
import com.pandulapeter.kubrikoCreator.actors.StateNaming
import com.pandulapeter.kubrikoCreator.actors.TimerNaming
import com.pandulapeter.kubrikoCreator.actors.changesOwnValue
import com.pandulapeter.kubrikoCreator.actors.codegen.BlockCodeGenerator.INDENT
import com.pandulapeter.kubrikoCreator.actors.codegen.BlockCodeGenerator.eventCode
import com.pandulapeter.kubrikoCreator.actors.codegen.CheckCadenceCode.appendAnswerFields
import com.pandulapeter.kubrikoCreator.actors.customBlocksTakingTime
import com.pandulapeter.kubrikoCreator.actors.scopesOf

/**
 * The functions the generated classes run their Events in: one per kind of Event (and key, other Actor type, or Timer),
 * which `onAdded`, `update`, `onKeyPressed`, `onKeyReleased`, `onCollisionDetected`, the removed field's setter, and a
 * Manager's `onInitialize` and `onUpdate` only
 * call, so those stay small however many Blocks the Events have. A standalone Actor type's and a Manager type's are
 * private, a family's are the hooks its Actor types override.
 *
 * Each takes what its caller has that an Event can use, so a Kotlin Block compiles the same wherever it is. A custom
 * Block's is the function its calls call, named after it and taking its parameters, so it is the one function a Manager
 * type's other types reach, and is public there. A custom Event's is the one `GeneratedScenes` delivers it through
 * ([CustomEventCode]), so it is public everywhere.
 */
internal object EventFunctions {

    /**
     * @param imports What the parameters of [signature] import, for every file that declares or overrides it.
     * @param result What a custom Block's function returns, which it ends with its default unless its last Block does.
     * @param carriesOther Whether it takes the Actor its state carries as `other`, which its caller has to give it.
     * @param customBlockTakingTime The custom Block that takes time whose steps it runs ([CustomBlockRoutineCode]), if it
     *   runs one's, which takes its parameters from fields rather than its call.
     */
    data class Function(
        val signature: String,
        val call: String,
        val imports: Set<String> = emptySet(),
        val isCustomBlock: Boolean = false,
        val result: CustomBlockResult? = null,
        val isCustomEvent: Boolean = false,
        val carriesOther: Boolean = false,
        val customBlockTakingTime: EventDefinition? = null,
    ) {
        /**
         * Whether code outside its class calls it, so it is public: a custom Event's, and a Manager type's custom Block's.
         */
        val isCalledFromOutside: Boolean get() = isCustomEvent || isCustomBlock
    }

    /**
     * What the functions only a Manager type's own class calls end in where it extends a hand-written one, whose functions may
     * be called like them.
     */
    const val BESIDE_PARENT_SUFFIX = "_"

    /**
     * The function [event] runs in, or null if its code isn't generated: an Event the kind of type doesn't have, or one
     * with an unknown key, other Actor type, or Timer. One limited to a state has a function of its own, which takes the
     * Actor the state carries, if it carries one, as one about the state does.
     *
     * @param scope The scope of the type, or of a family's topmost type, for the kind of type and the classes collision
     *   Events name.
     */
    fun of(event: EventDefinition, scope: BlockScope): Function? {
        val function = functionOf(event, scope)
            ?.let { function -> limitedState(event)?.let { function.limitedTo(it) } ?: function }
            ?.let { function -> scope.carriedBy(event)?.let { function.carrying(scope.classOf(it.actorType)) } ?: function }
        val isBesideParent = scope.kind == BlockTypeKind.MANAGER && scope.managerTypes.any { it.name == scope.typeName && it.kotlinParent != null }
        if (function == null || function.isCalledFromOutside || event.type.isCustomEvent || function.customBlockTakingTime != null || !isBesideParent) return function
        return function.copy(signature = function.signature.replaceFirst("(", "$BESIDE_PARENT_SUFFIX("), call = function.call.replaceFirst("(", "$BESIDE_PARENT_SUFFIX("))
    }

    /**
     * The state [event] runs only in, if it is limited to one, whose function is then one of its own, so that a child's
     * Event limited to another state never takes its place.
     */
    private fun limitedState(event: EventDefinition) = event.trigger.state?.takeIf { event.type.canBeLimitedToState && StateNaming.isValid(it) }

    private fun Function.limitedTo(state: String): Function {
        val suffix = StateNaming.whileSuffixOf(state)
        return copy(signature = signature.replaceFirst("(", "$suffix("), call = call.replaceFirst("(", "$suffix("))
    }

    private fun Function.carrying(otherClass: String) = copy(
        signature = withParameterAdded(signature, "${OtherActor.NAME}: $otherClass"),
        call = withParameterAdded(call, OtherActor.NAME),
        carriesOther = true,
    )

    /**
     * [this] custom Block's function taking the other Actor its calls hand on, before its parameters ([CustomBlockCallCode]).
     */
    private fun Function.givenOther(otherClass: String) = copy(
        signature = signature.replaceFirst("(", "(${OtherActor.NAME}: $otherClass" + if (signature.contains("()")) "" else ", "),
        call = call.replaceFirst("(", "(${OtherActor.NAME}" + if (call.contains("()")) "" else ", "),
    )

    private fun withParameterAdded(function: String, parameter: String): String {
        val end = function.indexOf(')')
        return function.substring(0, end) + (if (function[end - 1] == '(') parameter else ", $parameter") + function.substring(end)
    }

    /**
     * The function running [event] in whichever state the Actor is in ([dispatcherOf]): the one it would run in without
     * the state it is limited to.
     */
    fun unlimitedOf(event: EventDefinition, scope: BlockScope): Function? = if (limitedState(event) == null) of(event, scope) else of(event.copy(state = null), scope)

    /**
     * The function that runs [unlimited], then the function of each state's Events of its kind, for the state the Actor
     * is in, so that whatever calls the Events of one kind calls it alone.
     */
    fun dispatcherOf(unlimited: Function): Function = unlimited.copy(signature = "_${unlimited.signature}", call = "_${unlimited.call}")

    private fun functionOf(event: EventDefinition, scope: BlockScope): Function? = if (!GeneratedCode.hasCodeIn(event.type, scope.kind)) null else when (event.type) {
        EventType.ADDED_TO_SCENE -> Function("$ADDED($KUBRIKO_PARAMETER)", "$ADDED(kubriko)", setOf(KUBRIKO_IMPORT))
        EventType.GAME_STARTED -> Function("$GAME_STARTED($KUBRIKO_PARAMETER)", "$GAME_STARTED(kubriko)", setOf(KUBRIKO_IMPORT))
        EventType.EVERY_FRAME -> Function("$EVERY_FRAME($DELTA_TIME_PARAMETER)", "$EVERY_FRAME($DELTA_TIME)")
        EventType.EDGE_TOUCHED -> Function("$EDGE($DELTA_TIME_PARAMETER, $EDGE_PARAMETERS)", "$EDGE($DELTA_TIME, $EDGE_ARGUMENTS)")
        EventType.LEFT_SCENE -> Function("$LEFT_SCENE($DELTA_TIME_PARAMETER)", "$LEFT_SCENE($DELTA_TIME)")
        EventType.DECIDE_STATE -> when {
            event.trigger.group?.let(RuleGroupNaming::isValid) == false -> null
            scope.isInFamily -> RuleGroupCode.hookOf(event.trigger.group)
            else -> Function("$DECIDE_STATE()", "$DECIDE_STATE()")
        }
        EventType.REMOVED_FROM_SCENE -> Function("$REMOVED_FROM_SCENE()", "$REMOVED_FROM_SCENE()")
        EventType.KEY_PRESSED, EventType.KEY_RELEASED -> event.trigger.key?.takeIf { it.isKnown }?.let { Function("${key(event.type, it)}()", "${key(event.type, it)}()") }
        EventType.KEY_HELD -> event.trigger.key?.takeIf { it.isKnown }?.let { Function("${key(event.type, it)}($DELTA_TIME_PARAMETER)", "${key(event.type, it)}($DELTA_TIME)") }
        EventType.COLLISION -> event.trigger.otherActorType?.takeIf { it in scope.actorTypeNames }?.let { other ->
            Function("${collision(other)}(other: ${scope.classOf(other)})", "${collision(other)}(other)")
        }
        EventType.TIMER_FINISHED -> event.trigger.timer?.takeIf(TimerNaming::isValid)?.let { Function("${timer(it)}($DELTA_TIME_PARAMETER)", "${timer(it)}($DELTA_TIME)") }
        EventType.ACTOR_ADDED -> event.trigger.otherActorType?.takeIf { it in scope.actorTypeNames }?.let { Function("${actorAdded(it)}()", "${actorAdded(it)}()") }
        EventType.ACTOR_REMOVED -> event.trigger.otherActorType?.takeIf { it in scope.actorTypeNames }?.let { Function("${actorRemoved(it)}()", "${actorRemoved(it)}()") }
        EventType.CUSTOM_BLOCK -> event.trigger.customBlock?.takeIf { GeneratedCode.isCustomBlockGenerated(event, scope.kind, scope.actorTypeNames) && !event.kotlinBody }?.let { name ->
            if (name in scope.customBlocksTakingTime) customBlockSteps(name, event) else customBlock(name, event.parameters, event.result).let { function -> event.otherActorType?.let { function.givenOther(scope.classOf(it)) } ?: function }
        }
        EventType.STATE_STARTED -> event.trigger.state?.takeIf(StateNaming::isValid)?.let { Function("${StateNaming.startedHookOf(it)}()", "${StateNaming.startedHookOf(it)}()") }
        EventType.STATE_ENDED -> event.trigger.state?.takeIf(StateNaming::isValid)?.let { Function("${StateNaming.endedHookOf(it)}()", "${StateNaming.endedHookOf(it)}()") }
        EventType.STATE_ROUTINE -> event.trigger.state?.takeIf(StateNaming::isValid)?.let { Function("${StateNaming.routineOf(it)}($DELTA_TIME_PARAMETER)", "${StateNaming.routineOf(it)}($DELTA_TIME)") }
        EventType.ROUTINE -> event.trigger.routine?.takeIf(RoutineNaming::isValid)?.let { Function("${RoutineNaming.functionOf(it)}($DELTA_TIME_PARAMETER)", "${RoutineNaming.functionOf(it)}($DELTA_TIME)") }
        EventType.OFFER_INTERACTION, EventType.IN_REACH, EventType.OUT_OF_REACH, EventType.INTERACTED_WITH -> InteractionCode.functionOf(event.type, scope)
        EventType.CONVERSATION_STARTED, EventType.CONVERSATION_ENDED -> SpeakerCode.functionOf(event.type)
        EventType.CONVERSATION -> event.name?.takeIf { scope.typeName == Conversations.TYPE_NAME }?.let { Function("${ConversationsCode.functionOf(it)}($DELTA_TIME_PARAMETER)", "${ConversationsCode.functionOf(it)}($DELTA_TIME)") }
        EventType.BEAT -> event.trigger.beat?.takeIf(BeatNaming::isValid)?.let { Function("${StorylineCode.functionOf(it)}($DELTA_TIME_PARAMETER)", "${StorylineCode.functionOf(it)}($DELTA_TIME)") }
        EventType.CUSTOM_EVENT -> scope.kotlinEventOf(event)?.let { KotlinEventCode.functionOf(it, scope) } ?: scope.customEventOf(event)?.takeIf(GeneratedCode::isCustomEventGenerated)?.let(CustomEventCode::handlerOf)
    }

    private fun customBlock(name: String, parameters: List<PropertyDefinition>, result: CustomBlockResult?) = Function(
        signature = parameters.joinToString(prefix = "$name(", postfix = ")") { "${it.name}: ${PropertyKind.of(it).kotlinType}" } +
            (result?.let { ": ${it.kind.kotlinType}" } ?: ""),
        call = parameters.joinToString(prefix = "$name(", postfix = ")") { it.name },
        imports = CustomEventCode.importsOf(parameters),
        isCustomBlock = true,
        result = result,
    )

    /**
     * The function running the steps of the custom Block [name] that takes time, of which [event] is one, whose call
     * ([CustomBlockRoutineCode.appendMembers]) only starts it.
     */
    private fun customBlockSteps(name: String, event: EventDefinition) = customBlock(name, event.parameters, result = null).copy(
        signature = "${CustomBlockRoutineCode.functionOf(name)}($DELTA_TIME_PARAMETER)",
        call = "${CustomBlockRoutineCode.functionOf(name)}($DELTA_TIME)",
        isCustomBlock = false,
        customBlockTakingTime = event.copy(blocks = emptyList()),
    )

    /**
     * Writes [function] with [modifiers] (such as `private`), running the code of [events] in order, each in [scope] (only
     * the first of a state's routines, since a state has one, and a second would never run),
     * until one of them removes the Actor, and adds what its parameters and its Events' local values use to [imports]. A Run the parent's Event Block
     * among the rules of a family's group runs [parentRules] of its parent's ([RuleGroupCode]). Its rules check the minimum
     * time a rule keeps the state for where one of them does, or where one of the class's other rules does ([keepsStates]).
     */
    fun StringBuilder.appendFunction(
        modifiers: String,
        function: Function,
        events: List<EventDefinition>,
        scope: BlockScope,
        imports: MutableSet<String>,
        parentRules: Int = 0,
        keepsStates: Boolean = false,
    ) {
        val isSteps = function.customBlockTakingTime != null
        val firstRoutine = events.indexOfFirst { it.type.isRoutine }
        val generated = if (isSteps) events.take(1) else events.filterIndexed { index, event -> !event.type.isRoutine || index == firstRoutine }
        imports += function.imports + CustomEventCode.importsOf(generated.flatMap { it.locals })
        val checks = CheckCadenceCode.numbersIn(generated, scope)
        val keepStates = keepsStates || RuleCode.keepsStatesIn(generated, scope)
        val routinePrefix = "_" + function.signature.substringBefore('(').removePrefix("_")
        appendAnswerFields(checks.flatMap { it.values }, CheckCadenceCode.timedIn(generated, scope, checks), CheckCadenceCode.watchedAcrossScenesIn(generated, scope, checks))
        generated.filter { isSteps || it.type.isRoutine }.flatMap { event ->
            RoutineCode(event.blocks, event.type, scope.forEvent(event), routinePrefix).fields + RoutineLocalsCode.fieldsOf(routinePrefix, event)
        }.takeIf { it.isNotEmpty() }?.let { fields ->
            appendLine()
            fields.forEach { appendLine("    $it") }
        }
        WaitingForEventCode.fieldsOf(generated, scope).forEach { appendLine("    $it") }
        val steps = function.customBlockTakingTime
        appendLine()
        // Its Blocks may leave some of the parameters it reads out of its fields unread.
        if (steps?.parameters?.isNotEmpty() == true) appendLine("    @Suppress(\"UNUSED_VARIABLE\")")
        appendLine("    ${if (modifiers.isEmpty()) "" else "$modifiers "}fun ${function.signature} {")
        if (steps == null) {
            generated.flatMap { event -> changedParametersOf(event, scope) }.distinct().forEach { parameter ->
                appendLine("$INDENT$INDENT@Suppress(\"NAME_SHADOWING\")")
                appendLine("$INDENT${INDENT}var $parameter = $parameter")
            }
        }
        with(OtherActorCode) { appendEventOther(generated, scope) }
        generated.firstOrNull()?.takeIf { it.type == EventType.CONVERSATION }?.let { appendPartner(it, scope) }
        var firstRule = 0
        generated.forEachIndexed { index, event ->
            if (index > 0 && scope.kind == BlockTypeKind.ACTOR && !event.type.isCustomBlock && event.type != EventType.REMOVED_FROM_SCENE) appendLine(ActorClassCode.REMOVED_GUARD)
            val numbering = RuleCode.Numbering(firstRule, isGrouped = event.type == EventType.DECIDE_STATE && scope.isInFamily, parentRules)
            val eventScope = scope.forEvent(event)
            firstRule += RuleCode.positionsOf(event.blocks, eventScope.scopesOf(event.blocks), event.type, numbering, eventScope.parentEventCall).count
            val lines = codeOf(event, eventScope, checks[index], numbering, keepStates, routinePrefix, isRoutine = isSteps || event.type.isRoutine)
            val withParameters = if (steps == null) lines else CustomBlockRoutineCode.withParameters(checkNotNull(steps.name), steps.parameters, changedParametersOf(event, scope).toSet(), lines)
            withParameters.forEach { appendLine(INDENT.repeat(2) + it) }
        }
        function.result?.takeUnless { result -> generated.lastOrNull()?.let { endsWithResult(it, result) } == true }?.let { result ->
            appendLine("$INDENT${INDENT}return ${CustomBlockCallCode.defaultOf(result)}")
        }
        appendLine("    }")
    }

    /**
     * The lines naming the Actor the conversation [event] is held with, which ends at once with anyone but an Actor of the type
     * it is held with.
     */
    private fun StringBuilder.appendPartner(event: EventDefinition, scope: BlockScope) {
        val actorType = event.otherActorType ?: return
        appendLine("        val ${OtherActor.NAME} = _partner as? ${scope.classOf(actorType)}")
        appendLine("        if (${OtherActor.NAME} == null) {")
        appendLine("            ${RoutineCode.STEP_FIELD} = ${RoutineCode.ENDED}")
        appendLine("            return")
        appendLine("        }")
    }

    /**
     * The lines of [event]'s Blocks, in its [scope], in a scope of their own that declares its local values first, if it has
     * any, so two Events of one function may have local values of one name, unless it is a routine, whose function is its
     * own and whose local values live between frames ([RoutineLocalsCode]). The rules of a Decide the state Event are
     * numbered by [numbering], after those of the Events before it in the function ([RuleCode]), checking the minimum time
     * where one of them [keepStates].
     */
    private fun codeOf(event: EventDefinition, scope: BlockScope, checks: Map<Int, Int>, numbering: RuleCode.Numbering, keepStates: Boolean, routinePrefix: String, isRoutine: Boolean): List<String> {
        val lines = eventCode(event.blocks, event.type, scope, checks, numbering, keepStates, routinePrefix).lines
        if (isRoutine) return RoutineLocalsCode.withLocals(routinePrefix, event, event.type, lines)
        if (event.locals.isEmpty()) return lines
        val declarations = event.locals.map { "var ${it.name} = ${BlockCodeGenerator.initialValueLiteral(it)}" }
        return listOf("run {") + (declarations + lines).map { if (it.isEmpty()) it else INDENT + it } + "}"
    }

    /**
     * Whether the last Block of [event] runs whenever the Blocks before it end and returns its [result], so nothing may
     * follow it.
     */
    private fun endsWithResult(event: EventDefinition, result: CustomBlockResult): Boolean {
        val last = event.blocks.lastOrNull() ?: return false
        val isResult = when (last) {
            is BlockDefinition.ResultNumber -> result == CustomBlockResult.NUMBER
            is BlockDefinition.ResultText -> result == CustomBlockResult.TEXT
            is BlockDefinition.ResultToggle -> result == CustomBlockResult.TOGGLE
            else -> false
        }
        return isResult && BlockNesting.of(event.blocks).first.last().depth == 0
    }

    /**
     * The parameters of the custom Block or custom Event [event] runs for that its Blocks set (an if Block only checks its
     * Property) or its Kotlin names (and may assign), which Kotlin only lets a local variable be.
     */
    private fun changedParametersOf(event: EventDefinition, scope: BlockScope) = when {
        event.type.isCustomBlock -> event.parameters
        event.type.isCustomEvent -> scope.customEventOf(event)?.parameters.orEmpty()
        else -> emptyList()
    }.map { it.name }.filter(event::changesOwnValue)

    const val ADDED = "onAddedToScene"
    const val GAME_STARTED = "onGameStarted"
    const val EVERY_FRAME = "onEveryFrame"
    const val DECIDE_STATE = "onDecideState"
    const val EDGE = "onEdgeTouched"
    const val LEFT_SCENE = "onLeftScene"
    const val REMOVED_FROM_SCENE = "onRemovedFromScene"
    private const val DELTA_TIME = "deltaTimeInMilliseconds"
    private const val DELTA_TIME_PARAMETER = "$DELTA_TIME: Int"
    private const val KUBRIKO_PARAMETER = "kubriko: Kubriko"
    private const val KUBRIKO_IMPORT = "com.pandulapeter.kubriko.Kubriko"
    private const val EDGE_ARGUMENTS = "isTouchingLeftEdge, isTouchingRightEdge, isTouchingTopEdge, isTouchingBottomEdge"
    private const val EDGE_PARAMETERS = "isTouchingLeftEdge: Boolean, isTouchingRightEdge: Boolean, isTouchingTopEdge: Boolean, isTouchingBottomEdge: Boolean"

    /**
     * The function of the Events of [type] that react to [key].
     */
    fun key(type: EventType, key: KeyChoice): String {
        val prefix = when (type) {
            EventType.KEY_PRESSED -> "onKeyPressed"
            EventType.KEY_RELEASED -> "onKeyReleased"
            EventType.KEY_HELD -> "whileKeyHeld"
            else -> throw IllegalArgumentException("A $type Event takes no key.")
        }
        return prefix + key.composeKeyName
    }

    fun collision(other: String) = "onCollisionWith$other"

    fun timer(timer: String) = TimerNaming.hookName(timer)

    fun actorAdded(actorType: String) = "on${actorType}Added"

    fun actorRemoved(actorType: String) = "on${actorType}Removed"
}
