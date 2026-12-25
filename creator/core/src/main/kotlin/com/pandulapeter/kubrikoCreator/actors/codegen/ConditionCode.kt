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

import com.pandulapeter.kubrikoCreator.actors.ActorTypeFamily
import com.pandulapeter.kubrikoCreator.actors.ActorTypeValue
import com.pandulapeter.kubrikoCreator.actors.Axis
import com.pandulapeter.kubrikoCreator.actors.BlockScope
import com.pandulapeter.kubrikoCreator.actors.BlockTypeKind
import com.pandulapeter.kubrikoCreator.actors.ConditionDefinition
import com.pandulapeter.kubrikoCreator.actors.ConditionKind
import com.pandulapeter.kubrikoCreator.actors.KeyValue
import com.pandulapeter.kubrikoCreator.actors.PropertyReference
import com.pandulapeter.kubrikoCreator.actors.StateNaming
import com.pandulapeter.kubrikoCreator.actors.ToggleValue
import com.pandulapeter.kubrikoCreator.actors.codegen.BlockCodeGenerator.KEYBOARD_INPUT_MANAGER_FIELD
import com.pandulapeter.kubrikoCreator.actors.codegen.BlockCodeGenerator.KEY_IMPORT
import com.pandulapeter.kubrikoCreator.actors.codegen.BlockCodeGenerator.STATE_MANAGER_FIELD
import com.pandulapeter.kubrikoCreator.actors.codegen.BlockCodeGenerator.managersReachedBy
import com.pandulapeter.kubrikoCreator.actors.codegen.BlockCodeGenerator.propertyExpression
import com.pandulapeter.kubrikoCreator.actors.codegen.BlockCodeGenerator.stringLiteral
import com.pandulapeter.kubrikoCreator.actors.customBlockCalls
import com.pandulapeter.kubrikoCreator.actors.propertyReference
import com.pandulapeter.kubrikoCreator.actors.values

/**
 * The conditions if Blocks check and texts are shown while, as Kotlin expressions.
 */
internal object ConditionCode {

    /**
     * [condition] as a Kotlin expression (the only line of the result), with what its numbers reach, or `false` if it
     * needs a Property that doesn't exist (of that kind, a value it compares with read from one too), an Actor type that
     * doesn't, a state the type doesn't have, or an Actor in a Manager type, so that the generated code always compiles. A combined condition joins its
     * conditions' expressions, each in parentheses.
     */
    fun of(condition: ConditionDefinition, scope: BlockScope): BlockCode {
        if (condition is ConditionDefinition.Combined) return combinedOf(condition, scope)
        val values = condition.values
        val valueReferences = values.propertyReferences
        val code = expressionOf(condition, valueReferences, scope)
        return if (code.lines.single() == "false") {
            code
        } else {
            val calls = condition.customBlockCalls
            code.copy(
                needs = code.needs + NumberValueCode.needsOf(values.numbers, scope),
                imports = code.imports + calls.flatMap { CustomBlockCallCode.importsOf(it, scope) } + (if (values.colors.isEmpty()) emptySet() else setOf(ColorValueCode.IMPORT)),
                managers = code.managers + scope.managersReading(valueReferences) + CustomBlockCallCode.managersOf(calls, scope),
            )
        }
    }

    private fun combinedOf(condition: ConditionDefinition.Combined, scope: BlockScope): BlockCode {
        if (condition.conditions.isEmpty()) return BlockCode(listOf(condition.isAll.toString()))
        val parts = condition.conditions.map { of(it, scope) }
        return parts.fold(BlockCode.NONE) { code, part -> code + part.copy(lines = emptyList()) }
            .copy(lines = listOf(parts.joinToString(if (condition.isAll) " && " else " || ") { "(${it.lines.single()})" }))
    }

    /**
     * @param valueReferences The Properties [condition] reads as values.
     */
    private fun expressionOf(condition: ConditionDefinition, valueReferences: List<PropertyReference>, scope: BlockScope): BlockCode {
        val reference = condition.propertyReference
        if (reference != null && !scope.hasProperty(reference)) return BlockCode(listOf("false"))
        // A value read from a Property that doesn't exist would otherwise be compared as 0, an empty text, or off.
        if (valueReferences.any { !scope.hasProperty(it) }) return BlockCode(listOf("false"))
        if (!ConditionKind.of(condition).isAvailableIn(scope.kind)) return BlockCode(listOf("false"))
        val narrowed = OtherActorCode.narrowed(listOfNotNull(reference) + valueReferences, scope) ?: return BlockCode(listOf("false"))
        return expressionIn(condition, narrowed.scope).let { code -> code.copy(lines = listOf(narrowed.condition(code.lines.single()))) }
    }

