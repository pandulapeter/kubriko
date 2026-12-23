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

import com.pandulapeter.kubrikoCreator.actors.BlockTypeDefinition
import com.pandulapeter.kubrikoCreator.actors.CustomEventDefinition
import com.pandulapeter.kubrikoCreator.actors.DefinitionKinds
import com.pandulapeter.kubrikoCreator.actors.DefinitionSets
import com.pandulapeter.kubrikoCreator.actors.EventDefinition
import com.pandulapeter.kubrikoCreator.actors.KotlinParent
import com.pandulapeter.kubrikoCreator.actors.KotlinWord
import com.pandulapeter.kubrikoCreator.actors.KotlinWordHistory
import com.pandulapeter.kubrikoCreator.actors.ProjectModel
import com.pandulapeter.kubrikoCreator.actors.PropertyNaming

/**
 * What [BlockTypeRepository.read] found: the types it could read, sorted by name, the files it couldn't (the project-wide
 * definitions' among them), the names of the Actor types converted to code, which stay taken, and the project-wide
 * definitions, each kind's sorted by name, with the hand-written functions its Blocks can call, the classes its Actor types
 * can extend, and the Managers the generated code has to create for it ([ProjectKotlin.managers]), what those functions
 * were before, and the type IDs its classes register ([ProjectKotlin.typeIds]).
 */
public data class LoadedBlockTypes(
    val types: List<BlockTypeDefinition>,
    val unreadableFiles: List<UnreadableBlockTypeFile> = emptyList(),
    val convertedNames: List<String> = emptyList(),
    val definitions: DefinitionSets = DefinitionSets.EMPTY,
    val words: List<KotlinWord> = emptyList(),
    val kotlinParents: List<KotlinParent> = emptyList(),
    val kotlinManagers: List<String> = emptyList(),
    val wordHistory: KotlinWordHistory = KotlinWordHistory(),
    val handWrittenTypeIds: List<String> = emptyList(),
) {
    public val projectBlocks: List<EventDefinition> get() = definitions[DefinitionKinds.PROJECT_BLOCKS]
    public val customEvents: List<CustomEventDefinition> get() = definitions[DefinitionKinds.CUSTOM_EVENTS]

    /**
     * The project the files hold.
     */
    public fun toModel(): ProjectModel = ProjectModel(types, definitions, words, wordHistory, kotlinParents)
}

/**
 * A type definition that couldn't be read (a merge conflict, a crash mid-write, or a hand edit) or can't be used as it is.
 *
 * @param path The file's path, relative to the project root.
 */
public data class UnreadableBlockTypeFile(
    val path: String,
    val problem: BlockTypeFileProblem,
) {
    /**
     * The name the file gives its type, which stays taken while the file is unreadable.
     */
    public val name: String get() = path.substringAfterLast('/').substringBeforeLast('.')
}

/**
 * Why an [UnreadableBlockTypeFile] was left out.
 */
public sealed interface BlockTypeFileProblem {

    /**
     * The file isn't a definition at all (for a project custom Block or a custom Event, not one of its kind); [message] says why, on
     * one line.
     */
    public data class Unparsable(val message: String) : BlockTypeFileProblem

    /**
     * The file couldn't be opened, as while another program holds it; [message] says why, on one line. It may hold nothing
     * wrong, so it is read again after a while, and what it held when last known stays meanwhile.
     */
    public data class Unopened(val message: String) : BlockTypeFileProblem

    /**
     * The type inside is called [name], which isn't the file's name.
     */
    public data class NameMismatch(val name: String) : BlockTypeFileProblem

    /**
     * [name] can't be a Kotlin class name the way a type's name has to be, or, for a project custom Block, a function's, or for a custom Event, one a custom Event can have.
     */
    public data class InvalidName(val name: String) : BlockTypeFileProblem

    /**
     * [name] is used by Kubriko or by the code Kubriko Creator generates.
     */
    public data class ReservedName(val name: String) : BlockTypeFileProblem

    /**
     * [name], a project custom Block's or a custom Event's and so its file's, is one Windows keeps for a device, so the
     * project can't be checked out there.
     */
    public data class NameReservedOnWindows(val name: String) : BlockTypeFileProblem

    /**
     * The type has a Property called [name], which can't be a Property's name ([PropertyNaming]).
     */
    public data class InvalidPropertyName(val name: String) : BlockTypeFileProblem

    /**
     * Other files, at [otherPaths], hold a type of the same name (ignoring case), so none of them is loaded.
     */
    public data class DuplicateName(val otherPaths: List<String>) : BlockTypeFileProblem
}
