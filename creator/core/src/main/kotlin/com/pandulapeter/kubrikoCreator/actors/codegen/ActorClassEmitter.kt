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
import com.pandulapeter.kubrikoCreator.actors.EventDefinition
import com.pandulapeter.kubrikoCreator.actors.PropertyDefinition
import com.pandulapeter.kubrikoCreator.actors.PropertyKind
import com.pandulapeter.kubrikoCreator.actors.codegen.ActorClassCode.MOVEMENT_LINE
import com.pandulapeter.kubrikoCreator.actors.codegen.ActorClassCode.appendBodyCenter
import com.pandulapeter.kubrikoCreator.actors.codegen.ActorClassCode.appendBounceOffFunction
import com.pandulapeter.kubrikoCreator.actors.codegen.ActorClassCode.appendDirectionFunction
import com.pandulapeter.kubrikoCreator.actors.codegen.ActorClassCode.appendNumberTextFunction
import com.pandulapeter.kubrikoCreator.actors.codegen.ActorClassCode.appendPropertyFields
import com.pandulapeter.kubrikoCreator.actors.codegen.ActorClassCode.appendRemovedField
import com.pandulapeter.kubrikoCreator.actors.codegen.ActorClassCode.appendSceneChangesField
import com.pandulapeter.kubrikoCreator.actors.codegen.ActorClassCode.appendSteeringFunction
import com.pandulapeter.kubrikoCreator.actors.codegen.ActorClassCode.appendTimerCounts
import com.pandulapeter.kubrikoCreator.actors.codegen.ActorClassCode.appendTimerFields
import com.pandulapeter.kubrikoCreator.actors.codegen.ActorClassCode.appendTimerFinishes
import com.pandulapeter.kubrikoCreator.actors.codegen.ActorClassCode.appendVelocityField
import com.pandulapeter.kubrikoCreator.actors.codegen.ActorClassCode.collisionTargetOrder
import com.pandulapeter.kubrikoCreator.actors.codegen.ActorClassImports.BOUNCE_OFF_IMPORTS
import com.pandulapeter.kubrikoCreator.actors.codegen.ActorClassImports.CAMERA_FOLLOWER
import com.pandulapeter.kubrikoCreator.actors.codegen.ActorClassImports.COLLIDABLE_IMPORT
import com.pandulapeter.kubrikoCreator.actors.codegen.ActorClassImports.DIRECTION_IMPORTS
import com.pandulapeter.kubrikoCreator.actors.codegen.ActorClassImports.KEY_IMPORT
import com.pandulapeter.kubrikoCreator.actors.codegen.ActorClassImports.SCENE_MEMBER
import com.pandulapeter.kubrikoCreator.actors.codegen.ActorClassImports.SCENE_UNIT_IMPORT
import com.pandulapeter.kubrikoCreator.actors.codegen.ActorClassImports.STEERING_IMPORTS
import com.pandulapeter.kubrikoCreator.actors.codegen.ActorClassImports.TRAIT_IMPORTS
import com.pandulapeter.kubrikoCreator.actors.codegen.ActorCountCode.appendGuardField
import com.pandulapeter.kubrikoCreator.actors.codegen.ActorCountCode.appendStopFunction
import com.pandulapeter.kubrikoCreator.actors.codegen.ActorTypeCodeGenerator.STEP_ANIMATION_LINE
import com.pandulapeter.kubrikoCreator.actors.codegen.ActorTypeCodeGenerator.appendLook
import com.pandulapeter.kubrikoCreator.actors.codegen.ActorTypeCodeGenerator.appendSavedState
import com.pandulapeter.kubrikoCreator.actors.codegen.AnimateCode.appendFields
import com.pandulapeter.kubrikoCreator.actors.codegen.AnimateCode.appendFunctions
import com.pandulapeter.kubrikoCreator.actors.codegen.AnimateCode.appendSteps
import com.pandulapeter.kubrikoCreator.actors.codegen.AnimationMembersCode.appendAnimationMembers
import com.pandulapeter.kubrikoCreator.actors.codegen.BlockCodeGenerator.OPACITY_FIELD
import com.pandulapeter.kubrikoCreator.actors.codegen.BlockCodeGenerator.SCENE_OFFSET_IMPORT
import com.pandulapeter.kubrikoCreator.actors.codegen.BlockCodeGenerator.STATE_MANAGER_FIELD
import com.pandulapeter.kubrikoCreator.actors.codegen.BlockCodeGenerator.STEP_ANIMATION_FUNCTION
import com.pandulapeter.kubrikoCreator.actors.codegen.CheckCadenceCode.appendClockMembers
import com.pandulapeter.kubrikoCreator.actors.codegen.CheckCadenceCode.appendClockUpdate
import com.pandulapeter.kubrikoCreator.actors.codegen.CollisionMaskCode.appendCollisionMaskUpdate
import com.pandulapeter.kubrikoCreator.actors.codegen.EventFunctions.appendFunction
import com.pandulapeter.kubrikoCreator.actors.codegen.InputTrait.Companion.appendInputOverrides
import com.pandulapeter.kubrikoCreator.actors.codegen.InteractionCode.appendButtonDispatch
import com.pandulapeter.kubrikoCreator.actors.codegen.InteractionCode.appendInteractableMembers
import com.pandulapeter.kubrikoCreator.actors.codegen.InteractionCode.appendInteractorField
import com.pandulapeter.kubrikoCreator.actors.codegen.KeyEventCode.appendHeldKeyCalls
import com.pandulapeter.kubrikoCreator.actors.codegen.KeyEventCode.appendPairedKeyDispatches
import com.pandulapeter.kubrikoCreator.actors.codegen.KotlinEventCode.appendOverride
import com.pandulapeter.kubrikoCreator.actors.codegen.KotlinParentCode.appendMaskMovement
import com.pandulapeter.kubrikoCreator.actors.codegen.KotlinParentCode.appendMaskedPosition
import com.pandulapeter.kubrikoCreator.actors.codegen.KotlinParentCode.appendUpdate
import com.pandulapeter.kubrikoCreator.actors.codegen.SceneBoundsCode.appendBoundsFields
import com.pandulapeter.kubrikoCreator.actors.codegen.SceneBoundsCode.appendBoundsHandling
import com.pandulapeter.kubrikoCreator.actors.codegen.SizeCode.appendScaleFunctions
import com.pandulapeter.kubrikoCreator.actors.codegen.SizeCode.appendSizeFunction
import com.pandulapeter.kubrikoCreator.actors.codegen.SpeakerCode.appendSpeakerMembers
import com.pandulapeter.kubrikoCreator.actors.codegen.StartsCode.IDLE_GUARD
import com.pandulapeter.kubrikoCreator.sprites.SpriteSheet