    /**
     * [condition] as a Kotlin expression where everything it reads exists.
     */
    private fun expressionIn(condition: ConditionDefinition, scope: BlockScope): BlockCode {
        val reference = condition.propertyReference
        val property = reference?.let { propertyExpression(it, scope) }
        val managers = managersReachedBy(reference?.manager, scope)
        return when (condition) {
            is ConditionDefinition.Number -> BlockCode(listOf("$property ${condition.comparison.operator} ${NumberValueCode.float(condition.value, scope)}"), managers = managers)
            is ConditionDefinition.Text -> BlockCode(listOf("$property ${if (condition.isEqual) "==" else "!="} ${TextAndToggleValueCode.text(condition.value, scope)}"), managers = managers)
            is ConditionDefinition.Toggle -> BlockCode(
                lines = listOf(
                    when (val isOn = condition.isOn) {
                        is ToggleValue.Fixed -> if (isOn.isOn) "$property" else "!$property"
                        is ToggleValue.Property -> "$property == ${TextAndToggleValueCode.toggle(isOn, scope)}"
                    },
                ),
                managers = managers,
            )
            is ConditionDefinition.NumberList -> BlockCode(listOf((if (condition.isHeld) "" else "!") + ListCode.holds(checkNotNull(property), condition.value, scope)), managers = managers)
            is ConditionDefinition.TextList -> BlockCode(listOf((if (condition.isHeld) "" else "!") + "$property.contains(${TextAndToggleValueCode.text(condition.value, scope)})"), managers = managers)
            is ConditionDefinition.ListCount -> BlockCode(listOf("$property.size.toFloat() ${condition.comparison.operator} ${NumberValueCode.float(condition.value, scope)}"), managers = managers)
            is ConditionDefinition.KeyHeld -> KeyValueCode.key(condition.key, scope)?.let { key ->
                BlockCode(
                    lines = listOf((if (condition.isHeld) "" else "!") + "$KEYBOARD_INPUT_MANAGER_FIELD.isKeyPressed($key)"),
                    needs = setOf(BlockNeed.KEYBOARD_INPUT_MANAGER),
                    imports = if (condition.key is KeyValue.Fixed) setOf(KEY_IMPORT) else emptySet(),
                )
            } ?: BlockCode(listOf((!condition.isHeld).toString()))
            is ConditionDefinition.Result -> BlockCode(listOf(CustomBlockCallCode.expressionOf(condition, scope)?.let { if (condition.isOn) it else "!$it" } ?: (!condition.isOn).toString()))
            is ConditionDefinition.Velocity -> BlockCode(
                lines = listOf("velocity.${if (condition.axis == Axis.HORIZONTAL) "x" else "y"} ${condition.comparison.operator} ${NumberValueCode.sceneUnit(condition.value, scope)}"),
                needs = setOf(BlockNeed.MOVEMENT),
            )
            is ConditionDefinition.Distance -> when (val type = condition.actorType) {
                is ActorTypeValue.Fixed -> type.name.takeIf { scope.actorTypeOf(it) != null }?.let(::stringLiteral)
                is ActorTypeValue.Property -> ActorTypeValueCode.nameExpression(type, scope)
            }?.let { name ->
                BlockCode(
                    lines = listOf("${ActorTypeValueCode.distanceCall(name, "this")} ${condition.comparison.operator} ${NumberValueCode.float(condition.value, scope)}"),
                    needs = ActorTypeValueCode.needs,
                )
            } ?: BlockCode(listOf("false"))
            is ConditionDefinition.ActorCount -> if (condition.actorType in scope.actorTypeNames) {
                // A Manager type runs before the first Scene is loaded, when a type having no Actors yet says nothing.
                val isSceneThere = if (scope.kind == BlockTypeKind.MANAGER) "${BlockCodeGenerator.SCENES_FIELD}.${SceneLoadingCode.SCENE_THERE_FIELD} && " else ""
                BlockCode(
                    lines = listOf("$isSceneThere${ActorCountCode.countOf(condition.actorType)}.toFloat() ${condition.comparison.operator} ${NumberValueCode.float(condition.value, scope)}"),
                    needs = setOf(BlockNeed.SCENES),
                )
            } else {
                BlockCode(listOf("false"))
            }
            is ConditionDefinition.CanSee -> SightCode.condition(condition, scope)
            is ConditionDefinition.Compare -> BlockCode(listOf("${NumberValueCode.float(condition.value, scope)} ${condition.comparison.operator} ${NumberValueCode.float(condition.to, scope)}"))
            is ConditionDefinition.Chance -> BlockCode(listOf("${ManagerTypeCodeGenerator.WIRING_NAME}.${ManagerTypeCodeGenerator.RANDOM_FIELD}.nextFloat() * 100f < ${NumberValueCode.float(condition.percent, scope)}"))
            is ConditionDefinition.Paused -> BlockCode(listOf((if (condition.isPaused) "!" else "") + "$STATE_MANAGER_FIELD.isRunning.value"), needs = setOf(BlockNeed.STATE_MANAGER))
            is ConditionDefinition.InState -> BlockCode(listOf(stateCheckOf(condition, scope)), needs = setOfNotNull(BlockNeed.CAST.takeIf { CastCode.isMember(condition.actorType, scope) }))
            is ConditionDefinition.Conversation -> ConversationBlockCode.condition(condition, scope)
            is ConditionDefinition.Beat -> StorylineCode.condition(condition, scope)
            is ConditionDefinition.SavedGame -> SavingCode.condition(condition)
            is ConditionDefinition.CastMember -> CastCode.condition(condition, scope)
            is ConditionDefinition.LostActor -> MovingCode.lostActorConditionOf(condition)
            is ConditionDefinition.Combined -> combinedOf(condition, scope)
        }
    }

