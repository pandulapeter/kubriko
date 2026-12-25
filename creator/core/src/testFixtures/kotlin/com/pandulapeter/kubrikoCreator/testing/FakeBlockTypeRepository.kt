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
import com.pandulapeter.kubrikoCreator.actors.BlockTypeDefinition
import com.pandulapeter.kubrikoCreator.actors.BlockTypeKind
import com.pandulapeter.kubrikoCreator.actors.CustomEventDefinition
import com.pandulapeter.kubrikoCreator.actors.DefinitionKind
import com.pandulapeter.kubrikoCreator.actors.DefinitionKinds
import com.pandulapeter.kubrikoCreator.actors.DefinitionPaths
import com.pandulapeter.kubrikoCreator.actors.DefinitionSets
import com.pandulapeter.kubrikoCreator.actors.EventDefinition
import com.pandulapeter.kubrikoCreator.actors.FolderedKind
import com.pandulapeter.kubrikoCreator.actors.GeneratedCodeLocation
import com.pandulapeter.kubrikoCreator.actors.KotlinParent
import com.pandulapeter.kubrikoCreator.actors.KotlinWord
import com.pandulapeter.kubrikoCreator.actors.KotlinWordHistory
import com.pandulapeter.kubrikoCreator.actors.ProjectModel
import com.pandulapeter.kubrikoCreator.actors.store.BlockTypeFileProblem
import com.pandulapeter.kubrikoCreator.actors.store.BlockTypeRepository
import com.pandulapeter.kubrikoCreator.actors.store.LoadedBlockTypes
import com.pandulapeter.kubrikoCreator.actors.store.RegeneratedCode
import com.pandulapeter.kubrikoCreator.actors.store.UnreadableBlockTypeFile
import com.pandulapeter.kubrikoCreator.actors.store.UnreadableDefinitionException
import java.io.IOException

