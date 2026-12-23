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

import com.pandulapeter.kubrikoCreator.actors.DefinitionKind
import com.pandulapeter.kubrikoCreator.actors.DefinitionKindSamples
import com.pandulapeter.kubrikoCreator.actors.DefinitionKinds
import com.pandulapeter.kubrikoCreator.actors.NamedKind
import com.pandulapeter.kubrikoCreator.actors.renaming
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
import kotlin.test.assertNotEquals
import kotlin.test.assertNotNull

/**
 * Everywhere the commands and the AI's context have to know each [DefinitionKind], but which compiles without one of them.
 */
@OptIn(EditorMutation::class, ExperimentalSerializationApi::class)
class DefinitionKindsTest {

    @Test
    fun aFileOfEachKindIsNamedAsTheCommandsNameIt() = runTest {
        val context = commandContext()
        DefinitionKinds.all.forEach { kind -> assertEquals(targetOf(kind, "A"), context.targetOfPath(kind.pathOf("A")), "$kind") }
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
