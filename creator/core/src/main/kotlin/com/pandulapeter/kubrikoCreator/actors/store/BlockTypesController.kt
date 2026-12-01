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
import com.pandulapeter.kubrikoCreator.actors.DefinitionPaths
import com.pandulapeter.kubrikoCreator.actors.EventDefinition
import com.pandulapeter.kubrikoCreator.actors.GeneratedCodeLocation
import com.pandulapeter.kubrikoCreator.actors.ManagerTypeDefinition
import com.pandulapeter.kubrikoCreator.actors.ProjectCustomBlocks
import com.pandulapeter.kubrikoCreator.actors.withManagerRenamed
import com.pandulapeter.kubrikoCreator.actors.withOtherActorTypeRenamed
import com.pandulapeter.kubrikoCreator.actors.withParents
import com.pandulapeter.kubrikoCreator.foundation.EditorMutation
import com.pandulapeter.kubrikoCreator.project.KubrikoBuildFileChanges
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.IOException

/**
 * The block-built Actor types and Manager types of a project that opted in to them, and the one being edited.
 *
 * Changes show up immediately; writing them happens in the background, in order, in batches: the changes made within
 * [writeDelayInMilliseconds] of each other (typing into a field, for example) are written together, a type saved
 * several times is written once, a type deleted and saved again is saved in place of the delete (so its file is never
 * gone while the save fails), and the code is regenerated once per batch, from the types in memory. After each
 * batch, [syncBuildFiles] brings the project's Kubriko dependencies in line with the code. A write that fails stays queued
 * with everything after it, in order (so a renamed type's old file is deleted only once the new ones are written, and a
 * deleted type isn't read back), and is tried again with the next change, or after a while; nothing is regenerated until
 * it succeeds.
 *
 * While a definition file can't be read, the code isn't regenerated, nor are the build files synced, since code generated
 * without that type would break the build; the file is never written over or deleted. Neither happens while [isReadOnly]
 * either: the project was saved by a newer Kubriko Creator, whose code this one would generate wrongly.
 *
 * @param listener Told what the controller did; see [BlockTypesListener].
 */
