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
import com.pandulapeter.kubrikoCreator.actors.CastMemberDefinition
import com.pandulapeter.kubrikoCreator.actors.CustomEventDefinition
import com.pandulapeter.kubrikoCreator.actors.DefinitionKind
import com.pandulapeter.kubrikoCreator.actors.DefinitionKinds
import com.pandulapeter.kubrikoCreator.actors.EventDefinition
import com.pandulapeter.kubrikoCreator.actors.FolderedKind
import com.pandulapeter.kubrikoCreator.actors.GeneratedCodeLocation
import com.pandulapeter.kubrikoCreator.actors.KotlinParent
import com.pandulapeter.kubrikoCreator.actors.KotlinWord
import com.pandulapeter.kubrikoCreator.actors.KotlinWordHistory
import com.pandulapeter.kubrikoCreator.actors.ManagerTypeDefinition
import com.pandulapeter.kubrikoCreator.actors.ProjectCustomBlocks
import com.pandulapeter.kubrikoCreator.actors.ProjectModel
import com.pandulapeter.kubrikoCreator.foundation.EditorMutation
import kotlinx.coroutines.flow.StateFlow

/**
 * The block-built Actor types and Manager types of a project that opted in to them, as commands read and change them.
 * Changes show up immediately and are written in the background.
 */
public interface BlockTypes {

    /**
     * Where the project's Kotlin is, or null where it isn't known.
     */
    public val codeLocation: GeneratedCodeLocation? get() = null

    /**
     * The types and what they share, as one value that follows each change once, when all of it is made and after [types] and
     * the other flows, each of which follows on its own. Whatever reads more than one of them reads or collects this.
     */
    public val model: StateFlow<ProjectModel>

    /**
     * Every Actor type and Manager type, sorted by name.
     */
    public val types: StateFlow<List<BlockTypeDefinition>>
    public val actorTypes: StateFlow<List<ActorTypeDefinition>>
    public val managerTypes: StateFlow<List<ManagerTypeDefinition>>

    /**
     * The types whose generated code was changed by hand (in IntelliJ, for example), and which Kubriko Creator
     * therefore stopped updating until those changes are discarded ([discardChangesMadeByHand]).
     */
    public val changedByHand: StateFlow<Set<String>>

    /**
     * The generated files every project has besides its types' ([com.pandulapeter.kubrikoCreator.actors.GeneratedNames.ALL]),
     * by name, that were changed by hand, and which Kubriko Creator therefore stopped updating until those changes are
     * discarded ([discardChangesMadeByHand]).
     */
    public val supportFilesChangedByHand: StateFlow<Set<String>>

    /**
     * The definition files that couldn't be read when they were last loaded, which are left out of [types],
     * except one that merely can't be opened, whose type stays as it was.
     */
    public val unreadableFiles: StateFlow<List<UnreadableBlockTypeFile>>

    /**
     * Every folder of each kind that has them, as paths (`enemies/flying`), parents included: those definitions are in, and
     * empty ones.
     */
    public val folders: StateFlow<Map<FolderedKind, Set<String>>>

    /**
     * Adds to [folders] those of [kind] on disk that aren't among them yet, as an empty one made outside Kubriko Creator is until
     * the next [reload].
     */
    public suspend fun refreshFolders(kind: FolderedKind)

    /**
     * The Actor types converted to code ([convertToCode]), which are no longer here but whose names stay taken, since the
     * game's Scenes and Kotlin still know them by those names.
     */
    public val convertedNames: StateFlow<List<String>>

    /**
     * The names no new type or custom Event may have: every type's, those of the files that couldn't be read, which would
     * clash with it once fixed, those of the types converted to code, and every custom Event's.
     */
    public val takenNames: List<String>

    /**
     * The project-wide definitions of [kind]: sorted by name, or in the order they are shown in when the kind keeps it.
     */
    public fun <T : Any> definitions(kind: DefinitionKind<T>): StateFlow<List<T>>

    /**
     * Takes the definitions of [kind] named in [delete] away, deleting their files, and adds [put], each replacing the one of
     * its name, and writes them. A renamed one is both, so that its old file is deleted only once the new one is written.
     */
    @EditorMutation
    public fun <T : Any> replaceDefinitions(kind: DefinitionKind<T>, put: List<T>, delete: List<String> = emptyList())

    /**
     * The project's own custom Blocks ([ProjectCustomBlocks]): loaded sorted by name, then in the order they are added and
     * moved in, which a reload keeps for those that stay, since Event indices address them.
     */
    public val projectBlocks: StateFlow<List<EventDefinition>> get() = definitions(DefinitionKinds.PROJECT_BLOCKS)

    /**
     * The project's hand-written functions its Blocks can call, sorted by name.
     */
    public val words: StateFlow<List<KotlinWord>>

    /**
     * The [words] there would be if the file at [path], relative to the project root, held [text], read off the main thread.
     *
     * @throws java.io.IOException If the project's Kotlin files can't be listed.
     */
    public suspend fun wordsWith(path: String, text: String): List<KotlinWord>

    /**
     * What [words] were before, and what became of them.
     */
    public val wordHistory: StateFlow<KotlinWordHistory>

    /**
     * The project's hand-written classes its Actor types can extend, sorted by name.
     */
    public val kotlinParents: StateFlow<List<KotlinParent>>

    /**
     * The type IDs the project's hand-written classes register for its Scenes, as far as their files say them, whether or not
     * the classes are loaded ([com.pandulapeter.kubrikoCreator.scenes.HandWrittenActorTypes]).
     */
    public val handWrittenTypeIds: List<String>

