/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.commands.actorTypes

import com.pandulapeter.kubrikoCreator.actors.ActorTypeDefinition
import com.pandulapeter.kubrikoCreator.actors.BlockDefinition
import com.pandulapeter.kubrikoCreator.actors.EventDefinition
import com.pandulapeter.kubrikoCreator.actors.EventType
import com.pandulapeter.kubrikoCreator.actors.NameProblem
import com.pandulapeter.kubrikoCreator.actors.PlacementProblem
import com.pandulapeter.kubrikoCreator.commands.Invocation
import com.pandulapeter.kubrikoCreator.commands.Rejection
import com.pandulapeter.kubrikoCreator.commands.assertRoundTrip
import com.pandulapeter.kubrikoCreator.commands.commandContext
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull

class SetRuleGroupTest {
    private val animal = ActorTypeDefinition(
        name = "Animal",
        states = listOf("idle", "fleeing"),
        events = listOf(
            EventDefinition(EventType.DECIDE_STATE, group = "danger", blocks = listOf(BlockDefinition.SwitchState("fleeing"))),
            EventDefinition(EventType.EVERY_FRAME),
        ),
    )

    @Test
    fun aDecideTheStateEventsGroupIsSetAndPutBackByUndo() = runTest {
        val context = commandContext(animal)
        val after = context.assertRoundTrip(Invocation(SetRuleGroup, SetRuleGroup.Input("Animal", 0, "calm"))) { context.blockTypes!!.actorType("Animal")!!.events[0].group }
        assertEquals("calm", after)
        val none = context.assertRoundTrip(Invocation(SetRuleGroup, SetRuleGroup.Input("Animal", 0, null))) { context.blockTypes!!.actorType("Animal")!!.events[0].group }
        assertNull(none)
    }

    @Test
    fun onlyADecideTheStateEventTakesAGroupAFunctionCanBeNamedAfter() = runTest {
        val context = commandContext(animal)
        assertEquals(Rejection(PlacementProblem.RULE_GROUP_NOT_ALLOWED), Invocation(SetRuleGroup, SetRuleGroup.Input("Animal", 1, "calm")).validate(context))
        assertEquals(Rejection(NameProblem.RULE_GROUP_FIRST_CHARACTER), Invocation(SetRuleGroup, SetRuleGroup.Input("Animal", 0, "Calm")).validate(context))
        assertEquals(Rejection(NameProblem.RULE_GROUP_CHARACTERS), Invocation(SetRuleGroup, SetRuleGroup.Input("Animal", 0, "calm down")).validate(context))
        assertNotNull(Invocation(SetRuleGroup, SetRuleGroup.Input("Animal", 2, "calm")).validate(context))
        assertNull(Invocation(SetRuleGroup, SetRuleGroup.Input("Animal", 0, "calm2")).validate(context))
    }

    @Test
    fun anEventWrittenWholeTakesOnlyAGroupItsTypeAndNameAllow() = runTest {
        val context = commandContext(animal)
        assertEquals(Rejection(PlacementProblem.RULE_GROUP_NOT_ALLOWED), Invocation(AddEvent, AddEvent.Input("Animal", EventType.EVERY_FRAME, group = "calm")).validate(context))
        assertEquals(Rejection(NameProblem.RULE_GROUP_CHARACTERS), Invocation(AddEvent, AddEvent.Input("Animal", EventType.DECIDE_STATE, group = "calm down")).validate(context))
        val after = context.assertRoundTrip(Invocation(AddEvent, AddEvent.Input("Animal", EventType.DECIDE_STATE, group = "calm"))) { context.blockTypes!!.actorType("Animal")!!.events.map { it.group } }
        assertEquals(listOf("danger", null, "calm"), after)
    }
}
