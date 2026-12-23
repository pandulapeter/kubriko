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

import com.pandulapeter.kubrikoCreator.actors.AnimatedValue
import com.pandulapeter.kubrikoCreator.actors.BlockDefinition
import com.pandulapeter.kubrikoCreator.actors.EventDefinition
import com.pandulapeter.kubrikoCreator.actors.GeneratedNames
import com.pandulapeter.kubrikoCreator.actors.MovingBlock
import com.pandulapeter.kubrikoCreator.actors.codegen.BlockCodeGenerator.REMOVED_FIELD

/**
 * Solid Actors ([com.pandulapeter.kubrikoCreator.actors.ActorTypeDefinition.isSolid]), through `GeneratedSolids`
 * (`codegen/GeneratedSolids.kt` among the resources, with `GeneratedSolidGrid.kt`, which Creator's own tests compile and
 * run), which only a project that has some gets, since it needs the collision plugin. Their update moves them by the step it lets them take, and runs the
 * collision Events of what stopped them last, which the collision plugin can't, since they never overlap.
 */
internal object SolidCode {
    const val NAME = GeneratedNames.SOLIDS
    const val INTERFACE = "$NAME.Solid"
    const val COLLIDE_FUNCTION = "_collideWith"
    private const val FIELD = "_solid"
    private const val IN_THE_WAY_FIELD = "_isInTheWay"
    private const val CAN_MOVE_LINE = "    override val _canMove get() = true"

    /**
     * What moves a solid Actor by its velocity, as far as the others let it.
     */
    const val MOVEMENT_LINE = "        body.position += $FIELD.step(this, velocity, deltaTimeInMilliseconds.coerceAtMost(${ActorClassCode.MAXIMUM_MOVEMENT_DELTA_IN_MILLISECONDS}) / 1000f)"
    const val FINISH_LINE = "        $FIELD.finish(this)"
    const val ENTER_LINE = "        $FIELD.enter(kubriko)"

    /**
     * Whether a collision the plugin found is only two solid Actors touching, whose Events [FINISH_LINE] runs.
     */
    const val ONLY_TOUCHES = "$FIELD.onlyTouches(this, other)"

    /**
     * The members making the class a `Solid`, for a type of its own that [canMove], or a family's base class, whose members
     * say what differs themselves ([appendOverrides]).
     */
    fun StringBuilder.appendMembers(isFamilyRoot: Boolean, canMove: Boolean) {
        appendLine()
        appendLine("    /**")
        appendLine("     * What the Actor keeps for being solid.")
        appendLine("     */")
        appendLine("    ${if (isFamilyRoot) "final " else ""}override val $FIELD = $NAME.Body()")
        appendLine("    override val $IN_THE_WAY_FIELD get() = !$REMOVED_FIELD")
        if (!isFamilyRoot && canMove) appendLine(CAN_MOVE_LINE)
    }

    /**
     * What the final class of a type in a family with solid Actors says of its own.
     */
    fun StringBuilder.appendOverrides(isSolid: Boolean, canMove: Boolean) {
        if (!isSolid) appendLine("    override val $IN_THE_WAY_FIELD get() = false")
        if (isSolid && canMove) appendLine(CAN_MOVE_LINE)
    }

    /**
     * Whether anything moves the Actors of [name]: their own Blocks or those they inherit, their hand-written parent as it
     * updates or hears input, or the Blocks of others. A wall that nothing moves isn't pushed out of what overlaps it.
     */
    fun canMove(name: String, project: GeneratedFamilies): Boolean {
        val family = project.family
        return project.actedOn.actsOn(name).any { it == ActedOnTypes.Act.MOVE || it == ActedOnTypes.Act.JUMP } ||
            project.kotlinParentOf(family.rootOf(name))?.let { "update" in it.overrides || it.inputTraits.isNotEmpty() } == true ||
            (listOf(name) + family.ancestorsOf(name)).any { type -> family.definitionOf(type)?.events.orEmpty().any { movesItsActor(it, project) } }
    }

    private fun movesItsActor(event: EventDefinition, project: GeneratedFamilies) = event.kotlinBody || event.blocks.any { block ->
        when (block) {
            is BlockDefinition.Kotlin -> true
            is BlockDefinition.CallBlock -> project.words.any { it.qualifiedName == block.block }
            is BlockDefinition.Animate -> block.value is AnimatedValue.Position
            is BlockDefinition.SetVelocity -> !block.onOther
            is BlockDefinition.AddToVelocity -> !block.onOther
            is BlockDefinition.MoveInDirection -> !block.onOther
            is BlockDefinition.JumpTo -> !block.onOther
            is BlockDefinition.MoveWithKeys, is BlockDefinition.MoveTowardsNearest, is BlockDefinition.MoveTowardsOther,
            is MovingBlock.WalkTo, is MovingBlock.Follow, is MovingBlock.KeepAway, is MovingBlock.Wander, is MovingBlock.Patrol,
            -> true
            else -> false
        }
    }

    /**
     * The class's file, in the generated package of [packageName]. Every solid Actor is in the way of those that go around if any
     * [goesAround], those of types converted to code before one did too; otherwise the project may not have the plugin for it.
     */
    fun generate(packageName: String, goesAround: Boolean) = GeneratedFile.fromResources(NAME, GeneratedNames.SOLID_GRID, packageName) { text ->
        if (goesAround) text else OBSTACLE_LINES.entries.fold(text) { changed, (line, replacement) ->
            check(line in changed) { "$NAME.kt has no line \"${line.trim()}\"." }
            changed.replace(line, replacement)
        }
    }

    /**
     * The lines only a project with the navigation plugin can have, with what the others get for them.
     */
    private val OBSTACLE_LINES = mapOf(
        "        com.pandulapeter.kubriko.navigation.NavigationObstacle {\n" to "        Collidable {\n",
        "        override val isNavigationObstacle: Boolean get() = _isInTheWay\n" to "",
    )
}