    /**
     * The project's custom Events ([com.pandulapeter.kubrikoCreator.actors.CustomEvents]), sorted by name.
     */
    public val customEvents: StateFlow<List<CustomEventDefinition>> get() = definitions(DefinitionKinds.CUSTOM_EVENTS)

    /**
     * The custom Event called [name], if there is one.
     */
    public fun customEvent(name: String): CustomEventDefinition? = customEvents.value.firstOrNull { it.name == name }

    /**
     * The members of the project's cast ([com.pandulapeter.kubrikoCreator.actors.CastMembers]), sorted by name.
     */
    public val cast: StateFlow<List<CastMemberDefinition>> get() = definitions(DefinitionKinds.CAST)

    /**
     * The project's conversations ([com.pandulapeter.kubrikoCreator.actors.Conversations]), in the order [projectBlocks] keeps its.
     */
    public val conversations: StateFlow<List<EventDefinition>> get() = definitions(DefinitionKinds.CONVERSATIONS)

    /**
     * The Actor type or Manager type called [name], or the type standing in for project-wide definitions called it
     * ([com.pandulapeter.kubrikoCreator.actors.StandIn]), which [put] writes back.
     */
    public operator fun get(name: String): BlockTypeDefinition?

    public fun actorType(name: String): ActorTypeDefinition?

    public fun managerType(name: String): ManagerTypeDefinition?

    /**
     * Adds [definition], or replaces the type of the same name; for a stand-in, makes its Events the
     * definitions it stands in for.
     */
    @EditorMutation
    public fun put(definition: BlockTypeDefinition)

    /**
     * [put]s every one of [types] as one update of the types, a name given twice keeping its last definition.
     */
    @EditorMutation
    public fun putAll(types: Collection<BlockTypeDefinition>): Unit = types.forEach(::put)

    @EditorMutation
    public fun createFolder(kind: FolderedKind, path: String)

    /**
     * Deletes the folder at [path], which must hold no definitions (in it or in its folders).
     */
    @EditorMutation
    public fun deleteFolder(kind: FolderedKind, path: String)

    @EditorMutation
    public fun delete(name: String)

    /**
     * Renames [oldName] to [newName], in the Events and Blocks of every type that refer to it too, keeping it selected if
     * it was.
     */
    @EditorMutation
    public fun rename(oldName: String, newName: String)

    /**
     * Throws away the changes made by hand to [name]'s generated code, or to the generated file [name] every project has
     * ([supportFilesChangedByHand]), so that Kubriko Creator updates it again.
     */
    @EditorMutation
    public fun discardChangesMadeByHand(name: String)

    /**
     * Turns the Actor type [name] into the user's own code ([BlockTypeRepository.convertToCode]), once every earlier
     * change is written, and takes it out of [types].
     *
     * @throws java.io.IOException If an earlier change couldn't be written or the class couldn't be moved, which leaves
     *   the type as it was.
     */
    @EditorMutation
    public suspend fun convertToCode(name: String)

    /**
     * Where the class of the Actor type [name] goes once it is converted to code, relative to the project root.
     */
    public fun convertedClassPath(name: String): String

    /**
     * The class the Actor type [name] becomes once it is converted to code ([BlockTypeRepository.convertedClass]), read
     * from its generated class: call it off the main thread.
     *
     * @throws java.io.IOException If it has no generated class yet, or it can't be read.
     */
    public fun convertedClass(name: String): String

    /**
     * Returns once the definitions were read from disk for the first time, or reading them failed, so the types hold
     * what the project has rather than nothing yet: a change judged or made before that would miss them, and be lost
     * when they arrive.
     */
    public suspend fun awaitLoaded()

    /**
     * Returns once every change made so far is written, or writing them failed; whether they all are on disk. What reads the
     * files next asks through the [awaitWrites] that has it say what it does if they aren't.
     */
    public suspend fun awaitWrites(): Boolean

    /**
     * What isn't on disk yet, and why, for telling the user what an action that reads the files goes ahead without.
     */
    public fun unsavedWrites(): UnsavedWrites

    /**
     * Reads the definitions again after they changed outside Kubriko Creator, returning once they are in memory, unless
     * a change is being made ([holdingReloads]) or one of a definition isn't written yet, or they can't be read, after
     * which they are read again.
     *
     * @param isPartOfChange Whether the change being made itself asks, which rewrote the files.
     * @return Whether what is in memory is what is on disk.
     */
    public suspend fun reload(isPartOfChange: Boolean = false): Boolean

    /**
     * Makes [change], from its validation to its end, taking nothing that changes outside meanwhile into memory until it is
     * made, so that it changes what it was validated against.
     */
    public suspend fun <T> holdingReloads(change: suspend () -> T): T

    /**
     * Brings the generated code in line with the types and the project's Scenes: after the Scenes changed, since a Scene's
     * music decides whether the game plays audio, after its files were put back to an earlier state, and once the project
     * may be changed again.
     */
    public fun regenerate()

    /**
     * [regenerate]s if the generated code isn't as it was left, as when one of its files was put back to an older version outside
     * Kubriko Creator, which no change of a definition tells. Does nothing while no code is generated, as while a definition
     * can't be read.
     */
    public suspend fun regenerateIfReplaced()
}

/**
 * Returns once every change made so far is on disk, for what reads the files next. If some couldn't be written, [onUnsaved]
 * is given them, and either returns from the caller or says why it goes on with the files as they are.
 */
public suspend inline fun BlockTypes.awaitWrites(onUnsaved: (UnsavedWrites) -> Unit) {
    if (!awaitWrites()) onUnsaved(unsavedWrites())
}
