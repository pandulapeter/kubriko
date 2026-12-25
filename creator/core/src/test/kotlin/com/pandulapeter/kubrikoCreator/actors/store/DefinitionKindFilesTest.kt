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
import com.pandulapeter.kubrikoCreator.project.OwnWrites
import com.pandulapeter.kubrikoCreator.testing.testDirectory
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

/**
 * What the files of every [DefinitionKind] are held to.
 */
class DefinitionKindFilesTest {
    private val foldered = DefinitionKinds.all.filter { it.hasFolders }

    @Test
    fun aWrittenDefinitionReadsBackAndADeletedOneIsGone() = DefinitionKinds.all.forEach { assertReadsBack(it) }

    private fun <T : Any> assertReadsBack(kind: DefinitionKind<T>) {
        val root = testDirectory()
        val files = filesOf(kind, root)
        val name = DefinitionKindSamples.nameOf(kind)
        val sample = DefinitionKindSamples.of(kind)
        files.write(sample)
        assertEquals(listOf(sample), files.read(mutableListOf(), HashMap()), "$kind")
        files.delete(name)
        assertEquals(emptyList(), files.read(mutableListOf(), HashMap()), "$kind")
    }

    @Test
    fun aFileThatCannotBeUsedIsReportedLeftOutAndNotWrittenOver() = DefinitionKinds.all.forEach { assertUnusableIsLeftOut(it) }

    private fun <T : Any> assertUnusableIsLeftOut(kind: DefinitionKind<T>) {
        val root = testDirectory()
        val name = DefinitionKindSamples.nameOf(kind)
        fun textOf(name: String) = DefinitionJson.encode(kind.serializer, DefinitionKindSamples.of(kind, name))
        val unusable = mapOf(
            "broken" to "{",
            "other" to textOf(name),
            "not a name" to textOf("not a name"),
        )
        unusable.forEach { (fileName, text) -> File(root, kind.pathOf(fileName)).apply { parentFile.mkdirs() }.writeText(text) }
        val files = filesOf(kind, root)
        val unreadable = mutableListOf<UnreadableBlockTypeFile>()
        assertEquals(emptyList(), files.read(unreadable, HashMap()), "$kind")
        files.onReadTaken()
        val problems = unreadable.associate { it.name to it.problem }
        assertEquals(unusable.keys, problems.keys, "$kind")
        assertEquals(BlockTypeFileProblem.NameMismatch(name), problems["other"], "$kind")
        assertEquals(BlockTypeFileProblem.InvalidName("not a name"), problems["not a name"], "$kind")
        unusable.forEach { (fileName, text) ->
            assertFailsWith<UnreadableDefinitionException>("$kind") { files.write(DefinitionKindSamples.of(kind, fileName)) }
            files.delete(fileName)
            assertEquals(text, File(root, kind.pathOf(fileName)).readText(), "$kind")
        }
    }

    /**
     * A definition naming a renamed type whose new file can't be written would name a type that isn't there.
     */
    @Test
    fun aDefinitionNamingARefusedRenameIsLeftOutWithIt() = DefinitionKinds.all.forEach { assertLeftOutWithARefusedRename(it) }

    private fun <T : Any> assertLeftOutWithARefusedRename(kind: DefinitionKind<T>) {
        val refused = FailedWrite.Subject.Type("Ball")
        val reason = UnreadableDefinitionException(UnreadableBlockTypeFile(".kubriko/actors/Ball.json", BlockTypeFileProblem.Unparsable("Broken.")))
        val naming = PendingWrite.SaveDefinition(kind, DefinitionKindSamples.of(kind, actorType = "Ball"))
        val other = PendingWrite.SaveDefinition(kind, DefinitionKindSamples.of(kind, name = DefinitionKindSamples.nameOf(kind) + "2", actorType = "Wall"))
        val delete = PendingWrite.Delete("Ship", newNames = setOf("Ball"))
        assertEquals(setOf(refused, naming.subject, delete.subject), LeftOutWrites.subjectsOf(listOf(naming, other, delete), mapOf(refused to reason)).keys, "$kind")
    }

