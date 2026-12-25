/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.actors.store

import com.pandulapeter.kubrikoCreator.actors.DefinitionKind
import com.pandulapeter.kubrikoCreator.actors.DefinitionKindSamples
import com.pandulapeter.kubrikoCreator.actors.DefinitionKinds
import com.pandulapeter.kubrikoCreator.actors.DefinitionSets
import com.pandulapeter.kubrikoCreator.actors.FollowedType
import com.pandulapeter.kubrikoCreator.actors.NamedKind
import com.pandulapeter.kubrikoCreator.actors.ProjectCustomBlocks
import com.pandulapeter.kubrikoCreator.actors.renaming
import kotlin.test.Test
import kotlin.test.assertEquals

/**
 * What the definitions of every [DefinitionKind] are held to while they are changed.
 */
class DefinitionCollectionTest {

    @Test
    fun aRenamedDefinitionIsSavedBeforeItsOldFileIsDeleted() = DefinitionKinds.all.forEach { assertRenamed(it) }

    private fun <T : Any> assertRenamed(kind: DefinitionKind<T>) {
        val queued = mutableListOf<PendingWrite>()
        val name = DefinitionKindSamples.nameOf(kind)
        val renamed = DefinitionKindSamples.of(kind, "${name}Again")
        val collection = collectionOf(kind, listOf(DefinitionKindSamples.of(kind)), queued)
        collection.replace(put = listOf(renamed), delete = listOf(name))
        assertEquals(listOf(renamed), collection.all.value, "$kind")
        assertEquals(listOf(PendingWrite.SaveDefinition(kind, renamed), PendingWrite.DeleteDefinition(kind, name, newNames = setOf("${name}Again"))), queued, "$kind")
    }

    @Test
    fun oneRenamedOnlyInCapitalLettersIsMovedFirstAndNotDeleted() = DefinitionKinds.all.forEach { assertRenamedInCase(it) }

    private fun <T : Any> assertRenamedInCase(kind: DefinitionKind<T>) {
        val queued = mutableListOf<PendingWrite>()
        val name = DefinitionKindSamples.nameOf(kind)
        val newName = name.dropLast(1) + name.last().uppercase()
        val renamed = DefinitionKindSamples.of(kind, newName)
        val collection = collectionOf(kind, listOf(DefinitionKindSamples.of(kind)), queued)
        collection.replace(put = listOf(renamed), delete = listOf(name))
        assertEquals(listOf(renamed), collection.all.value, "$kind")
        assertEquals(listOf(PendingWrite.RenameDefinitionCase(kind, name, newName), PendingWrite.SaveDefinition(kind, renamed)), queued, "$kind")
    }

    @Test
    fun aRenamedDefinitionStaysInPlaceInAKindKeptInItsOwnOrder() = DefinitionKinds.all.forEach { assertRenamedInPlace(it) }

    private fun <T : Any> assertRenamedInPlace(kind: DefinitionKind<T>) {
        val name = DefinitionKindSamples.nameOf(kind)
        val (first, second, third, added) = listOf("${name}1", "${name}2", "${name}3", "${name}4").map { DefinitionKindSamples.of(kind, it) }
        val collection = collectionOf(kind, listOf(first, second), mutableListOf())
        collection.replace(put = listOf(third, added), delete = listOf("${name}1"))
        assertEquals(if (kind.keepsShownOrder) listOf(third, second, added) else listOf(second, third, added), collection.all.value, "$kind")
    }

    @Test
    fun aDefinitionReplacedByAnEqualOneIsNotSaved() = DefinitionKinds.all.forEach { assertSavedOnlyWhenChanged(it) }

    private fun <T : Any> assertSavedOnlyWhenChanged(kind: DefinitionKind<T>) {
        val queued = mutableListOf<PendingWrite>()
        val otherName = "${DefinitionKindSamples.nameOf(kind)}Other"
        val collection = collectionOf(kind, listOf(DefinitionKindSamples.of(kind), DefinitionKindSamples.of(kind, otherName)), queued)
        val changed = DefinitionKindSamples.of(kind, otherName, actorType = "Wall")
        collection.replace(put = listOf(DefinitionKindSamples.of(kind), changed), delete = emptyList())
        assertEquals(listOf(DefinitionKindSamples.of(kind), changed), collection.all.value, "$kind")
        assertEquals(listOf<PendingWrite>(PendingWrite.SaveDefinition(kind, changed)), queued, "$kind")
    }

