/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.actors.sentences

import com.pandulapeter.kubrikoCreator.actors.ActorTypeValue
import com.pandulapeter.kubrikoCreator.actors.Axis
import com.pandulapeter.kubrikoCreator.actors.BlockScope
import com.pandulapeter.kubrikoCreator.actors.BlockTypeKind
import com.pandulapeter.kubrikoCreator.actors.CastCheck
import com.pandulapeter.kubrikoCreator.actors.Comparison
import com.pandulapeter.kubrikoCreator.actors.ConditionDefinition
import com.pandulapeter.kubrikoCreator.actors.CustomBlockResult
import com.pandulapeter.kubrikoCreator.actors.KeyChoice
import com.pandulapeter.kubrikoCreator.actors.KeyValue
import com.pandulapeter.kubrikoCreator.actors.NumberValue
import com.pandulapeter.kubrikoCreator.actors.PropertyKind
import com.pandulapeter.kubrikoCreator.actors.TextValue
import com.pandulapeter.kubrikoCreator.actors.ToggleValue

/**
 * Reads what if Blocks check, as [ConditionWording] words it.
 */
internal class ConditionForms(
    private val scope: BlockScope,
    private val values: ValueForms,
) {
    private val textProperty = values.property(PropertyKind.TEXT)
    private val toggleProperty = values.property(PropertyKind.TOGGLE)
    private val aToggle = values.defaultProperty(PropertyKind.TOGGLE)
    private val state = NameRule(scope.stateNames.map { it to it } + (UNCHOSEN to ""))
    private val otherState = NameRule(scope.actorTypeNames.flatMap { scope.family?.statesOf(it).orEmpty() }.distinct().map { it to it } + (UNCHOSEN to ""))

    val condition: SentenceRule<ConditionDefinition> = later { conditions }

    private val conditions: SentenceRule<ConditionDefinition> by lazy {
        val single = anyOf(anyOf(comparisons()), anyOf(properties()), anyOf(others()), anyOf(cast()), StoryForms(scope).conditions, ConversationForms(scope, values).conditions, sight(), form(ConditionPhrase.GROUPED, condition or ConditionDefinition.Combined()) { it })
        anyOf(
            single,
            ListRule(single, isAll = true, minimum = 2).map { ConditionDefinition.Combined(it, isAll = true) },
            ListRule(single, isAll = false, minimum = 2).map { ConditionDefinition.Combined(it, isAll = false) },
            form(ConditionPhrase.NOTHING) { ConditionDefinition.Combined(emptyList()) },
        )
    }

    /**
     * What a comparison is about, which says what kind of condition it is.
     */
    private fun interface Checked {
        fun with(comparison: Comparison, value: NumberValue): ConditionDefinition
    }

    /**
     * What compares two numbers, in words or as `hp < 3`, each as the condition that is about what it checks.
     */
    private fun comparisons(): List<SentenceRule<ConditionDefinition>> {
        val checked: SentenceRule<Checked> = anyOf(
            values.property(PropertyKind.NUMBER).map { of -> Checked { comparison, value -> ConditionDefinition.Number(of.name, comparison, value, of.owner) } },
            values.listCount.map { of -> Checked { comparison, value -> ConditionDefinition.ListCount(of.name, comparison, value, of.owner) } },
            form(ValuePhrase.HORIZONTAL_VELOCITY) { Checked { comparison, value -> ConditionDefinition.Velocity(Axis.HORIZONTAL, comparison, value) } },
            form(ValuePhrase.VERTICAL_VELOCITY) { Checked { comparison, value -> ConditionDefinition.Velocity(Axis.VERTICAL, comparison, value) } },
            form(ValuePhrase.ACTOR_COUNT, values.typeName or "") { type -> Checked { comparison, value -> ConditionDefinition.ActorCount(type, comparison, value) } },
            form(ValuePhrase.DISTANCE, values.actorType or ActorTypeValue.Fixed("")) { type -> Checked { comparison, value -> ConditionDefinition.Distance(type, comparison, value) } },
            values.aboutCast(form(ValuePhrase.DISTANCE_TO, values.castName or "") { member -> Checked { comparison, value -> ConditionDefinition.Distance(ActorTypeValue.Fixed(member), comparison, value) } }),
            values.number.map { number ->
                if (number is NumberValue.Property || number is NumberValue.Count || (number as? NumberValue.DistanceTo)?.actorType != null) null else Checked { comparison, value -> ConditionDefinition.Compare(number, comparison, value) }
            },
        )
        val aNumber = values.defaultProperty(PropertyKind.NUMBER).let { of -> Checked { comparison, value -> ConditionDefinition.Number(of.name, comparison, value, of.owner) } }
        return Comparison.entries.flatMap { comparison ->
            (listOf(comparison.wording.english) + symbolsOf(comparison).map { "%1\$s $it %2\$s" }).map { text ->
                form(text, checked or aNumber, values.number or NumberValue.Fixed(0f)) { check, value -> check.with(comparison, value) }
            }
        }
    }

    private fun symbolsOf(comparison: Comparison) = when (comparison) {
        Comparison.LESS -> listOf("<")
        Comparison.LESS_OR_EQUAL -> listOf("<=", "≤")
        Comparison.EQUAL -> listOf("=", "==")
        Comparison.NOT_EQUAL -> listOf("!=", "≠")
        Comparison.GREATER_OR_EQUAL -> listOf(">=", "≥")
        Comparison.GREATER -> listOf(">")
    }

    private fun properties(): List<SentenceRule<ConditionDefinition>> {
        val numbers = values.property(PropertyKind.NUMBER_LIST) or values.defaultProperty(PropertyKind.NUMBER_LIST)
        val texts = values.property(PropertyKind.TEXT_LIST) or values.defaultProperty(PropertyKind.TEXT_LIST)
        val aText = values.defaultProperty(PropertyKind.TEXT)
        val number = values.number or NumberValue.Fixed(0f)
        val text = values.text or TextValue.Fixed("")
        return listOf(
            form(ConditionPhrase.SAME, textProperty or aText, text) { of, value -> ConditionDefinition.Text(of.name, value, isEqual = true, of.owner) },
            form(ConditionPhrase.NOT_SAME, textProperty or aText, text) { of, value -> ConditionDefinition.Text(of.name, value, isEqual = false, of.owner) },
            form(ConditionPhrase.ON, toggleProperty or aToggle) { ConditionDefinition.Toggle(it.name, ToggleValue.Fixed(true), it.owner) },
            form(ConditionPhrase.OFF, toggleProperty or aToggle) { ConditionDefinition.Toggle(it.name, ToggleValue.Fixed(false), it.owner) },
            form(ConditionPhrase.ALIKE, toggleProperty or aToggle, toggleProperty or aToggle) { of, value -> ConditionDefinition.Toggle(of.name, ToggleValue.Property(value.name, value.owner), of.owner) },
            form(ConditionPhrase.HOLDS, numbers, number) { of, value -> ConditionDefinition.NumberList(of.name, value, isHeld = true, of.owner) },
            form(ConditionPhrase.HOLDS_NOT, numbers, number) { of, value -> ConditionDefinition.NumberList(of.name, value, isHeld = false, of.owner) },
            form(ConditionPhrase.HOLDS, texts, text) { of, value -> ConditionDefinition.TextList(of.name, value, isHeld = true, of.owner) },
            form(ConditionPhrase.HOLDS_NOT, texts, text) { of, value -> ConditionDefinition.TextList(of.name, value, isHeld = false, of.owner) },
        )
    }

    private fun others(): List<SentenceRule<ConditionDefinition>> {
        val key = values.key or KeyValue.Fixed(KeyChoice.SPACE)
        val result = values.resultOf(CustomBlockResult.TOGGLE) { ConditionDefinition.Result(it.block, it.manager, it.arguments) }
        val named = result.map { it to (scope.customBlockCalledBy(it)?.sentence != null) }
        return listOf(
            form(ConditionPhrase.HELD, key) { ConditionDefinition.KeyHeld(it, isHeld = true) },
            form(ConditionPhrase.NOT_HELD, key) { ConditionDefinition.KeyHeld(it, isHeld = false) },
            form(ConditionPhrase.CHANCE, values.number or NumberValue.Fixed(50f)) { ConditionDefinition.Chance(it) },
            form(ConditionPhrase.PAUSED) { ConditionDefinition.Paused(isPaused = true) },
            form(ConditionPhrase.GAME_SAVED) { ConditionDefinition.SavedGame(isThere = true) },
            form(ConditionPhrase.GAME_NOT_SAVED) { ConditionDefinition.SavedGame(isThere = false) },
            form(ConditionPhrase.NOT_PAUSED) { ConditionDefinition.Paused(isPaused = false) },
            form(ConditionPhrase.LOST) { ConditionDefinition.LostActor(isLost = true) },
            form(ConditionPhrase.NOT_LOST) { ConditionDefinition.LostActor(isLost = false) },
            form(ConditionPhrase.IN_STATE, state or "") { ConditionDefinition.InState(it, isIn = true) },
            form(ConditionPhrase.NOT_IN_STATE, state or "") { ConditionDefinition.InState(it, isIn = false) },
            values.aboutOther(form(ConditionPhrase.OTHER_IN_STATE, values.otherTypeName or "", otherState or "") { type, state -> ConditionDefinition.InState(state, isIn = true, type) }),
            values.aboutOther(form(ConditionPhrase.OTHER_NOT_IN_STATE, values.otherTypeName or "", otherState or "") { type, state -> ConditionDefinition.InState(state, isIn = false, type) }),
            values.aboutCast(form(ConditionPhrase.MEMBER_IN_STATE, values.castName or "", otherState or "") { member, state -> ConditionDefinition.InState(state, isIn = true, member) }),
            values.aboutCast(form(ConditionPhrase.MEMBER_NOT_IN_STATE, values.castName or "", otherState or "") { member, state -> ConditionDefinition.InState(state, isIn = false, member) }),
            named.map { (read, hasSentence) -> read.takeIf { hasSentence } },
            form(ConditionPhrase.NOT_SO, named or null) { read -> read?.takeIf { it.second }?.first?.copy(isOn = false) },
            form(ConditionPhrase.ON, named or null) { read -> read?.takeIf { !it.second }?.first },
            form(ConditionPhrase.OFF, named or null) { read -> read?.takeIf { !it.second }?.first?.copy(isOn = false) },
        )
    }

    /**
     * What is checked about a member of the cast. It is offered only where it can be asked, but a sentence that says it is read anywhere.
     */
    private fun cast(): List<SentenceRule<ConditionDefinition>> = CastCheck.entries.flatMap { check ->
        val canBeAsked = scope.cast.isNotEmpty() && when (check) {
            CastCheck.HERE, CastCheck.GONE -> true
            CastCheck.THIS_ACTOR -> scope.kind == BlockTypeKind.ACTOR
            CastCheck.OTHER_ACTOR -> scope.otherActor != null
        }
        listOf(true, false).map { isSo ->
            form(check.wording(isSo), values.castNameOrNone or "") { ConditionDefinition.CastMember(it, check, isSo) }.let { if (canBeAsked) it else it.onlyWhole() }
        }
    }

    private fun sight(): SentenceRule<ConditionDefinition> {
        val type = values.typeName or ""
        val distance = values.number or NumberValue.Fixed(300f)
        val seen = anyOf(
            form(ConditionPhrase.CAN_SEE, type, distance) { actorType, within -> ConditionDefinition.CanSee(actorType, within) },
            form(ConditionPhrase.CAN_SEE_ANGLE, type, distance, values.number or NumberValue.Fixed(90f), values.number or NumberValue.Fixed(0f)) { actorType, within, angle, facing -> ConditionDefinition.CanSee(actorType, within, angle, facing) },
            values.aboutCast(form(ConditionPhrase.CAN_SEE_MEMBER, values.castName or "", distance) { member, within -> ConditionDefinition.CanSee(member, within) }),
            values.aboutCast(
                form(ConditionPhrase.CAN_SEE_MEMBER_ANGLE, values.castName or "", distance, values.number or NumberValue.Fixed(90f), values.number or NumberValue.Fixed(0f)) { member, within, angle, facing -> ConditionDefinition.CanSee(member, within, angle, facing) },
            ),
        )
        return anyOf(seen, form(ConditionPhrase.SIGHT_BLOCKED, seen or ConditionDefinition.CanSee(), ListRule(values.typeName, isAll = false, minimum = 1) or emptyList()) { sight, blockers -> sight.copy(blockedBy = blockers) })
    }
}
