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

import com.pandulapeter.kubrikoCreator.actors.ActorTypeDefinition
import com.pandulapeter.kubrikoCreator.actors.BlockTypeDefinition
import com.pandulapeter.kubrikoCreator.actors.BlockTypeKind
import com.pandulapeter.kubrikoCreator.actors.CustomEventDefinition
import com.pandulapeter.kubrikoCreator.actors.EventDefinition
import com.pandulapeter.kubrikoCreator.actors.GeneratedCodeLocation
import com.pandulapeter.kubrikoCreator.actors.ProjectCustomBlocks

/**
 * Where a workspace's block-built Actor types and Manager types are kept.
 */
public interface BlockTypeRepository {

    /**
     * Where the project's Kotlin is, or null where it isn't known.
     */
    public val codeLocation: GeneratedCodeLocation? get() = null

    /**
     * Who the writes made right now are by ([com.pandulapeter.kubrikoCreator.project.OwnWrites.currentWriters]), read when a
     * change is queued, so that its write, made later, is attributed to them through [writingAs].
     */
    public fun currentWriters(): Set<String> = emptySet()

    /**
     * Runs [write], attributing the files it writes on this thread to [writers].
     */
    public fun <T> writingAs(writers: Set<String>, write: () -> T): T = write()

    /**
     * Reads every type, each file on its own, so that one that can't be read leaves the others readable. The writes go on
     * from what was taken before, until the caller takes this ([onReadTaken]).
     *
     * @throws java.io.IOException If a folder of them can't be listed, or the file of one taken before can't be opened (while
     *   another program holds it), since its types would count as deleted.
     */
    public fun read(): LoadedBlockTypes

    /**
     * Tells that what [read] last returned is what later writes change, so that a file holding something else by then
     * was changed by someone else ([takeOverwritten]). A read whose result is dropped is never taken.
     */
    public fun onReadTaken() {}

    /**
     * [read], taken at once, for a caller nothing else writes beside.
     */
    public fun load(): LoadedBlockTypes = read().also { onReadTaken() }

    /**
     * Writes [definition], leaving its code to [regenerate]. When [isReplacing], it stands for a [delete] of its name
     * followed by this save, which leaves the same files: every other definition file of the name, of either kind, goes,
     * and so does its generated code, unless it was changed by hand.
     *
     * @throws UnreadableDefinitionException If its file couldn't be read when it was loaded, and still can't be.
     */
    public fun save(definition: BlockTypeDefinition, isReplacing: Boolean = false)

    /**
     * Deletes the type called [name] and its generated code, unless that was changed by hand: [regenerate] keeps it and
     * reports it as a leftover.
     */
    public fun delete(name: String)

    /**
     * Moves the definition files of the type [oldName] of [kind] and its generated class to [newName], which differs from
     * it only in capital letters, each in its own folder, so that the [save] of [newName] that follows writes over them,
     * and the disk ends up with one file of each, named the new way, whether it tells names apart by case or not.
     *
     * @throws java.io.IOException If one can't be moved, in which case those moved are put back.
     */
    public fun renameCase(kind: BlockTypeKind, oldName: String, newName: String)

    /**
     * Writes the project custom Block [block] to its own file, named after it ([ProjectCustomBlocks]).
     *
     * @throws UnreadableDefinitionException If its file couldn't be read when it was loaded, and still can't be.
     * @throws java.io.IOException If it can't be written.
     */
    public fun saveProjectBlock(block: EventDefinition)

    /**
     * Deletes the file of the project custom Block [name], if there is one that can be read.
     */
    public fun deleteProjectBlock(name: String)

    /**
     * Moves the file of the project custom Block [oldName] to [newName], which differs from it only in capital letters, as
     * [renameCase] does a type's.
     *
     * @throws java.io.IOException If it can't be moved.
     */
    public fun renameProjectBlockCase(oldName: String, newName: String)

    /**
     * Writes the custom Event [event] to its own file, named after it ([com.pandulapeter.kubrikoCreator.actors.CustomEvents]).
     *
     * @throws UnreadableDefinitionException If its file couldn't be read when it was loaded, and still can't be.
     * @throws java.io.IOException If it can't be written.
     */
    public fun saveCustomEvent(event: CustomEventDefinition)

    /**
     * Deletes the file of the custom Event [name], if there is one that can be read.
     */
    public fun deleteCustomEvent(name: String)

    /**
     * Moves the file of the custom Event [oldName] to [newName], which differs from it only in capital letters, as [renameCase]
     * does a type's.
     *
     * @throws java.io.IOException If it can't be moved.
     */
    public fun renameCustomEventCase(oldName: String, newName: String)

    /**
     * Reads the definition file at [path], relative to the project root, again if it couldn't be read before, since a write
     * would refuse to write over it.
     *
     * @throws UnreadableDefinitionException If what it holds can't be read now either.
     * @throws java.io.IOException If it can't be opened.
     */
    public fun requireReadable(path: String)

    /**
     * Keeps definitions that won't be saved: [texts], by the path each would have had.
     *
     * @return Where each is kept, relative to the project root, in the same order.
     * @throws java.io.IOException If one can't be kept.
     */
    public fun keepDropped(texts: Map<String, String>): List<String>

    /**
     * The definitions a write or a delete since the last call found changed by someone else since they were last read, each
     * with where what its file held was kept.
     */
    public fun takeOverwritten(): List<OverwrittenDefinition> = emptyList()

    /**
     * Turns the Actor type [definition] into the user's own code: its generated class is moved into the project's
     * package, and its definition and generated class go, while it stays recorded as converted, so the generated code
     * still gives the game what its class uses.
     *
     * @throws java.io.IOException If its class can't be moved, in which case nothing else changed.
     */
    public fun convertToCode(definition: ActorTypeDefinition)

    /**
     * Where the class of the Actor type [name] goes once it is converted to code, relative to the project root.
     */
    public fun convertedClassPath(name: String): String

    /**
     * The class the Actor type [name] becomes once it is converted to code: its generated class, as the user's own.
     *
     * @throws java.io.IOException If it has no generated class yet, or it can't be read.
     */
    public fun convertedClass(name: String): String

    /**
     * Brings the generated code of [definitions] (every type of the project, as they are now) in line with them and with
     * what this version of Kubriko Creator generates, except where it was changed by hand, unless that type is in
     * [overwriting], sending and receiving the project's [customEvents]. Code that didn't change isn't written, and generated
     * files of types that no longer exist are deleted, unless they were changed by hand.
     */
    public fun regenerate(definitions: List<BlockTypeDefinition>, overwriting: Set<String> = emptySet(), customEvents: List<CustomEventDefinition> = emptyList()): RegeneratedCode

    /**
     * [regenerate] with the definitions [load] reads, or nothing while any can't be read, since code generated without a
     * type would break the build of the types that name it.
     */
    public fun regenerateAll(overwriting: Set<String> = emptySet()): RegeneratedCode = load().let { it.copy(types = ProjectCustomBlocks.mergedInto(it.types, it.projectBlocks)) }.let { loaded ->
        if (loaded.unreadableFiles.isEmpty()) regenerate(loaded.types, overwriting, loaded.customEvents) else RegeneratedCode()
    }

    /**
     * Every folder that holds types of [kind], or held them, as paths (`enemies/flying`), parents included.
     */
    public fun folders(kind: BlockTypeKind): Set<String>

    public fun createFolder(kind: BlockTypeKind, path: String)

    /**
     * Deletes the folder at [path] if nothing is in it any more.
     */
    public fun deleteFolder(kind: BlockTypeKind, path: String)
}
