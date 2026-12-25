/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.testing

import com.pandulapeter.kubrikoCreator.actors.ActorTypeDefinition
import com.pandulapeter.kubrikoCreator.actors.BlockTypeKind
import com.pandulapeter.kubrikoCreator.actors.CustomEventDefinition
import com.pandulapeter.kubrikoCreator.actors.DefinitionKind
import com.pandulapeter.kubrikoCreator.actors.DefinitionKindSamples
import com.pandulapeter.kubrikoCreator.actors.DefinitionKinds
import com.pandulapeter.kubrikoCreator.actors.DefinitionSets
import com.pandulapeter.kubrikoCreator.actors.EventDefinition
import com.pandulapeter.kubrikoCreator.actors.EventType
import com.pandulapeter.kubrikoCreator.actors.ManagerTypeDefinition
import com.pandulapeter.kubrikoCreator.actors.store.BlockTypeFileProblem
import com.pandulapeter.kubrikoCreator.actors.store.BlockTypeRepository
import com.pandulapeter.kubrikoCreator.actors.store.UnreadableBlockTypeFile
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * What every [BlockTypeRepository] does, run against the real one and every fake of it.
 */
internal abstract class BlockTypeRepositoryContract {
    private val ball = ActorTypeDefinition(name = "Ball")
    private val wall = ActorTypeDefinition(name = "Wall")
    private val rules = ManagerTypeDefinition(name = "Rules")

    /**
     * A new repository without any types or folders.
     */
    protected abstract fun repository(): BlockTypeRepository

    @Test
    fun savedTypesLoadBackSortedByNameWithTheirFolders() {
        val repository = repository()
        repository.save(wall)
        repository.save(ball.withFolder("toys"))
        val loaded = repository.load()
        assertEquals(listOf(ball.withFolder("toys"), wall), loaded.types)
        assertTrue(loaded.unreadableFiles.isEmpty())
    }

    @Test
    fun savingATypeIntoAnotherFolderMovesIt() {
        val repository = repository()
        repository.save(ball.withFolder("toys/round"))
        repository.save(ball.withFolder("toys"))
        assertEquals(listOf(ball.withFolder("toys")), repository.load().types)
    }

    @Test
    fun aTypeRenamedOnlyInCaseAndSavedLoadsUnderItsNewNameAlone() {
        val repository = repository()
        repository.save(ball.withFolder("toys"))
        repository.renameCase(BlockTypeKind.ACTOR, "Ball", "BALL")
        repository.save(ball.withName("BALL").withFolder("toys"))
        assertEquals(listOf(ball.withName("BALL").withFolder("toys")), repository.load().types)
    }

    @Test
    fun aCustomBlockOrCustomEventRenamedOnlyInCaseLoadsUnderItsNewNameAlone() {
        val repository = repository()
        val wobble = EventDefinition(EventType.CUSTOM_BLOCK, name = "wobble")
        repository.saveDefinition(DefinitionKinds.PROJECT_BLOCKS, wobble)
        repository.saveDefinition(DefinitionKinds.CUSTOM_EVENTS, CustomEventDefinition("Hit"))
        repository.renameDefinitionCase(DefinitionKinds.PROJECT_BLOCKS, "wobble", "woBble")
        repository.saveDefinition(DefinitionKinds.PROJECT_BLOCKS, wobble.copy(name = "woBble"))
        repository.renameDefinitionCase(DefinitionKinds.CUSTOM_EVENTS, "Hit", "HIT")
        repository.saveDefinition(DefinitionKinds.CUSTOM_EVENTS, CustomEventDefinition("HIT"))
        val loaded = repository.load()
        assertEquals(listOf("woBble"), loaded.projectBlocks.map { it.name })
        assertEquals(listOf("HIT"), loaded.customEvents.map { it.name })
        assertTrue(loaded.unreadableFiles.isEmpty())
    }

    @Test
    fun aDefinitionMovedToANewCaseHoldsItsOldNameUntilItIsSaved() = DefinitionKinds.all.forEach { assertMisnamedOnceMoved(it) }

    private fun <T : Any> assertMisnamedOnceMoved(kind: DefinitionKind<T>) {
        val repository = repository()
        val name = DefinitionKindSamples.nameOf(kind)
        val newName = name.dropLast(1) + name.last().uppercase()
        repository.saveDefinition(kind, DefinitionKindSamples.of(kind))
        repository.renameDefinitionCase(kind, name, newName)
        val loaded = repository.load()
        assertEquals(DefinitionSets.EMPTY, loaded.definitions, "$kind")
        assertEquals(listOf(UnreadableBlockTypeFile(kind.pathOf(newName), BlockTypeFileProblem.NameMismatch(name))), loaded.unreadableFiles, "$kind")
    }

    @Test
    fun aSavedTypesFolderAndItsParentsAreListedForItsKindOnly() {
        val repository = repository()
        repository.save(ball.withFolder("toys/round"))
        assertEquals(setOf("toys", "toys/round"), repository.folders(BlockTypeKind.ACTOR))
        assertEquals(emptySet(), repository.folders(BlockTypeKind.MANAGER))
    }

