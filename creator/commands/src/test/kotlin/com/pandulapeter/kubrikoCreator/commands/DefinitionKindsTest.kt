/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.commands

import com.pandulapeter.kubrikoCreator.actors.ActorTypeDefinition
import com.pandulapeter.kubrikoCreator.actors.DefinitionKind
import com.pandulapeter.kubrikoCreator.actors.DefinitionKindSamples
import com.pandulapeter.kubrikoCreator.actors.DefinitionKinds
import com.pandulapeter.kubrikoCreator.actors.DefinitionSets
import com.pandulapeter.kubrikoCreator.actors.NamedKind
import com.pandulapeter.kubrikoCreator.actors.renaming
import com.pandulapeter.kubrikoCreator.commands.actorTypes.RenameActorType
import com.pandulapeter.kubrikoCreator.commands.actorTypes.moveType
import com.pandulapeter.kubrikoCreator.commands.actorTypes.requireBlockTypes
import com.pandulapeter.kubrikoCreator.context.DigestText
import com.pandulapeter.kubrikoCreator.context.FileGuide
import com.pandulapeter.kubrikoCreator.context.projectDigest
import com.pandulapeter.kubrikoCreator.foundation.EditorMutation
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.ExperimentalSerializationApi
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNotEquals
import kotlin.test.assertNotNull

/**
 * Everywhere the commands and the AI's context have to know each [DefinitionKind], but which compiles without one of them.
 */
@OptIn(EditorMutation::class, ExperimentalSerializationApi::class)
class DefinitionKindsTest {
    private val ball = ActorTypeDefinition(name = "Ball")

    @Test
    fun aFileOfEachKindIsNamedAsTheCommandsNameIt() = runTest {
        val context = commandContext()
        DefinitionKinds.all.forEach { kind ->
            assertEquals(targetOf(kind, "A"), context.targetOfPath(kind.pathOf("A")), "$kind")
            if (kind.hasFolders) assertEquals(targetOf(kind, "A"), context.targetOfPath(kind.pathOf("A", "combat/melee")), "$kind")
        }
    }

    @Test
    fun aChangeOfADefinitionOfEachKindChangesItsHash() = runTest {
        DefinitionKinds.all.forEach { kind ->
            val context = commandContext()
            val target = targetOf(kind, DefinitionKindSamples.nameOf(kind))
            val before = context.contentHashesOf(listOf(target)).getValue(target)
            context.putSampleOf(kind, actorType = "Ball")
            val after = context.contentHashesOf(listOf(target)).getValue(target)
            assertNotNull(after, "$kind")
            assertNotEquals(before, after, "$kind")
        }
    }

    @Test
    fun theDefinitionsOfEachKindFollowARename() = runTest {
        DefinitionKinds.all.forEach { kind ->
            val context = commandContext()
            context.putSampleOf(kind, actorType = "Ball")
            context.followInTypes(renaming(NamedKind.TYPE, "Ball", "Disc"))
            assertEquals<List<Any>>(listOf(DefinitionKindSamples.of(kind, actorType = "Disc")), context.requireBlockTypes.definitions(kind).value, "$kind")
        }
    }

    @Test
    fun theDefinitionsOfEachKindArePutBackOnceARenameIsUndone() = runTest {
        DefinitionKinds.all.forEach { kind ->
            val context = commandContext(ball)
            context.putSampleOf(kind, actorType = "Ball")
            val before = context.model.definitions
            val executor = CommandExecutor(context, testScope())
            assertIs<CommandOutcome.Success>(executor.execute(Invocation(RenameActorType, RenameActorType.Input("Ball", "Disc"))))
            val renamed = context.model.definitions
            assertEquals<List<Any>>(listOf(DefinitionKindSamples.of(kind, actorType = "Disc")), renamed[kind], "$kind")
            assertIs<CommandOutcome.Success>(executor.step(isUndo = true))
            assertEquals(before, context.model.definitions, "$kind")
            assertIs<CommandOutcome.Success>(executor.step(isUndo = false))
            assertEquals(renamed, context.model.definitions, "$kind")
        }
    }

    @Test
    fun movingATypeLeavesTheDefinitionsOfEachKindAsTheyAre() = runTest {
        DefinitionKinds.all.forEach { kind ->
            val context = commandContext(ball)
            context.putSampleOf(kind, actorType = "Ball")
            val before = context.model.definitions
            context.moveType("Ball", "Disc")
            assertEquals(listOf("Disc"), context.model.types.map { it.name }, "$kind")
            assertEquals(before, context.model.definitions, "$kind")
        }
    }

    @Test
    fun replacingTheDefinitionsOfEachKindIsUndone() = runTest {
        DefinitionKinds.all.forEach { kind ->
            val context = commandContext()
            context.putSampleOf(kind, actorType = "Ball")
            val before = context.model.definitions
            val replacing = replacementOf(kind)
            val undo = assertNotNull(ReplaceDefinitions.apply(context, replacing).inverse)
            assertEquals(replacing.put, context.model.definitions, "$kind")
            undo.apply(context)
            assertEquals(before, context.model.definitions, "$kind")
        }
    }

    /**
     * What takes the sample of [kind] away and adds another of the kind.
     */
    private fun <T : Any> replacementOf(kind: DefinitionKind<T>): ReplaceDefinitions.Input {
        val name = DefinitionKindSamples.nameOf(kind)
        return ReplaceDefinitions.Input(put = DefinitionSets.EMPTY.with(kind, listOf(DefinitionKindSamples.of(kind, "${name}Again"))), delete = mapOf(kind to listOf(name)))
    }

    @Test
    fun theDigestNamesTheDefinitionsOfEachKind() = runTest {
        DefinitionKinds.all.forEach { kind ->
            val context = commandContext()
            context.putSampleOf(kind, actorType = "Ball")
            assertContains(DigestText.of(context.projectDigest()), DefinitionKindSamples.nameOf(kind))
        }
    }

    private fun <T : Any> CommandContext.putSampleOf(kind: DefinitionKind<T>, actorType: String) = requireBlockTypes.replaceDefinitions(kind, put = listOf(DefinitionKindSamples.of(kind, actorType = actorType)))

    @Test
    fun theFilesOfEachKindAreDescribed() = DefinitionKinds.all.forEach { kind ->
        assertContains(FileGuide.pages.getValue("README.md"), "`${kind.directory}/")
        val title = "## ${kind.serializer.descriptor.serialName.substringAfterLast('.')}"
        assertEquals(1, FileGuide.pages.values.count { title in it.lines() }, title)
    }
}
