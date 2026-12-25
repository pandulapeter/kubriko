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
import com.pandulapeter.kubrikoCreator.actors.BlockTypeDefinition
import com.pandulapeter.kubrikoCreator.actors.NumberValue
import com.pandulapeter.kubrikoCreator.actors.StateNaming
import com.pandulapeter.kubrikoCreator.actors.numberValues

/**
 * How long an Actor has been in its state, in milliseconds: a field of the class declaring the states, counted in its
 * update and started again by every switch, only in a family where a rule keeps a state for a minimum time ([RuleCode]) or
 * a Block reads it ([NumberValue.TimeInState]), on its own Actor or on the other Actor, so other families stay as they are.
 */
internal object TimeInStateCode {
    const val FIELD = "_timeInState"
    /**
     * The first line of the update, before anything that may switch the state, so a state entered this frame reads 0 for
     * the rest of it.
     */
    const val COUNT_LINE = "$FIELD += deltaTimeInMilliseconds"
    const val RESET_LINE = "$FIELD = 0L"

    /**
     * The topmost types of the families whose time in their state a Block of [types] reads, of those in [family].
     */
    fun timedFamiliesOf(types: List<BlockTypeDefinition>, family: ActorTypeFamily): Set<String> = buildSet {
        types.forEach { type ->
            type.events.forEach { event ->
                event.blocks.forEach { block ->
                    block.numberValues.forEach { value ->
                        if (value is NumberValue.TimeInState) {
                            (value.actorType ?: type.name.takeIf { type is ActorTypeDefinition })?.let(family::actorTypeOf)?.let { add(family.rootOf(it)) }
                        }
                    }
                }
            }
        }
    }

    /**
     * The field, which other classes read and only the class declaring it changes.
     */
    fun StringBuilder.appendField() {
        appendLine()
        appendLine("    /**")
        appendLine("     * How long the Actor has been in its state, in milliseconds.")
        appendLine("     */")
        appendLine("    var $FIELD = 0L")
        appendLine("        private set")
    }

    /**
     * [value] in seconds as one operand: 0 for an Actor type without states, for a member of the cast that isn't here, and for another Actor that isn't of the type
     * the value names, or can't be here.
     */
    fun float(value: NumberValue.TimeInState, scope: BlockScope): String {
        val actorType = value.actorType ?: return if (scope.stateNames.isEmpty()) "0f" else "($FIELD / 1000f)"
        val family = scope.family
        if (family != null && CastCode.isMember(actorType, scope)) {
            if (family.familyStatesOf(checkNotNull(scope.actorTypeOf(actorType))).none(StateNaming::isValid)) return "0f"
            return "(${CastCode.readingMember(actorType, scope, absent = "0f", "it[0].$FIELD / 1000f")})"
        }
        if (family == null || !scope.canOtherBe(actorType) || family.familyStatesOf(actorType).none(StateNaming::isValid)) return "0f"
        val time = "${OtherActorCode.OTHER}.$FIELD / 1000f"
        return if (scope.isOtherAlways(actorType)) "($time)" else "(if (${OtherActorCode.OTHER} is ${scope.classOf(actorType)}) $time else 0f)"
    }
}