    @Test
    fun createdFoldersAreListedPerKind() {
        val repository = repository()
        repository.createFolder(BlockTypeKind.MANAGER, "rules")
        assertEquals(setOf("rules"), repository.folders(BlockTypeKind.MANAGER))
        assertEquals(emptySet(), repository.folders(BlockTypeKind.ACTOR))
    }

    @Test
    fun aCreatedNestedFolderListsItsParents() {
        val repository = repository()
        repository.createFolder(BlockTypeKind.ACTOR, "toys/round")
        assertEquals(setOf("toys", "toys/round"), repository.folders(BlockTypeKind.ACTOR))
    }

    @Test
    fun aFolderThatHoldsATypeIsNotDeleted() {
        val repository = repository()
        repository.save(ball.withFolder("toys/round"))
        repository.deleteFolder(BlockTypeKind.ACTOR, "toys")
        assertEquals(setOf("toys", "toys/round"), repository.folders(BlockTypeKind.ACTOR))
        assertEquals(listOf(ball.withFolder("toys/round")), repository.load().types)
    }

    @Test
    fun deletingATypeKeepsItsFolderUntilTheFolderIsDeleted() {
        val repository = repository()
        repository.save(ball.withFolder("toys"))
        repository.delete("Ball")
        assertEquals(setOf("toys"), repository.folders(BlockTypeKind.ACTOR))
        repository.deleteFolder(BlockTypeKind.ACTOR, "toys")
        assertEquals(emptySet(), repository.folders(BlockTypeKind.ACTOR))
    }

    @Test
    fun anEmptyFolderGoesWithItsEmptySubfoldersButNotItsNamesakeSibling() {
        val repository = repository()
        repository.createFolder(BlockTypeKind.ACTOR, "toys/round")
        repository.createFolder(BlockTypeKind.ACTOR, "toys2")
        repository.deleteFolder(BlockTypeKind.ACTOR, "toys")
        assertEquals(setOf("toys2"), repository.folders(BlockTypeKind.ACTOR))
    }

    @Test
    fun deletingANestedFolderKeepsItsParent() {
        val repository = repository()
        repository.createFolder(BlockTypeKind.ACTOR, "toys/round")
        repository.deleteFolder(BlockTypeKind.ACTOR, "toys/round")
        assertEquals(setOf("toys"), repository.folders(BlockTypeKind.ACTOR))
    }

    @Test
    fun deletingAnUnknownTypeChangesNothing() {
        val repository = repository()
        repository.save(ball)
        repository.delete("Nobody")
        assertEquals(listOf(ball), repository.load().types)
    }

    @Test
    fun aManagerTypeIsListedUnderItsOwnKind() {
        val repository = repository()
        repository.save(rules.withFolder("game"))
        assertEquals(setOf("game"), repository.folders(BlockTypeKind.MANAGER))
        assertEquals(listOf(rules.withFolder("game")), repository.load().types)
    }

    @Test
    fun aReplacingSaveTakesTheNameFromATypeOfTheOtherKind() {
        val repository = repository()
        repository.save(ManagerTypeDefinition(name = "Ball").withFolder("game"))
        repository.save(ball, isReplacing = true)
        assertEquals(listOf(ball), repository.load().types)
    }

    @Test
    fun aDefinitionMovesBetweenTheFoldersOfItsKindWhichStayOnceItLeaves() = DefinitionKinds.all.filter { it.hasFolders }.forEach { assertMovesBetweenFolders(it) }

    private fun <T : Any> assertMovesBetweenFolders(kind: DefinitionKind<T>) {
        val repository = repository()
        val sample = DefinitionKindSamples.of(kind)
        val name = DefinitionKindSamples.nameOf(kind)
        repository.saveDefinition(kind, kind.withFolder(sample, "combat/melee"))
        assertEquals(setOf("combat", "combat/melee"), repository.folders(kind), "$kind")
        assertEquals(emptySet(), repository.folders(BlockTypeKind.ACTOR), "$kind")
        repository.saveDefinition(kind, kind.withFolder(sample, "combat"))
        assertEquals(DefinitionSets.EMPTY.with(kind, listOf(kind.withFolder(sample, "combat"))), repository.load().definitions, "$kind")
        repository.deleteFolder(kind, "combat")
        assertEquals(setOf("combat", "combat/melee"), repository.folders(kind), "$kind")
        val newName = name.dropLast(1) + name.last().uppercase()
        repository.renameDefinitionCase(kind, name, newName)
        val renamed = kind.withFolder(DefinitionKindSamples.of(kind, newName), "combat")
        repository.saveDefinition(kind, renamed)
        assertEquals(DefinitionSets.EMPTY.with(kind, listOf(renamed)), repository.load().definitions, "$kind")
        repository.deleteDefinition(kind, newName)
        repository.deleteFolder(kind, "combat")
        assertEquals(emptySet(), repository.folders(kind), "$kind")
        repository.createFolder(kind, "story")
        assertEquals(setOf("story"), repository.folders(kind), "$kind")
    }
}
