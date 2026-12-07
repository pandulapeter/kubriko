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
import com.pandulapeter.kubrikoCreator.actors.codegen.ActorClassCode.REMOVED_GUARD
import com.pandulapeter.kubrikoCreator.actors.codegen.ActorClassCode.appendAlwaysActive
import com.pandulapeter.kubrikoCreator.actors.codegen.ActorClassCode.appendBodyCenter
import com.pandulapeter.kubrikoCreator.actors.codegen.ActorClassCode.appendBounceOffFunction
import com.pandulapeter.kubrikoCreator.actors.codegen.ActorClassCode.appendDirectionFunction
import com.pandulapeter.kubrikoCreator.actors.codegen.ActorClassCode.appendNumberTextFunction
import com.pandulapeter.kubrikoCreator.actors.codegen.ActorClassCode.appendPropertyFields
import com.pandulapeter.kubrikoCreator.actors.codegen.ActorClassCode.appendRemovedField
import com.pandulapeter.kubrikoCreator.actors.codegen.ActorClassCode.appendSceneChangesField
import com.pandulapeter.kubrikoCreator.actors.codegen.ActorClassCode.appendSteeringFunction
import com.pandulapeter.kubrikoCreator.actors.codegen.ActorClassCode.appendTimerCountdown
import com.pandulapeter.kubrikoCreator.actors.codegen.ActorClassCode.appendTimerFields
import com.pandulapeter.kubrikoCreator.actors.codegen.ActorClassCode.appendVelocityField
import com.pandulapeter.kubrikoCreator.actors.codegen.ActorClassCode.collisionTargetOrder
import com.pandulapeter.kubrikoCreator.actors.codegen.ActorClassImports.BOUNCE_OFF_IMPORTS
import com.pandulapeter.kubrikoCreator.actors.codegen.ActorClassImports.CAMERA_FOLLOWER
import com.pandulapeter.kubrikoCreator.actors.codegen.ActorClassImports.COLLIDABLE_IMPORT
import com.pandulapeter.kubrikoCreator.actors.codegen.ActorClassImports.DIRECTION_IMPORTS
import com.pandulapeter.kubrikoCreator.actors.codegen.ActorClassImports.IS_IN_SCENE_EDITOR_LOCAL
import com.pandulapeter.kubrikoCreator.actors.codegen.ActorClassImports.KEY_IMPORT
import com.pandulapeter.kubrikoCreator.actors.codegen.ActorClassImports.SCENE_UNIT_IMPORT
import com.pandulapeter.kubrikoCreator.actors.codegen.ActorClassImports.STEERING_IMPORTS
import com.pandulapeter.kubrikoCreator.actors.codegen.ActorClassImports.TRAIT_IMPORTS
import com.pandulapeter.kubrikoCreator.actors.codegen.ActorCountCode.appendGuardField
import com.pandulapeter.kubrikoCreator.actors.codegen.ActorCountCode.appendStart
import com.pandulapeter.kubrikoCreator.actors.codegen.ActorCountCode.appendStopFunction
import com.pandulapeter.kubrikoCreator.actors.codegen.ActorTypeCodeGenerator.STEP_ANIMATION_LINE
import com.pandulapeter.kubrikoCreator.actors.codegen.ActorTypeCodeGenerator.appendLook
import com.pandulapeter.kubrikoCreator.actors.codegen.ActorTypeCodeGenerator.appendSavedState
import com.pandulapeter.kubrikoCreator.actors.codegen.AnimateCode.appendFields
import com.pandulapeter.kubrikoCreator.actors.codegen.AnimateCode.appendFunctions
import com.pandulapeter.kubrikoCreator.actors.codegen.AnimateCode.appendSteps
import com.pandulapeter.kubrikoCreator.actors.codegen.AnimationMembersCode.appendAnimationMembers
import com.pandulapeter.kubrikoCreator.actors.codegen.BlockCodeGenerator.OPACITY_FIELD
import com.pandulapeter.kubrikoCreator.actors.codegen.BlockCodeGenerator.REMOVED_FIELD
import com.pandulapeter.kubrikoCreator.actors.codegen.BlockCodeGenerator.SCENES_FIELD
import com.pandulapeter.kubrikoCreator.actors.codegen.BlockCodeGenerator.SCENE_OFFSET_IMPORT
import com.pandulapeter.kubrikoCreator.actors.codegen.BlockCodeGenerator.STATE_MANAGER_FIELD
import com.pandulapeter.kubrikoCreator.actors.codegen.BlockCodeGenerator.STEP_ANIMATION_FUNCTION
import com.pandulapeter.kubrikoCreator.actors.codegen.CheckCadenceCode.appendClockMembers
import com.pandulapeter.kubrikoCreator.actors.codegen.CheckCadenceCode.appendClockUpdate
import com.pandulapeter.kubrikoCreator.actors.codegen.CollisionMaskCode.appendCollisionMaskUpdate
import com.pandulapeter.kubrikoCreator.actors.codegen.EventFunctions.appendFunction
import com.pandulapeter.kubrikoCreator.actors.codegen.InputTrait.Companion.appendInputOverrides
import com.pandulapeter.kubrikoCreator.actors.codegen.KeyEventCode.appendHeldKeyCalls
import com.pandulapeter.kubrikoCreator.actors.codegen.KeyEventCode.appendPairedKeyDispatches
import com.pandulapeter.kubrikoCreator.actors.codegen.KotlinEventCode.appendOverride
import com.pandulapeter.kubrikoCreator.actors.codegen.KotlinParentCode.appendCall
import com.pandulapeter.kubrikoCreator.actors.codegen.KotlinParentCode.appendMaskMovement
import com.pandulapeter.kubrikoCreator.actors.codegen.KotlinParentCode.appendMaskedPosition
import com.pandulapeter.kubrikoCreator.actors.codegen.KotlinParentCode.appendUpdate
import com.pandulapeter.kubrikoCreator.actors.codegen.SceneBoundsCode.appendBoundsFields
import com.pandulapeter.kubrikoCreator.actors.codegen.SceneBoundsCode.appendBoundsHandling
import com.pandulapeter.kubrikoCreator.actors.codegen.ScenesCodeGenerator.SCENE_CHANGES_WHEN_ADDED_FIELD
import com.pandulapeter.kubrikoCreator.actors.codegen.SizeCode.appendScaleFunctions
import com.pandulapeter.kubrikoCreator.actors.codegen.SizeCode.appendSizeFunction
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
            appendVelocityField(overrides)
            appendAlwaysActive()
        }
        appendRemovedField()
        appendRemovedFieldSetter()
        appendProperties(properties)
        appendCollisionMembers()
        if (features.hasMaskOfParent && features.isDynamic) appendMaskedPosition()
        features.lookups.forEach { appendLine("    $visibility lateinit var $it") }
        imports += features.lookupImports
        if (features.keepsSceneChanges) appendSceneChangesField(features.usesCamera)
        if (features.kotlinEvents.isNotEmpty()) appendLine(KotlinEventCode.IN_GAME_DECLARATION)
        if (features.countedTypes.isNotEmpty()) appendGuardField()
        appendTimerFields(features.timers, visibility)
        with(RoutineCode) { appendFields(features.routines, visibility) }
        with(CustomBlockRoutineCode) { appendMembers(features.customBlocksTakingTime, visibility) }
        stateCode?.run {
            if (carries) imports += CustomEventCode.ACTOR_IMPORT
            appendField(visibility)
        }
        appendBoundsFields(features.containment, features.firesEdgeEvent, features.firesLeftSceneEvent, isFamilyRoot = role == Role.FAMILY_ROOT)
        if (features.isAnimated) appendAnimationMembers(isFamilyRoot = role == Role.FAMILY_ROOT)
        appendFields(features.animatedTargets, visibility)
        if (features.checksRarely) appendClockMembers(visibility, scope.kind)
        appendOnAdded(definition.name)
        appendOnRemoved(definition.name)
        appendUpdate()
        appendInputOverrides(features.kotlinParent, written = appendKeyDispatches())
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
        if (features.walks || features.keepsDistance) with(MovingCode) { appendMembers(visibility, features.walks, features.keepsDistance, features.keepsStart, imports) }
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
        if (features.findsActorsOfTypeByName) with(ActorTypeValueCode) { appendActorsOfType(scope.actorTypeNames, scope::classOf, visibility) }
        if (features.usesSize) {
            imports += BlockCodeGenerator.SCENE_UNIT_EXTENSION_IMPORT
            appendSizeFunction(overrides.trim().ifEmpty { visibility })
        }
        if (features.usesScale) appendScaleFunctions(overrides.trim().ifEmpty { visibility })
        if (features.countedTypes.isNotEmpty()) appendStopFunction(definition.name, features.countedTypes, scope)
        stateCode?.run { appendFunctions(visibility) }
        if (role == Role.STANDALONE) {
            appendSavedState(definition, family.appearanceOf(definition.name), properties, packageName, imports) { stateCode?.run { appendConstants() } }
        } else if (stateCode != null) {
            appendLine()
            appendLine("    companion object {")
            stateCode.run { appendConstants() }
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
        )
        importedTraits.forEach { trait -> imports += TRAIT_IMPORTS.getValue(trait.substringBefore('<')) }
        val superclass = features.kotlinParent?.let { KotlinParentCode.superclassOf(it, body = if (role == Role.STANDALONE) "state.body" else "body", imports) }
        val traits = listOfNotNull(superclass) + importedTraits + listOfNotNull(CAMERA_FOLLOWER.takeIf { features.usesCamera }, ActedOnCode.INTERFACE.takeIf { features.isActedOn }, NamedActorCode.INTERFACE.takeIf { role == Role.STANDALONE })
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

    private fun StringBuilder.appendOnAdded(name: String) {
        if (!features.overridesOnAdded) return
        imports += "com.pandulapeter.kubriko.Kubriko"
        if (features.lookups.any { !it.endsWith(": ${ActorListsCode.NAME}") }) imports += "com.pandulapeter.kubriko.helpers.extensions.get"
        appendLine()
        appendLine("    override fun onAdded(kubriko: Kubriko) {")
        features.lookups.map { it.split(": ") }.forEach { (field, manager) ->
            appendLine("        ${KotlinManagerCode.conditionOf(manager, scope)}$field = ${if (manager == ActorListsCode.NAME) ActorListsCode.lookup("kubriko") else "kubriko.get()"}")
        }
        appendCall(features.kotlinParent, "onAdded", "kubriko")
        if (features.keepsStart) appendLine(MovingCode.START_LINE)
        if (features.keepsSceneChanges) appendLine("        $SCENE_CHANGES_WHEN_ADDED_FIELD = $SCENES_FIELD.${ScenesCodeGenerator.SCENE_CHANGES_FIELD}")
        if (features.countedTypes.isNotEmpty()) appendStart(name, features.countedTypes, scope)
        appendNotifications(name, features.watches.filter { it.isAdded })
        val addedCall = callOf(features.addedEvents)
        // What onAdded notified before the start may have removed the Actor already.
        val calls = listOfNotNull(addedCall, stateCode?.startCall?.let { "if (!$REMOVED_FIELD) $it" })
        if (calls.isNotEmpty()) {
            // The Scene editor adds an Actor again whenever it changes, which must not run its Blocks each time.
            if (features.lookups.any { it.startsWith("$SCENES_FIELD:") }) {
                appendGuarded("!$SCENES_FIELD.isInSceneEditor", calls)
            } else {
                // A game whose Managers were wired by hand may lack GeneratedScenes, and then isn't the Scene editor.
                imports += "com.pandulapeter.kubriko.helpers.extensions.get"
                appendLine("        val $IS_IN_SCENE_EDITOR_LOCAL = try {")
                appendLine("            kubriko.get<${ScenesCodeGenerator.SCENES_NAME}>().isInSceneEditor")
                appendLine("        } catch (_: IllegalStateException) {")
                appendLine("            false")
                appendLine("        }")
                appendGuarded("!$IS_IN_SCENE_EDITOR_LOCAL", calls)
            }
        }
        if (features.kotlinEvents.isNotEmpty()) appendLine("        ${KotlinEventCode.IN_GAME_FIELD} = true")
        appendLine("    }")
    }

    private fun StringBuilder.appendGuarded(condition: String, calls: List<String>) {
        if (calls.size == 1) {
            appendLine("        if ($condition) ${calls.single()}")
        } else {
            appendLine("        if ($condition) {")
            calls.forEach { appendLine("            $it") }
            appendLine("        }")
        }
    }

    /**
     * Stops counting the Actor ([ActorCountCode]) and the camera following it ([CameraCode]), and tells the Managers whose
     * actorRemoved Events are about these Actors that one was removed, however it was, unless it left with its Scene,
     * which [ScenesCodeGenerator.SCENE_CHANGES_FIELD] tells.
     */
    private fun StringBuilder.appendOnRemoved(name: String) {
        val watches = features.watches.filterNot { it.isAdded }
        if (watches.isEmpty() && features.countedTypes.isEmpty() && !features.usesCamera && features.kotlinEvents.isEmpty()) return
        appendLine()
        appendLine("    override fun onRemoved() {")
        if (features.kotlinEvents.isNotEmpty()) appendLine("        ${KotlinEventCode.IN_GAME_FIELD} = false")
        appendCall(features.kotlinParent, "onRemoved")
        if (features.countedTypes.isNotEmpty()) appendLine("        ${ActorCountCode.STOP_CALL}")
        val leftWithScene = "$SCENE_CHANGES_WHEN_ADDED_FIELD != $SCENES_FIELD.${ScenesCodeGenerator.SCENE_CHANGES_FIELD}"
        if (features.usesCamera) {
            // Marked before the camera lets go of it, so that a Block of it still running can't make the camera follow it again.
            if (watches.isNotEmpty()) appendLine("        val hasLeftWithScene = $leftWithScene")
            appendLine("        $SCENE_CHANGES_WHEN_ADDED_FIELD = ${ScenesCodeGenerator.SCENES_NAME}.${CameraCode.NOT_IN_SCENE}")
            appendLine("        $SCENES_FIELD.${CameraCode.UNFOLLOW_FUNCTION}(this)")
        }
        if (watches.isNotEmpty()) {
            appendLine("        if (${if (features.usesCamera) "hasLeftWithScene" else leftWithScene}) return")
            appendNotifications(name, watches)
        }
        appendLine("    }")
    }

    /**
     * The calls of [watches]' notify functions, each only for the Actors of its Actor type (and its descendants) when
     * the class is a family's base class, whose other members it isn't about.
     */
    private fun StringBuilder.appendNotifications(name: String, watches: List<ActorWatch>) {
        watches.forEach { watch ->
            val call = "${KotlinManagerCode.conditionOf(watch.manager, scope)}${scope.managerField(watch.manager)}.${watch.notifyFunction}()"
            appendLine(if (watch.actorType == name) "        $call" else "        if (this is ${scope.classOf(watch.actorType)}) $call")
        }
    }

    /**
     * What marking the Actor removed does at once rather than once Kubriko removes it: it stops counting it, and runs its
     * removed Event, only the first time, on the thread of the Block that removed it.
     */
    private fun StringBuilder.appendRemovedFieldSetter() {
        val removedCall = if (features.firesRemovedEvent) callOf(features.removedEvents) else null
        if (features.countedTypes.isEmpty() && removedCall == null) return
        appendLine("        set(value) {")
        if (removedCall != null) appendLine("            val wasRemoved = field")
        appendLine("            field = value")
        if (features.countedTypes.isNotEmpty()) appendLine("            if (value) ${ActorCountCode.STOP_CALL}")
        if (removedCall != null) appendLine("            if (value && !wasRemoved) $removedCall")
        appendLine("        }")
    }

    private fun StringBuilder.appendUpdate() {
        if (!features.isDynamic) return
        appendLine()
        appendLine("    override fun update(deltaTimeInMilliseconds: Int) {")
        appendLine(REMOVED_GUARD)
        if (stateCode?.countsTime == true) appendLine("        ${TimeInStateCode.COUNT_LINE}")
        appendUpdate(features.kotlinParent)
        if (features.checksRarely) appendClockUpdate(scope.kind)
        stateCode?.run { appendCarriedChecks() }
        if (features.isAnimated) appendLine(if (role == Role.STANDALONE) "        $STEP_ANIMATION_LINE" else "        $STEP_ANIMATION_FUNCTION(deltaTimeInMilliseconds)")
        appendSteps(features.animatedTargets)
        features.timers.forEach { timer ->
            appendTimerCountdown(timer) {
                callOf(features.timerEvents.filter { it.trigger.timer == timer })?.let {
                    appendLine("                $it")
                    appendLine("        $REMOVED_GUARD")
                }
            }
        }
        (if (role.isFamily) RuleGroupCode.DECIDER.takeIf { features.decideStateEvents.isNotEmpty() } else callOf(features.decideStateEvents))?.let { call ->
            (stateCode?.decideLinesOf(call) ?: listOf(call)).forEach { appendLine("        $it") }
            appendLine(REMOVED_GUARD)
        }
        val everyFrameCall = callOf(features.everyFrameEvents)?.also { appendLine("        $it") }
        if (features.customBlocksTakingTime.isNotEmpty()) appendLine("        ${CustomBlockRoutineCode.FRAME_FIELD}++")
        stateCode?.run { appendRoutines(isAfterEvents = everyFrameCall != null) }
        with(RoutineCode) { appendCalls(features.routines.mapNotNull { routine -> callOf(features.routineEvents.filter { it.trigger.routine == routine })?.let { routine to it } }, isActor = true) }
        if (features.walks || features.keepsDistance) MovingCode.UPDATE_LINES.forEach(::appendLine)
        if (features.keys.holdsKeys) imports += KEY_IMPORT
        // An earlier Event of this frame may have removed the Actor.
        appendHeldKeyCalls(features.keys.held, ::callOf, indent = "        ", condition = "!$REMOVED_FIELD")
        if (features.firesEdgeEvent || features.firesLeftSceneEvent) appendLine(REMOVED_GUARD)
        appendLine(MOVEMENT_LINE)
        if (features.checksSceneBounds) {
            if (features.containment != SceneContainment.NONE) imports += listOf(SCENE_UNIT_IMPORT, SCENE_OFFSET_IMPORT)
            appendBoundsHandling(
                containment = features.containment,
                edgeCall = if (features.firesEdgeEvent) checkNotNull(callOf(features.edgeEvents)) else null,
                leftSceneCall = if (features.firesLeftSceneEvent) checkNotNull(callOf(features.leftSceneEvents)) else null,
            )
        }
        if (features.hasMask) {
            if (features.maskKinds.size > 1) imports += CollisionMaskCode.classImportsOf(features.maskKinds)
            appendCollisionMaskUpdate(features.maskKinds, followsSize = features.followsMaskSize)
        }
        if (features.hasMaskOfParent) appendMaskMovement()
        appendLine("    }")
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
            pressGuards = listOf(REMOVED_GUARD) + inputOfParent("onKeyPressed") + "        if (!$STATE_MANAGER_FIELD.isRunning.value) return",
            releaseGuards = listOf(REMOVED_GUARD) + inputOfParent("onKeyReleased"),
        )
    }

    /**
     * The lines running the parent's [function], whose Events may remove the Actor.
     */
    private fun inputOfParent(function: String) = InputTrait.callOf(features.kotlinParent, function, "key").flatMap { listOf(it, REMOVED_GUARD) }

    private fun StringBuilder.appendCollisionDispatch() {
        if (features.collisionEvents.isEmpty()) return
        imports += COLLIDABLE_IMPORT
        appendLine()
        appendLine("    override fun onCollisionDetected(collidables: List<Collidable>) {")
        appendLine("        for (index in collidables.indices) {")
        appendLine("    $REMOVED_GUARD")
        appendLine("            when (val other = collidables[index]) {")
        features.collisionEvents.groupBy { it.trigger.otherActorType!! }.toSortedMap(collisionTargetOrder(family)).forEach { (other, events) ->
            callOf(events)?.let { appendLine("                is ${scope.classOf(other)} -> if (!other.$REMOVED_FIELD) $it") }
        }
        appendLine("            }")
        appendLine("        }")
        appendLine("    }")
    }
}
