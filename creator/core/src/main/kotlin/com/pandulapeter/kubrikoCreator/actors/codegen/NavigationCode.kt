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
import com.pandulapeter.kubrikoCreator.actors.GeneratedNames
import com.pandulapeter.kubrikoCreator.actors.MovingBlock
import com.pandulapeter.kubrikoCreator.project.KubrikoBuildFiles

/**
 * How the moving Blocks that go to a place take a solid Actor around the other solid ones, through `GeneratedNavigation`
 * (`codegen/GeneratedNavigation.kt` among the resources, which Creator's own tests compile and run), which only a project
 * with such an Actor gets, since it needs the navigation plugin. There every solid Actor is in the way of the others'
 * routes.
 */
internal object NavigationCode {
    const val NAME = GeneratedNames.NAVIGATION
    const val OBSTACLE = "$NAME.Obstacle"
    const val MANAGER = "com.pandulapeter.kubriko.navigation.NavigationManager"
    private const val FIELD = "_navigation"
    const val ENTER_LINE = "        $FIELD.enter(kubriko)"
    const val IS_AT_END = "$FIELD.isAtEnd"

    /**
     * The first Kubriko release with the navigation plugin.
     */
    private const val SINCE = "0.10.0"

    /**
     * Whether a project on [kubrikoVersion] (null when its build doesn't say) can have the plugin; one that can't be told is
     * taken to, since Creator raises the projects it opens to its own Kubriko.
     */
    fun isIn(kubrikoVersion: String?) = kubrikoVersion == null || KubrikoBuildFiles.compareVersions(kubrikoVersion, SINCE) >= 0

    /**
     * Whether [block] goes to a place, around what is in the way. Keeping away doesn't, since it has no place to get to.
     */
    fun goesAround(block: BlockDefinition) = block is MovingBlock.WalkTo || block is MovingBlock.Follow || block is MovingBlock.Wander || block is MovingBlock.Patrol

    /**
     * Where the Actor goes straight to now on its way to [x] and [y].
     */
    fun nextOf(x: String, y: String) = "$FIELD.next(this, $x, $y, speed, deltaTimeInMilliseconds)"

    /**
     * Whether the Actor fits at [x] and [y].
     */
    fun fitsAt(x: String, y: String) = "$FIELD.fits(this, $x, $y)"

    /**
     * Keeps the ways of the Actor inside these edges.
     */
    fun stayInside(left: String, top: String, right: String, bottom: String) = "$FIELD.stayInside($left, $top, $right, $bottom)"

    fun StringBuilder.appendMembers(visibility: String) {
        appendLine()
        appendLine("    /**")
        appendLine("     * What the Actor keeps for walking around others.")
        appendLine("     */")
        appendLine("    $visibility val $FIELD = $NAME.Walker()")
    }

    /**
     * The object's file, in the generated package of [packageName].
     */
    fun generate(packageName: String) = GeneratedFile.fromResource(NAME, packageName)
}