    @Test
    fun onlyTheDefinitionsARenameChangesAreSaved() = DefinitionKinds.all.forEach { assertFollowed(it) }

    private fun <T : Any> assertFollowed(kind: DefinitionKind<T>) {
        val queued = mutableListOf<PendingWrite>()
        val otherName = "${DefinitionKindSamples.nameOf(kind)}Other"
        val collection = collectionOf(kind, listOf(DefinitionKindSamples.of(kind), DefinitionKindSamples.of(kind, otherName, actorType = "Wall")), queued)
        collection.mapNames(renaming(NamedKind.TYPE, "Ball", "Disc"))
        val followed = DefinitionKindSamples.of(kind, actorType = "Disc")
        assertEquals(listOf(followed, DefinitionKindSamples.of(kind, otherName, actorType = "Wall")), collection.all.value, "$kind")
        assertEquals(listOf<PendingWrite>(PendingWrite.SaveDefinition(kind, followed)), queued, "$kind")
    }

    @Test
    fun aNewDefinitionAndAReloadKeepTheOrderOnlyOfTheKindsShownInTheirOwn() = DefinitionKinds.all.forEach { assertOrdered(it) }

    private fun <T : Any> assertOrdered(kind: DefinitionKind<T>) {
        val name = DefinitionKindSamples.nameOf(kind)
        val (first, second, third) = listOf("${name}1", "${name}2", "${name}3").map { DefinitionKindSamples.of(kind, it) }
        val collection = collectionOf(kind, listOf(second), mutableListOf())
        collection.replace(put = listOf(first), delete = emptyList())
        assertEquals(if (kind.keepsShownOrder) listOf(second, first) else listOf(first, second), collection.all.value, "$kind")
        val loaded = DefinitionSets.EMPTY.with(kind, listOf(first, second))
        assertEquals(false, collection.differsFrom(loaded), "$kind")
        val loadedMore = DefinitionSets.EMPTY.with(kind, listOf(first, second, third))
        assertEquals(true, collection.differsFrom(loadedMore), "$kind")
        collection.reload(loadedMore)
        assertEquals(if (kind.keepsShownOrder) listOf(second, first, third) else listOf(first, second, third), collection.all.value, "$kind")
    }

    @Test
    fun aSharedCustomBlockIsTheOneItWasOnceItIsRenamedOrReadAgain() {
        val block = DefinitionKindSamples.of(DefinitionKinds.PROJECT_BLOCKS)
        val collection = collectionOf(DefinitionKinds.PROJECT_BLOCKS, listOf(block), mutableListOf())
        val shown = ProjectCustomBlocks.standIn(collection.all.value)
        fun now() = checkNotNull(FollowedType.of(shown, types = emptyList(), definitions = DefinitionSets.EMPTY.with(DefinitionKinds.PROJECT_BLOCKS, collection.all.value))).event(0)
        val first = DefinitionKindSamples.of(DefinitionKinds.PROJECT_BLOCKS, "another")
        collection.setAll(listOf(first, collection.all.value.single().copy(name = "renamed")))
        assertEquals(1, now())
        collection.reload(DefinitionSets.EMPTY.with(DefinitionKinds.PROJECT_BLOCKS, listOf(first.copy(), block.copy(name = "renamed"))))
        assertEquals(1, now())
        collection.setAll(listOf(first))
        assertEquals(null, now())
    }

    private fun <T : Any> collectionOf(kind: DefinitionKind<T>, definitions: List<T>, queued: MutableList<PendingWrite>) = DefinitionCollection(kind) { queued += it }.apply {
        setLoaded(DefinitionSets.EMPTY.with(kind, definitions))
    }
}