    /**
     * [condition] on the Actor itself, or on the other Actor, which is in none of the states of [ConditionDefinition.InState.actorType]
     * while it is of another type, as it always is where it can't be of it; `false` for a type that isn't a block-built one
     * (deleted, or converted to code) and for a state the type checked doesn't have.
     */
    private fun stateCheckOf(condition: ConditionDefinition.InState, scope: BlockScope): String {
        val operator = if (condition.isIn) "==" else "!="
        val actorType = condition.actorType ?: return if (condition.state in scope.stateNames) {
            "${StateNaming.CURRENT_STATE_FIELD} $operator ${StateNaming.constantOf(condition.state)}"
        } else {
            "false"
        }
        val family = scope.family
        if (CastCode.isMember(actorType, scope)) return memberStateCheckOf(condition, actorType, checkNotNull(family), scope)
        if (actorType !in scope.actorTypeNames) return "false"
        if (family == null || !scope.canOtherBe(actorType)) return (!condition.isIn).toString()
        if (condition.state !in family.statesOf(actorType)) return "false"
        val state = "${OtherActorCode.OTHER}.${StateNaming.CURRENT_STATE_FIELD}"
        val constant = "${scope.classOf(family.rootOf(actorType))}.${StateNaming.constantOf(condition.state)}"
        return if (scope.isOtherAlways(actorType)) {
            "$state $operator $constant"
        } else {
            (if (condition.isIn) "" else "!") + "(${OtherActorCode.OTHER} is ${scope.classOf(actorType)} && $state == $constant)"
        }
    }

    /**
     * [condition] on the member of the cast called [member], wherever it is.
     */
    private fun memberStateCheckOf(condition: ConditionDefinition.InState, member: String, family: ActorTypeFamily, scope: BlockScope): String {
        val actorType = checkNotNull(scope.actorTypeOf(member))
        if (condition.state !in family.statesOf(actorType)) return "false"
        val constant = "${scope.classOf(family.rootOf(actorType))}.${StateNaming.constantOf(condition.state)}"
        return CastCode.readingMember(member, scope, absent = "false", "it[0].${StateNaming.CURRENT_STATE_FIELD} ${if (condition.isIn) "==" else "!="} $constant")
    }
}