public class BlockTypesController(
    private val repository: BlockTypeRepository,
    private val scope: CoroutineScope,
    private val ioDispatcher: CoroutineDispatcher,
    private val listener: BlockTypesListener,
    syncBuildFiles: () -> KubrikoBuildFileChanges? = { null },
    private val writeDelayInMilliseconds: Long = 0,
    private val isReadOnly: () -> Boolean = { false },
) : BlockTypes {
    private val _types = MutableStateFlow(emptyList<BlockTypeDefinition>())
    override val types: StateFlow<List<BlockTypeDefinition>> = _types.asStateFlow()
    private val _actorTypes = MutableStateFlow(emptyList<ActorTypeDefinition>())
    override val actorTypes: StateFlow<List<ActorTypeDefinition>> = _actorTypes.asStateFlow()
    private val _managerTypes = MutableStateFlow(emptyList<ManagerTypeDefinition>())
    override val managerTypes: StateFlow<List<ManagerTypeDefinition>> = _managerTypes.asStateFlow()
    private val _projectBlocks = MutableStateFlow(emptyList<EventDefinition>())
    override val projectBlocks: StateFlow<List<EventDefinition>> = _projectBlocks.asStateFlow()
    private val _selectedName = MutableStateFlow<String?>(null)
    public val selectedName: StateFlow<String?> = _selectedName.asStateFlow()
    private val _changedByHand = MutableStateFlow(emptySet<String>())
    override val changedByHand: StateFlow<Set<String>> = _changedByHand.asStateFlow()
    private val _convertedNames = MutableStateFlow(emptyList<String>())
    override val convertedNames: StateFlow<List<String>> = _convertedNames.asStateFlow()
    private val _unreadableFiles = MutableStateFlow(emptyList<UnreadableBlockTypeFile>())
    override val unreadableFiles: StateFlow<List<UnreadableBlockTypeFile>> = _unreadableFiles.asStateFlow()

    /**
     * The folders that exist without a type in them, by the kind of type they hold.
     */
    private var emptyFolders = emptyMap<BlockTypeKind, Set<String>>()
    private val _folders = MutableStateFlow(emptyMap<BlockTypeKind, Set<String>>())
    override val folders: StateFlow<Map<BlockTypeKind, Set<String>>> = _folders.asStateFlow()
    private val _isLoaded = MutableStateFlow(false)

    /**
     * Whether the types and their folders were read from disk, or reading them failed, so [types] and [folders] hold what
     * there is rather than nothing yet.
     */
    public val isLoaded: StateFlow<Boolean> = _isLoaded.asStateFlow()

    /**
     * The generated files of types that no longer exist that the last regeneration kept, since they were changed by hand.
     */
    private var leftoversChangedByHand = emptySet<String>()
    private val batchWriter = BlockTypeBatchWriter(repository, syncBuildFiles)
    private val pendingWrites = ArrayList<PendingWrite>()

    /**
     * The batch being written, which counts as unwritten until it is back on the main thread.
     */
    private var inFlight = emptyList<PendingWrite>()
    private val hasUnwritten get() = pendingWrites.isNotEmpty() || inFlight.isNotEmpty()
    private var havePendingTypesChanged = false
    private var isReloadRequested = false
    private val writeRequests = Channel<Unit>(Channel.CONFLATED)
    private var retryJob: Job? = null
    private var consecutiveFailures = 0

    /**
     * Raised for every queued write; a batch covers every generation up to the one current when it was taken.
     */
    private var queuedGeneration = 0L
    private val attemptedGeneration = MutableStateFlow(0L)
    private var writtenGeneration = 0L

    /**
     * Raised for every queued write that changes a definition or a folder, so a reload knows its result may be outdated.
     */
    private var typeGeneration = 0L
    private val _unwrittenCount = MutableStateFlow(0)

    /**
     * How many queued writes aren't on disk yet, the failed and the one being written included.
     */
    internal val unwrittenCount = _unwrittenCount.asStateFlow()
    private val _failure = MutableStateFlow<FailedWrite?>(null)

    /**
     * What the last batch couldn't write, or null if it succeeded.
     */
    internal val failure = _failure.asStateFlow()

    init {
        // The generated code of a project last opened in an older Kubriko Creator is brought up to date right away,
        // before the first build, so no classes loaded from it are outdated.
        queue(PendingWrite.Regenerate, haveTypesChanged = false)
        scope.launch {
            try {
                val loaded = withContext(ioDispatcher) { repository.load() }
                emptyFolders = withContext(ioDispatcher) { BlockTypeKind.entries.associateWith(repository::folders) }
                setUnreadableFiles(loaded.unreadableFiles)
                _convertedNames.value = loaded.convertedNames
                _projectBlocks.value = loaded.projectBlocks
                setTypes(loaded.types)
                listener.onFirstLoaded(_types.value)
            } catch (exception: Exception) {
                if (exception is CancellationException) throw exception
                setUnreadableFiles(listOf(UnreadableBlockTypeFile(DefinitionPaths.CREATOR_DIRECTORY, BlockTypeFileProblem.Unparsable(exception.message ?: exception.toString()))))
            }
            _isLoaded.value = true
            for (request in writeRequests) {
                delay(writeDelayInMilliseconds)
                try {
                    writePending()
                } catch (exception: Exception) {
                    if (exception is CancellationException) throw exception
                    currentCoroutineContext()[CoroutineExceptionHandler]?.handleException(currentCoroutineContext(), exception)
                }
            }
        }
    }

    override suspend fun awaitWrites(): Boolean {
        val wanted = queuedGeneration
        attemptedGeneration.first { it >= wanted }
        return writtenGeneration >= wanted
    }

    /**
     * Returns once no change is left to write, however many times a failed one has to be tried again.
     */
    public suspend fun awaitWritten() {
        _unwrittenCount.first { it == 0 }
    }

    /**
     * The types whose changes aren't on disk yet, sorted.
     */
    internal fun unsavedNames() = (inFlight + pendingWrites).mapNotNull { write ->
        when (val subject = write.subject) {
            is FailedWrite.Subject.Type -> subject.name
            is FailedWrite.Subject.ProjectBlock -> DefinitionPaths.projectBlockPath(subject.name)
            else -> null
        }
    }.distinct().sorted()

    override fun unsavedWrites(): UnsavedWrites = UnsavedWrites(
        subjects = unsavedNames().joinToString().ifEmpty { (_failure.value?.subject as? FailedWrite.Subject.Folder)?.path },
        reason = _failure.value?.reason.orEmpty(),
    )

    /**
     * Selects the type [name], or none; the workspace selects through its `SelectionController`, which closes the Scene shown.
     */
    public fun select(name: String?) {
        _selectedName.value = name
    }

    override val codeLocation: GeneratedCodeLocation? get() = repository.codeLocation

    override val takenNames: List<String> get() = _types.value.map { it.name } + _unreadableFiles.value.map { it.name } + _convertedNames.value

    override operator fun get(name: String): BlockTypeDefinition? = if (name == ProjectCustomBlocks.TYPE_NAME) {
        ProjectCustomBlocks.standIn(_projectBlocks.value)
    } else {
        _types.value.firstOrNull { it.name == name }
    }

    override fun actorType(name: String): ActorTypeDefinition? = _types.value.firstOrNull { it.name == name } as? ActorTypeDefinition

    override fun managerType(name: String): ManagerTypeDefinition? = _types.value.firstOrNull { it.name == name } as? ManagerTypeDefinition

    @EditorMutation
    override fun putProjectBlock(block: EventDefinition) {
        val name = checkNotNull(block.name)
        val blocks = _projectBlocks.value
        val index = blocks.indexOfFirst { it.name == name }
        putProjectBlocks(if (index < 0) blocks + block else blocks.toMutableList().also { it[index] = block })
    }

    /**
     * [loaded] in the order of the project custom Blocks shown now, those new to it after them, as loaded: Event indices
     * address them, in the editor and in the undo history, so a reload doesn't move those that stayed.
     */
    private fun inOrderOfThoseShown(loaded: List<EventDefinition>): List<EventDefinition> {
        val byName = loaded.associateBy { it.name }
        val shown = _projectBlocks.value.mapNotNull { byName[it.name] }
        val shownNames = shown.mapTo(HashSet()) { it.name }
        return shown + loaded.filter { it.name !in shownNames }
    }

    /**
     * Makes [blocks] the project custom Blocks, in their order, deleting the files of those gone before writing those
     * changed, so a name changing only its case keeps its file.
     */
    private fun putProjectBlocks(blocks: List<EventDefinition>) {
        val kept = blocks.filter { it.type.isCustomBlock && it.name != null }
        val before = _projectBlocks.value
        _projectBlocks.value = kept
        val keptNames = kept.mapTo(HashSet()) { it.name }
        before.mapNotNull { it.name }.filter { it !in keptNames }.forEach { queue(PendingWrite.DeleteProjectBlock(it)) }
        kept.filter { it !in before }.forEach { queue(PendingWrite.SaveProjectBlock(it)) }
    }

    @EditorMutation
    override fun deleteProjectBlock(name: String) {
        _projectBlocks.value = _projectBlocks.value.filter { it.name != name }
        queue(PendingWrite.DeleteProjectBlock(name))
    }

    @EditorMutation
    override fun put(definition: BlockTypeDefinition) {
        if (definition.name == ProjectCustomBlocks.TYPE_NAME) return putProjectBlocks(definition.events)
        // A type moved out of a folder leaves the folder behind, empty or not.
        get(definition.name)?.takeIf { it.folder.isNotEmpty() && it.folder != definition.folder }?.let { previous ->
            emptyFolders = emptyFolders.withFolder(previous.kind, previous.folder)
        }
        setTypes(_types.value.filter { it.name != definition.name } + definition)
        queue(PendingWrite.Save(definition))
    }

    @EditorMutation
    override fun createFolder(kind: BlockTypeKind, path: String) {
        emptyFolders = emptyFolders.withFolder(kind, path)
        setTypes(_types.value)
        queue(PendingWrite.CreateFolder(kind, path), haveTypesChanged = false)
    }

    @EditorMutation
    override fun deleteFolder(kind: BlockTypeKind, path: String) {
        emptyFolders = emptyFolders + (kind to emptyFolders[kind].orEmpty().filterTo(mutableSetOf()) { it != path && !it.startsWith("$path/") })
        setTypes(_types.value)
        queue(PendingWrite.DeleteFolder(kind, path), haveTypesChanged = false)
    }

    @EditorMutation
    override fun delete(name: String) {
        setTypes(_types.value.filter { it.name != name })
        if (_selectedName.value == name) _selectedName.value = null
        queue(PendingWrite.Delete(name))
    }

    @EditorMutation
    override fun rename(oldName: String, newName: String) {
        val isManagerType = get(oldName) is ManagerTypeDefinition
        val renamed = _types.value.mapNotNull { definition ->
            val withReferences = if (isManagerType) definition.withManagerRenamed(oldName, newName) else definition.withOtherActorTypeRenamed(oldName, newName)
            when {
                definition.name == oldName -> withReferences.withName(newName)
                withReferences != definition -> withReferences
                else -> null
            }
        }
        setTypes(_types.value.filter { definition -> definition.name != oldName && renamed.none { it.name == definition.name } } + renamed)
        if (_selectedName.value == oldName) _selectedName.value = newName
        renamed.forEach { definition -> queue(PendingWrite.Save(definition)) }
        queue(PendingWrite.Delete(oldName))
    }

    @EditorMutation
    override fun discardChangesMadeByHand(name: String): Unit = queue(PendingWrite.Overwrite(name))

    @EditorMutation
    override suspend fun convertToCode(name: String) {
        val definition = actorType(name) ?: throw IOException("$name isn't an Actor type.")
        if (!awaitWrites()) throw IOException("The changes before converting $name couldn't be saved.")
        withContext(ioDispatcher) { repository.convertToCode(definition) }
        // A reload that read the files before this would put the type back.
        typeGeneration++
        _convertedNames.value = (_convertedNames.value + name).sorted()
        setTypes(_types.value.filter { it.name != name })
        if (_selectedName.value == name) _selectedName.value = null
        // Written already, so only the code of the others is brought in line, which marks the Scene outdated.
        queue(PendingWrite.Regenerate)
    }

    override fun convertedClassPath(name: String): String = repository.convertedClassPath(name)

    override fun convertedClass(name: String): String = repository.convertedClass(name)

    /**
     * Brings the generated code in line with the types and the project's Scenes: after the Scenes changed, since a Scene's
     * music decides whether the game plays audio, and once the project may be changed again.
     */
    public fun regenerate(): Unit = queue(PendingWrite.Regenerate, haveTypesChanged = false)

    /**
     * Reads the definitions again after they changed outside Kubriko Creator (in IntelliJ, or through git), unless one
     * of Creator's own changes is still being written, in which case they are read once it is. While a write keeps
     * failing, they are read only after it succeeds, so the retried write wins over an outside change to the same file.
     */
    public fun reloadFromDisk() {
        if (hasUnwritten) {
            isReloadRequested = true
            return
        }
        scope.launch { reload() }
    }

    /**
     * Reads the definitions again, as [reloadFromDisk] does, returning once they are in memory, unless a change of a type
     * was queued while they were read, which is then read again.
     */
    override suspend fun reload() {
        repeat(RELOAD_ATTEMPTS) {
            if (hasUnwritten) {
                isReloadRequested = true
                return
            }
            val generation = typeGeneration
            val (loaded, storedFolders) = try {
                withContext(ioDispatcher) { repository.load() to BlockTypeKind.entries.associateWith(repository::folders) }
            } catch (exception: Exception) {
                if (exception is CancellationException) throw exception
                return
            }
            if (generation == typeGeneration && pendingWrites.none { it.subject != null }) {
                val projectBlocks = inOrderOfThoseShown(loaded.projectBlocks)
                if (loaded.types != _types.value || storedFolders != emptyFolders || loaded.unreadableFiles != _unreadableFiles.value || loaded.convertedNames != _convertedNames.value || projectBlocks != _projectBlocks.value) {
                    emptyFolders = storedFolders
                    setUnreadableFiles(loaded.unreadableFiles)
                    _convertedNames.value = loaded.convertedNames
                    _projectBlocks.value = projectBlocks
                    setTypes(loaded.types)
                    if (_selectedName.value.let { it != ProjectCustomBlocks.TYPE_NAME && it !in loaded.types.map { type -> type.name } }) _selectedName.value = null
                    queue(PendingWrite.Regenerate)
                }
                return
            }
        }
        isReloadRequested = true
    }

    private fun setUnreadableFiles(files: List<UnreadableBlockTypeFile>) {
        val previous = _unreadableFiles.value
        _unreadableFiles.value = files
        files.filter { it !in previous }.forEach(listener::onFileUnreadable)
        if (files.isEmpty() && previous.isNotEmpty()) listener.onFilesReadableAgain()
    }

    private fun setTypes(types: List<BlockTypeDefinition>) {
        val sorted = types.sortedBy { it.name }
        _types.value = sorted
        _actorTypes.value = sorted.filterIsInstance<ActorTypeDefinition>()
        _managerTypes.value = sorted.filterIsInstance<ManagerTypeDefinition>()
        _folders.value = BlockTypeKind.entries.associateWith { kind ->
            sorted.filter { it.kind == kind && it.folder.isNotEmpty() }.fold(emptyFolders[kind].orEmpty().withParents()) { folders, type -> folders + setOf(type.folder).withParents() }
        }
    }

    private fun Map<BlockTypeKind, Set<String>>.withFolder(kind: BlockTypeKind, path: String) = this + (kind to get(kind).orEmpty() + path)

    private fun queue(write: PendingWrite, haveTypesChanged: Boolean = true) {
        pendingWrites += write
        if (haveTypesChanged) havePendingTypesChanged = true
        queuedGeneration++
        if (write.subject != null) typeGeneration++
        updateUnwrittenCount()
        retryJob?.cancel()
        writeRequests.trySend(Unit)
    }

    private fun updateUnwrittenCount() {
        _unwrittenCount.value = pendingWrites.size + inFlight.size
    }

    /**
     * Writes every change queued so far as one batch, then regenerates the code from the types as they are in memory.
     */
    private suspend fun writePending() {
        if (pendingWrites.isEmpty()) return
        val batch = PendingWrite.withoutOverwrittenSaves(pendingWrites.toList())
        pendingWrites.clear()
        // This batch covers the requests made so far, so a failed one waits for its retry rather than going again at once.
        writeRequests.tryReceive()
        inFlight = batch
        val takenGeneration = queuedGeneration
        val haveTypesChanged = havePendingTypesChanged
        havePendingTypesChanged = false
        var result: BatchResult? = null
        try {
            val types = ProjectCustomBlocks.mergedInto(_types.value, _projectBlocks.value)
            val unregenerated = if (_unreadableFiles.value.isEmpty() && !isReadOnly()) null else RegeneratedCode(changedByHand = _changedByHand.value, leftoversChangedByHand = leftoversChangedByHand)
            result = withContext(ioDispatcher) { batchWriter.write(batch, types, unregenerated) }
        } finally {
            inFlight = emptyList()
            val completed = result
            if (completed?.failure != null) {
                pendingWrites.addAll(0, completed.unwrittenPartOf(batch))
                havePendingTypesChanged = havePendingTypesChanged || haveTypesChanged
            } else if (completed != null) {
                writtenGeneration = takenGeneration
            }
            updateUnwrittenCount()
            attemptedGeneration.value = takenGeneration
        }
        try {
            val completed = checkNotNull(result)
            val failure = completed.failure
            val regenerated = completed.regenerated
            if (failure != null) {
                reportFailure(FailedWrite.of(failure.write?.subject ?: FailedWrite.Subject.GeneratedCode, failure.exception))
            } else if (regenerated != null) {
                consecutiveFailures = 0
                if (_failure.value != null) {
                    _failure.value = null
                    listener.onSavedAgain()
                }
                _changedByHand.value = regenerated.changedByHand
                if (regenerated.removedLeftovers.isNotEmpty()) listener.onLeftoversRemoved(regenerated.removedLeftovers)
                regenerated.leftoversChangedByHand.filter { it !in leftoversChangedByHand }.sorted().forEach(listener::onLeftoverChangedByHand)
                leftoversChangedByHand = regenerated.leftoversChangedByHand
                completed.buildFileChanges?.let(listener::onBuildFilesSynced)
                listener.onSaved(haveTypesChanged)
            }
        } finally {
            if (isReloadRequested && !hasUnwritten) {
                isReloadRequested = false
                scope.launch { reload() }
            }
        }
    }

    private fun reportFailure(failure: FailedWrite) {
        val previous = _failure.value
        _failure.value = failure
        consecutiveFailures++
        val retryDelay = RETRY_DELAYS[minOf(consecutiveFailures, RETRY_DELAYS.size) - 1]
        retryJob?.cancel()
        retryJob = scope.launch {
            delay(retryDelay)
            writeRequests.trySend(Unit)
        }
        if (failure != previous) listener.onSaveFailed(failure)
    }

    private companion object {
        const val RELOAD_ATTEMPTS = 5
        val RETRY_DELAYS = longArrayOf(2_000, 10_000, 30_000)
    }
}
