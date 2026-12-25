/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.actors

/**
 * Where a project keeps the definitions of its types, which the store reads and writes and the generated code names in its
 * header.
 */
public object DefinitionPaths {
    public const val CREATOR_DIRECTORY: String = ".kubriko"

    /**
     * Where the Actor types converted to code keep what the code generated for the others still gives them (their
     * sprite, sounds, and plugins), one definition each as it was when it was converted, relative to the project's folder.
     */
    public const val CONVERTED_DIRECTORY: String = "$CREATOR_DIRECTORY/converted"

    /**
     * Where the project's own custom Blocks ([ProjectCustomBlocks]) are kept, one file each, relative to the project's folder.
     */
    public const val PROJECT_BLOCKS_DIRECTORY: String = "$CREATOR_DIRECTORY/${ProjectCustomBlocks.FOLDER}"

    /**
     * Where the project's custom Events ([CustomEvents]) are kept, one file each in the folders the user files them
     * in, relative to the project's folder.
     */
    public const val CUSTOM_EVENTS_DIRECTORY: String = "$CREATOR_DIRECTORY/${CustomEvents.FOLDER}"

    /**
     * Where the members of the project's cast ([CastMembers]) are kept, one file each, relative to the project's folder.
     */
    public const val CAST_DIRECTORY: String = "$CREATOR_DIRECTORY/${CastMembers.FOLDER}"

    /**
     * Where the project's conversations ([Conversations]) are kept, one file each, relative to the project's folder.
     */
    public const val CONVERSATIONS_DIRECTORY: String = "$CREATOR_DIRECTORY/${Conversations.FOLDER}"

    /**
     * Where the custom Event [name] in [folder] is saved, relative to the project's folder.
     */
    public fun customEventPath(name: String, folder: String = ""): String = DefinitionKinds.CUSTOM_EVENTS.pathOf(name, folder)

    /**
     * Where the member of the cast [name] is saved, relative to the project's folder.
     */
    public fun castMemberPath(name: String): String = DefinitionKinds.CAST.pathOf(name)

    /**
     * The folder in [CREATOR_DIRECTORY] that holds the definitions of types of [kind].
     */
    public fun definitionsFolder(kind: BlockTypeKind): String = when (kind) {
        BlockTypeKind.ACTOR -> "actors"
        BlockTypeKind.MANAGER -> "managers"
    }

    /**
     * Where [definition] is saved, relative to the project's folder.
     */
    public fun definitionPath(definition: BlockTypeDefinition): String = definitionPath(definition.kind, definition.folder, definition.name)

    /**
     * Where a type of [kind] called [name] in [folder] is saved, relative to the project's folder.
     */
    public fun definitionPath(kind: BlockTypeKind, folder: String, name: String): String = "${folderPath(kind, folder)}/$name.json"

    /**
     * Where the folder [folder] of definitions of [kind] is, relative to the project's folder: the [FolderedKind.directory]
     * itself for an empty path.
     */
    public fun folderPath(kind: FolderedKind, folder: String): String = kind.directory + (if (folder.isEmpty()) "" else "/$folder")
}
