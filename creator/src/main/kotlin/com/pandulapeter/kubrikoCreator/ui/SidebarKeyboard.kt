/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.ui

import androidx.compose.ui.input.key.Key

/**
 * A row of the sidebar the arrow keys stop at: every one but the fields naming something and what only says that nothing
 * was found.
 *
 * @param key The key of its item in the sidebar's list.
 * @param parent The key of the row holding it, or null at the top.
 * @param index Where its item is in the sidebar's list, among what the keys don't stop at too.
 * @param treeKey What opens and closes it in the [SidebarTree], or null for a row that does neither now.
 */
internal data class SidebarRow(
    val key: String,
    val parent: String?,
    val index: Int,
    val treeKey: String? = null,
    val isExpanded: Boolean = false,
)

/**
 * A key that walks the sidebar's rows.
 */
internal enum class SidebarMove(private val key: Key) {
    UP(Key.DirectionUp),
    DOWN(Key.DirectionDown),
    HOME(Key.MoveHome),
    END(Key.MoveEnd),
    LEFT(Key.DirectionLeft),
    RIGHT(Key.DirectionRight),
    ;

    companion object {
        fun of(key: Key) = entries.firstOrNull { it.key == key }
    }
}

/**
 * What a [SidebarMove] does: goes to another row, or opens or closes the one it is at.
 */
internal sealed interface SidebarStep {

    data class GoTo(val row: SidebarRow) : SidebarStep

    data class Toggle(val treeKey: String) : SidebarStep
}

/**
 * What [move] does from the row of the key [current] among these, the rows as the sidebar lists them: Left closes an open
 * row and goes from any other to the one holding it, and Right opens a closed row and goes from an open one to the first
 * in it. Null where there is nothing further that way, and the first row when [current] isn't among them.
 */
internal fun List<SidebarRow>.step(current: String?, move: SidebarMove): SidebarStep? {
    val position = indexOfFirst { it.key == current }
    val row = getOrNull(position) ?: return firstOrNull()?.let(SidebarStep::GoTo)
    return when (move) {
        SidebarMove.UP -> getOrNull(position - 1)
        SidebarMove.DOWN -> getOrNull(position + 1)
        SidebarMove.HOME -> first()
        SidebarMove.END -> last()
        SidebarMove.LEFT -> if (row.treeKey != null && row.isExpanded) return SidebarStep.Toggle(row.treeKey) else firstOrNull { it.key == row.parent }
        SidebarMove.RIGHT -> if (row.treeKey != null && !row.isExpanded) return SidebarStep.Toggle(row.treeKey) else getOrNull(position + 1)?.takeIf { it.parent == row.key }
    }?.takeIf { it != row }?.let(SidebarStep::GoTo)
}

/**
 * The row to go on from once the one the keys were at is gone from these: the nearest of those holding it, [ancestors],
 * that was closed over it, or else the one now at its [position] (the next one of a list it was deleted from), or the
 * last.
 */
internal fun List<SidebarRow>.closestTo(ancestors: List<String>, position: Int): SidebarRow? =
    ancestors.firstNotNullOfOrNull { ancestor -> firstOrNull { it.key == ancestor && it.treeKey != null && !it.isExpanded } } ?: getOrNull(position) ?: lastOrNull()

/**
 * The keys of the rows holding [row], the nearest first.
 */
internal fun List<SidebarRow>.ancestorsOf(row: SidebarRow): List<String> = generateSequence(row.parent) { parent -> firstOrNull { it.key == parent }?.parent }.toList()
