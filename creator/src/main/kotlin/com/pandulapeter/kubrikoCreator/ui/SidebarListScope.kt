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

import androidx.compose.foundation.lazy.LazyItemScope
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider

/**
 * What the sidebar's list is built in: [list], with every row the arrow keys stop at gathered beside its item ([rows]),
 * since the rows come from many trees and headers that know nothing of each other.
 *
 * @param tree What opens and closes the rows; none of them does while the sidebar is filtered.
 */
internal class SidebarListScope(
    private val list: LazyListScope,
    private val tree: SidebarTree,
) {
    private val gathered = ArrayList<() -> List<SidebarRow>>()
    private var count = 0

    /**
     * The rows in the order they are listed, worked out only once they are asked for: building the list again for a
     * selection puts no keys together for thousands of Kotlin files.
     */
    val rows: Lazy<List<SidebarRow>> = lazy(LazyThreadSafetyMode.NONE) { gathered.flatMap { it() } }

    /**
     * An item the arrow keys pass over.
     */
    fun passedOver(key: String, content: @Composable LazyItemScope.() -> Unit) {
        list.item(key = key, content = content)
        count++
    }

    /**
     * A row of the key [key], held by the one of [parent], which [treeKey] opens and closes, if anything does.
     */
    fun row(key: String, parent: String?, treeKey: String? = null, content: @Composable LazyItemScope.() -> Unit) {
        val index = count++
        val openingKey = treeKey.takeUnless { tree.isFiltering }
        val isExpanded = openingKey != null && tree.isExpanded(openingKey)
        gathered += { listOf(SidebarRow(key, parent, index, openingKey, isExpanded)) }
        list.item(key = key) { CompositionLocalProvider(LocalSidebarRowKey provides key) { content() } }
    }

    /**
     * The [items] of a tree under the row of [parent], each [depthOf] levels in, and those holding others opened and
     * closed by their [treeKeyOf].
     */
    fun <T> treeRows(
        items: List<T>,
        parent: String?,
        key: (T) -> String,
        depthOf: (T) -> Int,
        treeKeyOf: (T) -> String?,
        content: @Composable LazyItemScope.(T) -> Unit,
    ) {
        val start = count
        count += items.size
        gathered += { sidebarTreeRows(items, parent, start, key, depthOf) { item -> treeKeyOf(item).takeUnless { tree.isFiltering }?.let { it to tree.isExpanded(it) } } }
        list.items(count = items.size, key = { key(items[it]) }) { index ->
            val item = items[index]
            CompositionLocalProvider(LocalSidebarRowKey provides key(item)) { content(item) }
        }
    }
}

/**
 * The rows of the [items] of a tree listed from [start] on, each held by the nearest one above it that is a level higher,
 * and those at the top by [parent].
 *
 * @param openingOf What opens and closes an item, and whether it is open now, or null if nothing does.
 */
internal fun <T> sidebarTreeRows(
    items: List<T>,
    parent: String?,
    start: Int,
    key: (T) -> String,
    depthOf: (T) -> Int,
    openingOf: (T) -> Pair<String, Boolean>?,
): List<SidebarRow> {
    val holders = ArrayList<String>()
    return items.mapIndexed { index, item ->
        while (holders.size > depthOf(item)) holders.removeAt(holders.lastIndex)
        val opening = openingOf(item)
        SidebarRow(key(item), holders.lastOrNull() ?: parent, start + index, opening?.first, opening?.second == true).also { holders += it.key }
    }
}