public class FakeBlockTypeRepository(
    initial: List<BlockTypeDefinition> = emptyList(),
    override val codeLocation: GeneratedCodeLocation? = null,
) : BlockTypeRepository {
    val stored = initial.associateBy { it.name }.toMutableMap()

    private val definitionsByKind = HashMap<DefinitionKind<*>, MutableMap<String, Any>>()

    /**
     * The project-wide definitions of [kind], by name, as they were last saved.
     */
    @Suppress("UNCHECKED_CAST")
    fun <T : Any> storedDefinitions(kind: DefinitionKind<T>): MutableMap<String, T> = definitionsByKind.getOrPut(kind) { LinkedHashMap() } as MutableMap<String, T>

    val storedProjectBlocks: MutableMap<String, EventDefinition> get() = storedDefinitions(DefinitionKinds.PROJECT_BLOCKS)
    val storedCustomEvents: MutableMap<String, CustomEventDefinition> get() = storedDefinitions(DefinitionKinds.CUSTOM_EVENTS)
    val writes = mutableListOf<String>()
    var isFailing = false

    /**
     * The types whose save or delete throws, and the folders whose creation or deletion does.
     */
    val failingNames = mutableSetOf<String>()

    /**
     * The types whose save throws, while their delete succeeds.
     */
    val failingSaveNames = mutableSetOf<String>()

    /**
     * Called at the end of every [read], after the files were read, as if something happened meanwhile.
     */
    var onLoad: () -> Unit = {}
    var loadCount = 0

    /**
     * The files [read] can't read, which nothing is written over.
     */
    var unreadableFiles = emptyList<UnreadableBlockTypeFile>()

    /**
     * Called as a save is refused since its file is among [unreadableFiles], as if something happened right after.
     */
    var onRefused: () -> Unit = {}

    override fun requireReadable(path: String) {
        val unreadable = unreadableFiles.firstOrNull { it.path == path } ?: return
        onRefused()
        throw UnreadableDefinitionException(unreadable)
    }

    /**
     * What was kept of the definitions that weren't saved, by path, and whether keeping more fails.
     */
    val keptDropped = LinkedHashMap<String, String>()
    var isKeepingFailing = false

    override fun keepDropped(texts: Map<String, String>): List<String> {
        if (isKeepingFailing) throw IOException("Disk full.")
        keptDropped += texts
        return texts.keys.map { "kept/${it.substringAfterLast('/')}" }
    }

    var wordHistory = KotlinWordHistory()
    var words = emptyList<KotlinWord>()
        set(value) {
            field = value
            wordHistory = wordHistory.after(value)
        }
    var kotlinParents = emptyList<KotlinParent>()
    var kotlinManagers = emptyList<String>()
    var handWrittenTypeIds = emptyList<String>()

    var loadFailure: Throwable? = null
    var regenerateFailure: Throwable? = null

    override fun read(): LoadedBlockTypes {
        loadCount++
        val misnamed = ArrayList<UnreadableBlockTypeFile>()
        // One moved by a case rename holds its old name until it is saved, as its file does.
        fun <T : Any> DefinitionSets.withStored(kind: DefinitionKind<T>) = with(
            kind,
            storedDefinitions(kind).toSortedMap().mapNotNull { (name, definition) ->
                val held = checkNotNull(kind.nameOf(definition))
                if (held != name) misnamed += UnreadableBlockTypeFile(kind.pathOf(name, kind.folderOf(definition)), BlockTypeFileProblem.NameMismatch(held))
                definition.takeIf { held == name }
            },
        )
        val definitions = DefinitionKinds.all.fold(DefinitionSets.EMPTY) { sets, kind -> sets.withStored(kind) }
        val loaded = loadFailure?.let { throw it } ?: LoadedBlockTypes(stored.values.sortedBy { it.name }, unreadableFiles + misnamed, converted.keys.sorted(), definitions, words, kotlinParents, kotlinManagers, wordHistory, handWrittenTypeIds)
        onLoad()
        return loaded
    }

    var changedByHand = emptySet<String>()

    /**
     * Who the writes made right now are by, as [currentWriters] tells the controller.
     */
    var writers = emptySet<String>()

    /**
     * Who each type was last saved for, by its name, as [writingAs] named them.
     */
    val savedBy = HashMap<String, Set<String>>()
    private var writingWriters = emptySet<String>()

    override fun currentWriters(): Set<String> = writers

    override fun <T> writingAs(writers: Set<String>, write: () -> T): T {
        writingWriters = writers
        try {
            return write()
        } finally {
            writingWriters = emptySet()
        }
    }

    override fun save(definition: BlockTypeDefinition, isReplacing: Boolean) {
        if (isFailing) throw IOException("Disk full.")
        if (definition.name in failingNames || definition.name in failingSaveNames) throw IOException("Locked.")
        requireReadable(DefinitionPaths.definitionPath(definition))
        savedBy[definition.name] = writingWriters
        writes += if (isReplacing) "replace ${definition.name}" else "save ${definition.name}"
        stored[definition.name]?.takeIf { it.folder != definition.folder }?.let(::keepFolderOf)
        stored[definition.name] = definition
    }

    var removedLeftovers = emptyList<String>()
    var leftoversChangedByHand = emptySet<String>()
    var managersNotCreated = emptySet<String>()
    var supportFilesChangedByHand = emptySet<String>()

    /**
     * The types the code was last regenerated from, each with the project custom Blocks it calls.
     */
    var lastRegenerated: List<BlockTypeDefinition> = emptyList()
        private set

    /**
     * The names of the types of every regeneration, in order.
     */
    val regeneratedNames = mutableListOf<List<String>>()

    override fun regenerate(project: ProjectModel, overwriting: Set<String>): RegeneratedCode {
        if (isFailing) throw IOException("Disk full.")
        regenerateFailure?.let { throw it }
        writes += if (overwriting.isEmpty()) "regenerate" else "regenerate overwriting ${overwriting.sorted().joinToString()}"
        lastRegenerated = project.typesAsGenerated
        regeneratedNames += project.types.map { it.name }
        return RegeneratedCode(changedByHand - overwriting, removedLeftovers, leftoversChangedByHand, managersNotCreated, supportFilesChangedByHand - overwriting)
    }

    val folders = mutableMapOf<FolderedKind, MutableSet<String>>()

    override fun folders(kind: FolderedKind): Set<String> = (folders[kind].orEmpty() + foldersInUse(kind)).flatMapTo(sortedSetOf(), ::withParents)

    private fun foldersInUse(kind: FolderedKind): List<String> = when (kind) {
        is BlockTypeKind -> stored.values.filter { it.kind == kind }.map { it.folder }
        is DefinitionKind<*> -> storedFoldersOf(kind)
    }

    private fun <T : Any> storedFoldersOf(kind: DefinitionKind<T>) = storedDefinitions(kind).values.map(kind::folderOf)

    override fun createFolder(kind: FolderedKind, path: String) {
        if (path in failingNames) throw IOException("Locked.")
        writes += "create folder $path"
        folders.getOrPut(kind) { mutableSetOf() } += path
    }

    override fun deleteFolder(kind: FolderedKind, path: String) {
        if (path in failingNames) throw IOException("Locked.")
        writes += "delete folder $path"
        val explicit = folders.getOrPut(kind) { mutableSetOf() }
        explicit += withParents(path) - path
        if (foldersInUse(kind).none { it == path || it.startsWith("$path/") }) {
            explicit.removeAll { it == path || it.startsWith("$path/") }
        }
    }

    /**
     * The Actor types converted to code, by name, as they were then.
     */
    val converted = mutableMapOf<String, ActorTypeDefinition>()

    /**
     * Called once a type is converted, as if something happened right after.
     */
    var onConverted: () -> Unit = {}

    override fun convertToCode(definition: ActorTypeDefinition) {
        if (isFailing) throw IOException("Disk full.")
        if (definition.name in failingNames) throw IOException("Locked.")
        writes += "convert ${definition.name}"
        stored.remove(definition.name)
        converted[definition.name] = definition
        onConverted()
    }

    override fun convertedClassPath(name: String): String = "src/$name.kt"

    override fun convertedClass(name: String): String = if (name in stored) "class $name\n" else throw IOException("$name has no generated class.")

    override fun <T : Any> saveDefinition(kind: DefinitionKind<T>, definition: T) {
        if (isFailing) throw IOException("Disk full.")
        val name = checkNotNull(kind.nameOf(definition))
        if (name in failingNames) throw IOException("Locked.")
        requireReadable(kind.locationOf(definition))
        writes += "save $kind $name"
        keepFolderOf(kind, storedDefinitions(kind).put(name, definition))
    }

    override fun deleteDefinition(kind: DefinitionKind<*>, name: String) {
        if (isFailing) throw IOException("Disk full.")
        if (name in failingNames) throw IOException("Locked.")
        writes += "delete $kind $name"
        removeDefinition(kind, name)
    }

    private fun <T : Any> removeDefinition(kind: DefinitionKind<T>, name: String) = keepFolderOf(kind, storedDefinitions(kind).remove(name))

    /**
     * Keeps the folder [previous] was in, as [keepFolderOf] does a type's.
     */
    private fun <T : Any> keepFolderOf(kind: DefinitionKind<T>, previous: T?) {
        if (previous != null && kind.folderOf(previous).isNotEmpty()) folders.getOrPut(kind) { mutableSetOf() } += withParents(kind.folderOf(previous))
    }

    override fun renameDefinitionCase(kind: DefinitionKind<*>, oldName: String, newName: String) {
        if (isFailing) throw IOException("Disk full.")
        if (oldName in failingNames || newName in failingNames) throw IOException("Locked.")
        writes += "rename case of $kind $oldName to $newName"
        definitionsByKind[kind]?.run { remove(oldName)?.let { put(newName, it) } }
    }

    override fun renameCase(kind: BlockTypeKind, oldName: String, newName: String) {
        if (isFailing) throw IOException("Disk full.")
        if (oldName in failingNames || newName in failingNames) throw IOException("Locked.")
        writes += "rename case $oldName to $newName"
        stored.remove(oldName)?.let { stored[newName] = it.withName(newName) }
    }

    override fun delete(name: String) {
        if (isFailing) throw IOException("Disk full.")
        if (name in failingNames) throw IOException("Locked.")
        writes += "delete $name"
        stored.remove(name)?.let(::keepFolderOf)
    }

    /**
     * Keeps the folder [definition] was in, which stays on disk once the type leaves it.
     */
    private fun keepFolderOf(definition: BlockTypeDefinition) {
        folders.getOrPut(definition.kind) { mutableSetOf() } += withParents(definition.folder)
    }

    private fun withParents(path: String) = path.split('/').filter { it.isNotEmpty() }.runningReduce { parent, name -> "$parent/$name" }
}