    private fun <T : Any> filesOf(kind: DefinitionKind<T>, root: File) = NamedDefinitionFiles(kind, root, OwnWrites(), OverwrittenDefinitions(root))

    @Test
    fun onlyTheFoldersOfAKindThatHasThemAreRead() = DefinitionKinds.all.forEach { assertFoldersRead(it) }

    private fun <T : Any> assertFoldersRead(kind: DefinitionKind<T>) {
        val root = testDirectory()
        val sample = DefinitionKindSamples.of(kind)
        File(root, "${kind.directory}/combat/melee/${DefinitionKindSamples.nameOf(kind)}.json").apply { parentFile.mkdirs() }.writeText(DefinitionJson.encode(kind.serializer, sample))
        assertEquals(if (kind.hasFolders) listOf(kind.withFolder(sample, "combat/melee")) else emptyList(), filesOf(kind, root).read(mutableListOf(), HashMap()), "$kind")
    }

    @Test
    fun aDefinitionMovedToAnotherFolderLeavesNoCopyNorNamesItsFolder() = foldered.forEach { assertMoved(it) }

    private fun <T : Any> assertMoved(kind: DefinitionKind<T>) = listOf(true, false).forEach { isRead ->
        val root = testDirectory()
        val files = filesOf(kind, root)
        val name = DefinitionKindSamples.nameOf(kind)
        val sample = DefinitionKindSamples.of(kind)
        files.write(sample)
        if (isRead) {
            files.read(mutableListOf(), HashMap())
            files.onReadTaken()
        }
        files.write(kind.withFolder(sample, "combat/melee"))
        val directory = File(root, kind.directory)
        fun written() = directory.walkTopDown().filter { it.isFile }.map { it.relativeTo(directory).invariantSeparatorsPath }.toList()
        assertEquals(listOf("combat/melee/$name.json"), written(), "$kind")
        assertEquals(DefinitionJson.encode(kind.serializer, sample), File(directory, written().single()).readText(), "$kind")
        files.write(kind.withFolder(sample, "combat"))
        assertEquals(listOf("combat/$name.json"), written(), "$kind")
        files.delete(name)
        assertEquals(emptyList(), written(), "$kind")
    }

    @Test
    fun oneNameInTwoFoldersIsReportedAndNeitherFileIsTouched() = foldered.forEach { assertHeldTwice(it) }

    private fun <T : Any> assertHeldTwice(kind: DefinitionKind<T>) {
        val root = testDirectory()
        val name = DefinitionKindSamples.nameOf(kind)
        val sample = DefinitionKindSamples.of(kind)
        val copies = listOf("combat", "story").map { File(root, kind.pathOf(name, it)) }
        copies.forEach { it.apply { parentFile.mkdirs() }.writeText(DefinitionJson.encode(kind.serializer, sample)) }
        val files = filesOf(kind, root)
        val unreadable = mutableListOf<UnreadableBlockTypeFile>()
        assertEquals(emptyList(), files.read(unreadable, HashMap()), "$kind")
        files.onReadTaken()
        assertEquals(
            mapOf(
                kind.pathOf(name, "combat") to BlockTypeFileProblem.DuplicateName(listOf(kind.pathOf(name, "story"))),
                kind.pathOf(name, "story") to BlockTypeFileProblem.DuplicateName(listOf(kind.pathOf(name, "combat"))),
            ),
            unreadable.associate { it.path to it.problem },
            "$kind",
        )
        assertFailsWith<UnreadableDefinitionException>("$kind") { files.write(kind.withFolder(sample, "story")) }
        files.delete(name)
        assertEquals(listOf(true, true), copies.map { it.isFile }, "$kind")
    }
}
