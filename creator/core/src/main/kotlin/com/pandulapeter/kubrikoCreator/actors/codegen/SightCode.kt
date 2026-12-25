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
import com.pandulapeter.kubrikoCreator.actors.BlockTypeKind
import com.pandulapeter.kubrikoCreator.actors.ConditionDefinition
import com.pandulapeter.kubrikoCreator.actors.GeneratedNames
import com.pandulapeter.kubrikoCreator.actors.codegen.BlockCodeGenerator.REMOVED_FIELD

/**
 * Whether an Actor can see an Actor of a type ([ConditionDefinition.CanSee]), through `GeneratedSight`
 * (`codegen/GeneratedSight.kt` among the resources, which Creator's own tests compile and run): it goes through the seen
 * type's list ([ActorListsCode]) and, for each Actor near enough and within the angle, through each blocking type's, so
 * it allocates nothing and never looks through the whole Scene. Its text names nothing of the project's.
 */
internal object SightCode {
    const val NAME = GeneratedNames.SIGHT

    /**
     * [condition] as an expression: false in a Manager type, which sees nothing, and for a type that doesn't exist or isn't
     * chosen. A blocking type that doesn't exist blocks nothing.
     */
    fun condition(condition: ConditionDefinition.CanSee, scope: BlockScope): BlockCode {
        if (scope.kind != BlockTypeKind.ACTOR || scope.actorTypeOf(condition.actorType) == null) return BlockCode(listOf("false"))
        val blockers = condition.blockedBy.distinct().filter { it in scope.actorTypeNames }
        val isBlocked = blockers.joinToString(" || ") { blocker ->
            "$NAME.isBlocked(this, _target, ${ActorListsCode.of(scope.classOf(blocker))}) { _blocker -> _blocker.$REMOVED_FIELD }"
        }.ifEmpty { "false" }
        val numbers = listOf(condition.distance, condition.angle, condition.facing).joinToString { NumberValueCode.float(it, scope) }
        return BlockCode(
            lines = listOf("$NAME.canSee(this, ${CastCode.actorsOf(condition.actorType, scope)}, $numbers, { _actor -> _actor.$REMOVED_FIELD }) { _target -> $isBlocked }"),
            needs = setOf(BlockNeed.ACTOR_LISTS, CastCode.needOf(condition.actorType, scope)),
        )
    }

    /**
     * The object's file, in the generated package of [packageName].
     */
    fun generate(packageName: String) = GeneratedFile.fromResource(NAME, packageName)
}