/**
 * Writes the class of an Actor type that does the work, the same way for a type of its own and for the topmost type of a
 * family, from what [features] says it needs, adding what it uses to [imports] as it writes it.
 *
 * @param scope The scope of the type, for the classes collision Events name and the code of the Events ([EventFunctions]).
 */
internal class ActorClassEmitter(
    private val features: ActorTypeFeatures,
    private val role: Role,
    private val scope: BlockScope,
    private val family: ActorTypeFamily,
    private val imports: MutableSet<String>,
    private val scopeOf: (typeName: String) -> BlockScope = { scope },
) {
    /**
     * @param isFamily Whether the class is the base class of a family ([ActorTypeFeatures]' `isFamily`), whose Event
     *   functions exist for every kind of Event any of its types has, even without Blocks, since a child may override them.
     * @param visibility The visibility of the members only the class and its subclasses use.
     * @param functionModifiers The modifiers of the functions that run the Events ([EventFunctions]).
     */
    enum class Role(
        val isFamily: Boolean,
        val visibility: String,
        val functionModifiers: String,
        val publicFunctionModifiers: String,
    ) {
        /** The final class of an Actor type without a parent or children. */
        STANDALONE(isFamily = false, visibility = "private", functionModifiers = "private", publicFunctionModifiers = ""),

        /** The abstract `<Name>Base` of the topmost Actor type of a family, followed by its final class. */
        FAMILY_ROOT(isFamily = true, visibility = "protected", functionModifiers = "protected open", publicFunctionModifiers = "open"),
    }

    private val visibility = role.visibility

    /**
     * The modifiers of the members other Actors' Blocks reach, for a class they act on ([ActedOnCode]).
     */
    private val overrides = when {
        !features.isActedOn -> ""
        role.isFamily -> "final override "
        else -> "override "
    }

    /**
     * The functions the class runs its Events in, in the order of [ActorTypeFeatures.generatedEvents].
     */
    private val functions = features.generatedEvents
        .filter { role.isFamily || it.blocks.isNotEmpty() || it.type.isCustomBlock || it.type.isCustomEvent }
        .mapNotNull { EventFunctions.of(it, scope) }
        .distinct()

    /**
     * How the class calls the function of the first of [events] it has one for, if any ([functions]).
     */
    private fun callOf(events: List<EventDefinition>) = stateCode?.callOf(events) ?: events.firstNotNullOfOrNull { event -> EventFunctions.of(event, scope)?.takeIf { it in functions }?.call }

    /**
     * The states of the family, if it has any, and the Actors' first one: their own type's, or, in a family's base class,
     * its topmost type's, with the other types' that differ.
     */
    private val stateCode = features.states.takeIf { it.isNotEmpty() }?.let { states ->
        fun startOf(name: String) = family.statesOf(name).firstOrNull { it in states }
        val starting = startOf(scope.typeName)
        val others = if (role.isFamily) family.descendantsOf(scope.typeName).mapNotNull { name -> startOf(name)?.takeIf { it != starting }?.let { name to it } } else emptyList()
        val rules = RuleCode.rulesOf(scope.typeName, family, scopeOf)
        val otherRules = if (role.isFamily) RuleCode.otherRulesOf(scope.typeName, family, scopeOf, rules) else emptyList()
        StateCode(states, starting, others, features.generatedEvents, functions, scope, rules, otherRules, RuleCode.keepsStates(scope.typeName, family, scopeOf, role.isFamily), features.readsTimeInState)
    }

    /**
     * @param properties The type's Properties, its ancestors' first.
     */
    fun StringBuilder.appendClass(
        definition: ActorTypeDefinition,
        properties: List<PropertyDefinition>,
        packageName: String,
        sheet: SpriteSheet?,
    ) {
        if (role == Role.STANDALONE) imports += features.codeImports
        appendHeader(definition, properties)
        if (features.isDynamic) {
            imports += SCENE_OFFSET_IMPORT
            appendVelocityField(overrides, isWalked = features.walks || features.keepsDistance)
            appendSetting(if (role.isFamily || !features.allSleep) SleepingCode.ALWAYS_ACTIVE_LINE else SleepingCode.sleepsLine(startsOnFrame = true))
            if (features.asksWhetherAwake) with(SleepingCode) {
                imports += DYNAMIC_IMPORT
                appendAwakeMembers()
            }
        }
        appendRemovedField()
        with(lifecycle) { appendRemovedFieldSetter() }
        with(StartsCode) { appendMembers(isHiding = features.kotlinParent == null && lifecycle.startCalls.isNotEmpty(), isShown = features.kotlinParent == null) }
        appendProperties(properties)
        appendCollisionMembers()
        if (features.hasMaskOfParent && features.isDynamic) appendMaskedPosition()
        if (features.isSolid) with(SolidCode) { appendMembers(role.isFamily, features.movesSolids) }
        if (features.goesAround) with(NavigationCode) { appendMembers(visibility) }
        features.lookups.forEach { appendLine("    $visibility lateinit var $it") }
        imports += features.lookupImports
        if (features.isHeldWithScene) appendLine(SceneHoldCode.FIELD_LINE)
        if (features.keepsSceneChanges) appendSceneChangesField()
        if (features.countedTypes.isNotEmpty()) appendGuardField()
        if (features.mayStay) with(SceneStayingCode) { appendMembers(definition.name, role.isFamily, features.countedTypes, scope) }
        appendTimerFields(features.timers, visibility)
        with(NamedRoutineCode) { appendFields(features.routines, visibility) }
        with(CustomBlockRoutineCode) { appendMembers(features.customBlocksTakingTime, visibility) }
        stateCode?.run {
            if (carries) imports += CustomEventCode.ACTOR_IMPORT
            if (boundsStarts) imports += BlockCodeGenerator.LOGGER_IMPORT
            appendField(visibility)
        }
        appendBoundsFields(features.containment, features.firesEdgeEvent, features.firesLeftSceneEvent, isFamilyRoot = role == Role.FAMILY_ROOT)
        if (features.isAnimated) appendAnimationMembers(isFamilyRoot = role == Role.FAMILY_ROOT)
        appendFields(features.animatedTargets, visibility)
        if (features.checksRarely) appendClockMembers(visibility, scope.kind)
        if (features.offersInteraction) appendInteractableMembers(features.interactionEvents, scope, ::callOf, if (role.isFamily) "final override " else "override ", visibility, imports, asksWhetherAwake = features.asksWhetherAwake)
        if (features.conversationEvents.isNotEmpty()) appendSpeakerMembers(features.conversationEvents, ::callOf, if (role.isFamily) "final override " else "override ")
        if (features.interactor != null) appendInteractorField(visibility)
        with(lifecycle) {
            appendOnAdded(definition.name)
            appendOnRemoved(definition.name)
        }
        appendUpdate()
        appendInputOverrides(features.kotlinParent, written = appendKeyDispatches() + appendGamepadDispatch())
        appendCollisionDispatch()
        features.kotlinEvents.forEach { appendOverride(it, scope.kind, imports) }
        if (role.isFamily && features.decideStateEvents.isNotEmpty()) with(RuleGroupCode(family, scopeOf)) { appendDecider(scope.typeName, role.functionModifiers, isRoot = true) }
        functions.forEach { function ->
            appendFunction(if (function.isCustomEvent) role.publicFunctionModifiers else role.functionModifiers, function, RuleCode.inGroupOrder(definition.events.filter { EventFunctions.of(it, scope) == function }), scope, imports, keepsStates = stateCode?.keepsStates == true)
        }
        if (features.usesBounceOff) {
            imports += BOUNCE_OFF_IMPORTS
            appendBounceOffFunction(visibility)
        }
        if (features.usesDirection) {
            imports += DIRECTION_IMPORTS
            appendDirectionFunction(visibility)
        }
        if (features.senses) with(SensingCode) { appendFunctions(visibility) }
        with(MovingCode) { appendMembers(visibility, features, imports) }
        if (features.usesSteering) {
            imports += STEERING_IMPORTS
            appendSteeringFunction(visibility)
        }
        if (features.animatedTargets.isNotEmpty()) {
            imports += AnimateCode.importsOf(features.animatedTargets)
            appendFunctions(features.animatedTargets, visibility)
        }
        if (role == Role.STANDALONE && !features.isDrawnByParent) appendLook(family.appearanceOf(definition.name), imports, sheet, isFamilyMember = false, usesSetFrame = features.usesSetFrame)
        if (features.usesNumberText) appendNumberTextFunction(visibility)
        if (features.findsActorsOfTypeByName) with(ActorTypeValueCode) { appendActorsOfType(scope, visibility) }
        if (features.usesSize) {
            imports += BlockCodeGenerator.SCENE_UNIT_EXTENSION_IMPORT
            appendSizeFunction(overrides.trim().ifEmpty { visibility })
        }
        if (features.usesScale) appendScaleFunctions(overrides.trim().ifEmpty { visibility })
        if (features.countedTypes.isNotEmpty()) appendStopFunction(definition.name, features.countedTypes, scope)
        stateCode?.run { appendFunctions(visibility) }
        if (role == Role.STANDALONE) {
            appendSavedState(definition, family.appearanceOf(definition.name), properties, packageName, imports, family.castOf(definition.name)) { stateCode?.run { appendCompanionMembers() } }
        } else if (stateCode != null) {
            appendLine()
            appendLine("    companion object {")
            stateCode.run { appendCompanionMembers() }
            appendLine("    }")
        }
        appendLine("}")
    }

    /**
     * [overrides] for [member], which the hand-written class the Actors extend may read too.
     */
    private fun overridesOf(member: String) = if (features.kotlinParent?.appearance?.contains(member) == true) overrides.ifEmpty { "override " } else overrides

    /**
     * Whether the hand-written class the Actors extend has their body.
     */
    private val keepsBody get() = features.kotlinParent?.hasBody == true

    private fun StringBuilder.appendHeader(definition: ActorTypeDefinition, properties: List<PropertyDefinition>) {
        val importedTraits = listOfNotNull(
            "Batched".takeIf { !features.isDrawnByParent },
            "Dynamic".takeIf { features.isDynamic },
            if (features.collisionEvents.isNotEmpty()) "CollisionDetector" else "Collidable".takeIf { features.isCollidable },
            "Editable<${definition.name}>".takeIf { role == Role.STANDALONE },
            "KeyboardInputAware".takeIf { features.keys.isKeyboardInputAware },
            "GamepadInputAware".takeIf { features.interactionButton != null },
        )
        importedTraits.forEach { trait -> imports += TRAIT_IMPORTS.getValue(trait.substringBefore('<')) }
        val superclass = features.kotlinParent?.let { KotlinParentCode.superclassOf(it, body = if (role == Role.STANDALONE) "state.body" else "body", imports) }
        val traits = listOfNotNull(superclass) + importedTraits + listOfNotNull(if (features.usesCamera) CAMERA_FOLLOWER else SCENE_MEMBER.takeIf { features.keepsSceneChanges && !features.mayStay }, StartsCode.INTERFACE, SceneStayingCode.INTERFACE.takeIf { features.mayStay }, ActedOnCode.INTERFACE.takeIf { features.isActedOn }, NamedActorCode.INTERFACE.takeIf { role == Role.STANDALONE }, CastCode.INTERFACE.takeIf { role == Role.STANDALONE && features.mayBeCast }, InteractionCode.TRAIT.takeIf { features.offersInteraction }, SpeakerCode.INTERFACE.takeIf { features.conversationEvents.isNotEmpty() }, SolidCode.INTERFACE.takeIf { features.isSolid })
        imports += "androidx.compose.ui.graphics.Color"
        imports += "com.pandulapeter.kubriko.sceneEditor.Exposed"
        when (role) {
            Role.STANDALONE -> {
                appendLine("class ${definition.name} private constructor(state: State) : ${traits.joinToString()} {")
                if (!keepsBody) {
                    appendLine("    override val body = state.body")
                    appendLine()
                }
            }
            Role.FAMILY_ROOT -> {
                imports += "com.pandulapeter.kubriko.actor.body.BoxBody"
                appendLine("/**")
                appendLine(" * What every ${definition.name} does, and every Actor type that inherits from it.")
                appendLine(" */")
                appendLine("abstract class ${ActorFamilyCodeGenerator.baseNameOf(definition.name)}(")
                appendLine("    ${if (keepsBody) "" else "final override val "}body: BoxBody,")
                appendLine("    color: Color,")
                properties.forEach { appendLine("    ${it.name}: ${PropertyKind.of(it).kotlinType},") }
                if (features.hasMask) {
                    imports += CollisionMaskCode.typeImportsOf(features.maskKinds)
                    appendLine("    final override val collisionMask: ${CollisionMaskCode.typeOf(features.maskKinds)},")
                }
                appendLine(") : ${traits.joinToString()} {")
            }
        }
        appendLine("    @set:Exposed(name = \"color\")")
        appendLine("    ${overridesOf("color")}var color: Color = ${if (role == Role.STANDALONE) "state.color" else "color"}")
        appendLine()
        appendLine("    /**")
        appendLine("     * How opaque the Actor is drawn, from 0 to 1, on top of its color's own opacity; set by the opacity Blocks.")
        appendLine("     */")
        appendLine("    ${overridesOf(OPACITY_FIELD)}var $OPACITY_FIELD = 1f")
    }

    private fun StringBuilder.appendProperties(properties: List<PropertyDefinition>) = when (role) {
        Role.STANDALONE -> appendPropertyFields(properties, source = "state.", overridden = overriddenProperties)
        Role.FAMILY_ROOT -> appendPropertyFields(properties, overridden = overriddenProperties)
    }

    private val overriddenProperties get() = features.kotlinParent?.properties.orEmpty().mapTo(HashSet()) { it.name }

    /**
     * The members of a collidable Actor: a type of its own builds its mask around the middle of its body, which a family's
     * base class takes in its constructor and moves there only if it moves.
     */
    private fun StringBuilder.appendCollisionMembers() {
        when (role) {
            Role.STANDALONE -> if (features.hasMask) {
                imports += CollisionMaskCode.typeImportsOf(features.maskKinds) + CollisionMaskCode.classImportsOf(features.maskKinds)
                appendBodyCenter()
                appendLine(CollisionMaskCode.declarationOf(features.maskKinds, center = "bodyCenter"))
            }
            Role.FAMILY_ROOT -> if (features.hasMask && features.isDynamic) appendBodyCenter()
        }
        if (features.collisionEvents.isNotEmpty()) {
            imports += listOf("kotlin.reflect.KClass", COLLIDABLE_IMPORT)
            val targets = features.collisionEvents.mapNotNull { it.trigger.otherActorType }.distinct().sorted()
            appendLine("    override val collidableTypes: List<KClass<out Collidable>> = listOf(${targets.joinToString { "${scope.classOf(it)}::class" }})")
        }
    }

    private val lifecycle get() = ActorLifecycleEmitter(features, scope, imports, ::callOf, stateCode?.startCall, interactorGuard)

    /**
     * The class of the Actor type that interacts where the class is a family's base class that isn't it, whose other
     * members don't interact.
     */
    private val interactorGuard get() = features.interactor?.takeIf { it != scope.typeName }?.let(scope::classOf)

    private fun StringBuilder.appendUpdate() {
        if (!features.isDynamic) return
        appendLine()
        appendLine("    override fun update(deltaTimeInMilliseconds: Int) {")
        appendLine(SceneHoldCode.UPDATE_GUARD)
        if (stateCode?.countsTime == true) appendLine("        ${TimeInStateCode.COUNT_LINE}")
        appendTimerCounts(features.timers)
        appendUpdate(features.kotlinParent)
        if (features.checksRarely) appendClockUpdate(scope.kind)
        stateCode?.run {
            appendCarriedChecks()
            appendWaitingStart()
        }
        if (features.isAnimated) appendLine(if (role == Role.STANDALONE) "        $STEP_ANIMATION_LINE" else "        $STEP_ANIMATION_FUNCTION(deltaTimeInMilliseconds)")
        appendSteps(features.animatedTargets)
        appendTimerFinishes(features.timers, afterCall = IDLE_GUARD.trim()) { timer -> callOf(features.timerEvents.filter { it.trigger.timer == timer }) }
        (if (role.isFamily) RuleGroupCode.DECIDER.takeIf { features.decideStateEvents.isNotEmpty() } else callOf(features.decideStateEvents))?.let { call ->
            (stateCode?.decideLinesOf(call) ?: listOf(call)).forEach { appendLine("        $it") }
            appendLine(IDLE_GUARD)
        }
        val everyFrameCall = callOf(features.everyFrameEvents)?.also { appendLine("        $it") }
        if (features.customBlocksTakingTime.isNotEmpty()) appendLine("        ${CustomBlockRoutineCode.FRAME_FIELD}++")
        val routineCalls = features.routines.mapNotNull { routine -> callOf(features.routineEvents.filter { it.trigger.routine == routine })?.let { routine to it } }
        with(NamedRoutineCode) { appendNotes(routineCalls.map { it.first }) }
        stateCode?.run { appendRoutines(isAfterEvents = everyFrameCall != null) }
        with(NamedRoutineCode) { appendCalls(routineCalls, isActor = true) }
        if (features.walks || features.keepsDistance) MovingCode.UPDATE_LINES.forEach(::appendLine)
        if (features.interactor != null) {
            // An earlier Event of this frame may have removed the Actor, which then interacts no more.
            if (!endsWith("$IDLE_GUARD\n")) appendLine(IDLE_GUARD)
            appendLine("        ${InteractionCode.updateLineOf(interactorGuard)}")
        }
        if (features.keys.holdsKeys) imports += KEY_IMPORT
        // An earlier Event of this frame may have removed the Actor.
        appendHeldKeyCalls(features.keys.held, ::callOf, indent = "        ", condition = "!${StartsCode.IDLE_FIELD}")
        if (features.firesEdgeEvent || features.firesLeftSceneEvent) appendLine(IDLE_GUARD)
        if (features.isSolid) appendMaskUpdate()
        appendLine(if (features.isSolid) SolidCode.MOVEMENT_LINE else MOVEMENT_LINE)
        if (features.checksSceneBounds) {
            if (features.containment != SceneContainment.NONE) imports += listOf(SCENE_UNIT_IMPORT, SCENE_OFFSET_IMPORT)
            appendBoundsHandling(
                containment = features.containment,
                edgeCall = if (features.firesEdgeEvent) checkNotNull(callOf(features.edgeEvents)) else null,
                leftSceneCall = if (features.firesLeftSceneEvent) checkNotNull(callOf(features.leftSceneEvents)) else null,
                goesAround = features.goesAround,
            )
        }
        appendMaskUpdate()
        if (features.isSolid) appendLine(SolidCode.FINISH_LINE)
        appendLine("    }")
    }

    /**
     * What ends anything that reaches the Actor from outside its update: not having started, having been removed, or being asleep, in
     * that order: only one that started surely has what tells whether it sleeps.
     */
    private val outsideGuards = listOf(IDLE_GUARD) + listOfNotNull(SleepingCode.GUARD.takeIf { features.asksWhetherAwake })

    private fun StringBuilder.appendSetting(line: String) {
        appendLine()
        appendLine(line)
    }

    /**
     * Brings the collision mask, the class's own or its hand-written parent's, to where the Actor is.
     */
    private fun StringBuilder.appendMaskUpdate() {
        if (features.hasMask) {
            if (features.maskKinds.size > 1) imports += CollisionMaskCode.classImportsOf(features.maskKinds)
            appendCollisionMaskUpdate(features.maskKinds, followsSize = features.followsMaskSize)
        }
        if (features.hasMaskOfParent) appendMaskMovement()
    }

    /**
     * Kubriko keeps telling Actors about keys while the game is paused, so a press returns early then; neither a press
     * nor a release reaches an Actor a Block removed.
     */
    private fun StringBuilder.appendKeyDispatches(): Set<String> {
        if (!features.keys.isKeyboardInputAware) return emptySet()
        imports += listOf(KEY_IMPORT, TRAIT_IMPORTS.getValue("KeyboardInputAware"))
        return appendPairedKeyDispatches(
            keys = features.keys,
            callOf = ::callOf,
            pressGuards = pressGuardsAfter(inputOfParent("onKeyPressed")),
            releaseGuards = listOf(IDLE_GUARD) + inputOfParent("onKeyReleased"),
            interactLine = features.interactor?.let { InteractionCode.interactLineOf(interactorGuard) },
            isAsleep = SleepingCode.IS_ASLEEP.takeIf { features.asksWhetherAwake },
        )
    }

    /**
     * Interacts by the gamepad button of the Actor type that interacts, as a key press does.
     */
    private fun StringBuilder.appendGamepadDispatch(): Set<String> {
        val button = features.interactionButton ?: return emptySet()
        val guards = pressGuardsAfter(inputOfParent(InteractionCode.GAMEPAD_PRESSED, "gamepad, button"))
        appendButtonDispatch(button, interactorGuard, guards)
        return setOf(InteractionCode.GAMEPAD_PRESSED)
    }

    private fun pressGuardsAfter(parentLines: List<String>) = outsideGuards + parentLines +
        listOfNotNull("        if (${SceneHoldCode.IS_HELD}) return".takeIf { features.waitsThoughStaying }, "        if (!$STATE_MANAGER_FIELD.isRunning.value) return")

    /**
     * The lines running the parent's [function], whose Events may remove the Actor.
     */
    private fun inputOfParent(function: String, arguments: String = "key") = InputTrait.callOf(features.kotlinParent, function, arguments).flatMap { listOf(it, IDLE_GUARD) }

    private fun StringBuilder.appendCollisionDispatch() {
        if (features.collisionEvents.isEmpty()) return
        imports += COLLIDABLE_IMPORT
        appendLine()
        appendLine("    override fun onCollisionDetected(collidables: List<Collidable>) {")
        when {
            features.isSolid -> appendLine(IDLE_GUARD)
            features.asksWhetherAwake -> outsideGuards.forEach(::appendLine)
        }
        appendLine("        for (index in collidables.indices) {")
        if (features.isSolid) {
            appendLine("            val other = collidables[index]")
            appendLine("            if (!${SolidCode.ONLY_TOUCHES}) ${SolidCode.COLLIDE_FUNCTION}(other)")
            appendLine("        }")
            appendLine("    }")
            appendLine()
            appendLine("    override fun ${SolidCode.COLLIDE_FUNCTION}(other: Collidable) {")
            outsideGuards.forEach(::appendLine)
            appendLine("        if (${SceneHoldCode.IS_COLLISION_HELD}) return")
            appendLine("        when (other) {")
            appendCollisionCalls(indent = "            ")
        } else {
            appendLine("    $IDLE_GUARD")
            appendLine("            val other = collidables[index]")
            appendLine("            if (${SceneHoldCode.IS_COLLISION_HELD}) continue")
            appendLine("            when (other) {")
            appendCollisionCalls(indent = "                ")
            appendLine("            }")
        }
        appendLine("        }")
        appendLine("    }")
    }

    private fun StringBuilder.appendCollisionCalls(indent: String) {
        features.collisionEvents.groupBy { it.trigger.otherActorType!! }.toSortedMap(collisionTargetOrder(family)).forEach { (other, events) ->
            callOf(events)?.let { appendLine("${indent}is ${scope.classOf(other)} -> if (!(${StartsCode.isIdle("other")})) $it") }
        }
    }
}
