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
import com.pandulapeter.kubrikoCreator.actors.DefinitionKinds
import com.pandulapeter.kubrikoCreator.actors.DefinitionPaths
import com.pandulapeter.kubrikoCreator.actors.DefinitionSets
import com.pandulapeter.kubrikoCreator.actors.EventDefinition
import com.pandulapeter.kubrikoCreator.actors.GeneratedCodeLocation
import com.pandulapeter.kubrikoCreator.actors.KotlinParent
import com.pandulapeter.kubrikoCreator.actors.KotlinWord
import com.pandulapeter.kubrikoCreator.actors.KotlinWordHistory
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

    /**
     * The project custom Blocks, by name, as they were last saved.
     */
    val storedProjectBlocks = LinkedHashMap<String, EventDefinition>()

    /**
     * The custom Events, by name, as they were last saved.
     */
    val storedCustomEvents = LinkedHashMap<String, CustomEventDefinition>()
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

    var loadFailure: Throwable? = null
    var regenerateFailure: Throwable? = null

    override fun read(): LoadedBlockTypes {
        loadCount++
        val definitions = DefinitionSets.EMPTY
            .with(DefinitionKinds.PROJECT_BLOCKS, storedProjectBlocks.values.sortedBy { it.name })
            .with(DefinitionKinds.CUSTOM_EVENTS, storedCustomEvents.values.sortedBy { it.name })
        val loaded = loadFailure?.let { throw it } ?: LoadedBlockTypes(stored.values.sortedBy { it.name }, unreadableFiles, converted.keys.sorted(), definitions, words, kotlinParents, kotlinManagers, wordHistory)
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
     * The types the code was last regenerated from, as the controller gave them (project custom Blocks merged in).
     */
    var lastRegenerated: List<BlockTypeDefinition> = emptyList()
        private set

    /**
     * The custom Events the code was last regenerated with.
     */
    var lastRegeneratedCustomEvents: List<CustomEventDefinition> = emptyList()
        private set

    /**
     * The names of the types of every regeneration, in order.
     */
    val regeneratedNames = mutableListOf<List<String>>()

    override fun regenerate(definitions: List<BlockTypeDefinition>, overwriting: Set<String>, customEvents: List<CustomEventDefinition>): RegeneratedCode {
        if (isFailing) throw IOException("Disk full.")
        regenerateFailure?.let { throw it }
        writes += if (overwriting.isEmpty()) "regenerate" else "regenerate overwriting ${overwriting.sorted().joinToString()}"
        lastRegenerated = definitions
        regeneratedNames += definitions.map { it.name }
        lastRegeneratedCustomEvents = customEvents
        return RegeneratedCode(changedByHand - overwriting, removedLeftovers, leftoversChangedByHand, managersNotCreated, supportFilesChangedByHand - overwriting)
    }

    val folders = mutableMapOf<BlockTypeKind, MutableSet<String>>()

    override fun folders(kind: BlockTypeKind): Set<String> = (folders[kind].orEmpty() + stored.values.filter { it.kind == kind }.map { it.folder })
        .flatMapTo(sortedSetOf(), ::withParents)

    override fun createFolder(kind: BlockTypeKind, path: String) {
        if (path in failingNames) throw IOException("Locked.")
        writes += "create folder $path"
        folders.getOrPut(kind) { mutableSetOf() } += path
    }

    override fun deleteFolder(kind: BlockTypeKind, path: String) {
        if (path in failingNames) throw IOException("Locked.")
        writes += "delete folder $path"
        val explicit = folders.getOrPut(kind) { mutableSetOf() }
        explicit += withParents(path) - path
        if (stored.values.none { it.kind == kind && (it.folder == path || it.folder.startsWith("$path/")) }) {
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

    override fun saveProjectBlock(block: EventDefinition) {
        if (isFailing) throw IOException("Disk full.")
        val name = checkNotNull(block.name)
        if (name in failingNames) throw IOException("Locked.")
        requireReadable(DefinitionPaths.projectBlockPath(name))
        writes += "save block $name"
        storedProjectBlocks[name] = block
    }

    override fun saveCustomEvent(event: CustomEventDefinition) {
        if (isFailing) throw IOException("Disk full.")
        if (event.name in failingNames) throw IOException("Locked.")
        requireReadable(DefinitionPaths.customEventPath(event.name))
        writes += "save event ${event.name}"
        storedCustomEvents[event.name] = event
    }

    override fun deleteCustomEvent(name: String) {
        if (isFailing) throw IOException("Disk full.")
        if (name in failingNames) throw IOException("Locked.")
        writes += "delete event $name"
        storedCustomEvents.remove(name)
    }

    override fun deleteProjectBlock(name: String) {
        if (isFailing) throw IOException("Disk full.")
        if (name in failingNames) throw IOException("Locked.")
        writes += "delete block $name"
        storedProjectBlocks.remove(name)
    }

    override fun renameProjectBlockCase(oldName: String, newName: String) {
        if (isFailing) throw IOException("Disk full.")
        if (oldName in failingNames || newName in failingNames) throw IOException("Locked.")
        writes += "rename case of block $oldName to $newName"
        storedProjectBlocks.remove(oldName)?.let { storedProjectBlocks[newName] = it.copy(name = newName) }
    }

    override fun renameCustomEventCase(oldName: String, newName: String) {
        if (isFailing) throw IOException("Disk full.")
        if (oldName in failingNames || newName in failingNames) throw IOException("Locked.")
        writes += "rename case of event $oldName to $newName"
        storedCustomEvents.remove(oldName)?.let { storedCustomEvents[newName] = it.copy(name = newName) }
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
