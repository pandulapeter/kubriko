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
import com.pandulapeter.kubrikoCreator.actors.DefinitionPaths
import com.pandulapeter.kubrikoCreator.actors.EventDefinition
import com.pandulapeter.kubrikoCreator.actors.GeneratedCodeLocation
import com.pandulapeter.kubrikoCreator.actors.KotlinParent
import com.pandulapeter.kubrikoCreator.actors.KotlinWord
import com.pandulapeter.kubrikoCreator.actors.KotlinWordHistory
import com.pandulapeter.kubrikoCreator.actors.ManagerTypeDefinition
import com.pandulapeter.kubrikoCreator.actors.ProjectCustomBlocks
import com.pandulapeter.kubrikoCreator.actors.withActorTypeRenamed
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
    private val definitions = ProjectDefinitions { queue(it) }
    override val projectBlocks: StateFlow<List<EventDefinition>> = definitions.projectBlocks
    override val customEvents: StateFlow<List<CustomEventDefinition>> = definitions.customEvents
    override val words: StateFlow<List<KotlinWord>> = definitions.words
    override val wordHistory: StateFlow<KotlinWordHistory> = definitions.wordHistory
    override val kotlinParents: StateFlow<List<KotlinParent>> = definitions.kotlinParents
    private val _selectedName = MutableStateFlow<String?>(null)
    public val selectedName: StateFlow<String?> = _selectedName.asStateFlow()
    private val _changedByHand = MutableStateFlow(emptySet<String>())
    override val changedByHand: StateFlow<Set<String>> = _changedByHand.asStateFlow()
    private val _convertedNames = MutableStateFlow(emptyList<String>())
    override val convertedNames: StateFlow<List<String>> = _convertedNames.asStateFlow()
    private val _unreadableFiles = MutableStateFlow(emptyList<UnreadableBlockTypeFile>())
    override val unreadableFiles: StateFlow<List<UnreadableBlockTypeFile>> = _unreadableFiles.asStateFlow()

    /**
     * The folders on disk, by the kind of type they hold, with a type in them or not: as the last load found them and
     * this controller's changes left them since, so that a reload finds them the same.
     */
    private var knownFolders = emptyMap<BlockTypeKind, Set<String>>()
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
    private var managersNotCreated = emptySet<String>()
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
                knownFolders = withContext(ioDispatcher) { BlockTypeKind.entries.associateWith(repository::folders) }
                setUnreadableFiles(loaded.unreadableFiles)
                _convertedNames.value = loaded.convertedNames
                definitions.setLoaded(loaded)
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

    override suspend fun awaitLoaded() {
        _isLoaded.first { it }
    }

    override suspend fun awaitWrites(): Boolean {
        val wanted = queuedGeneration
        attemptedGeneration.first { it >= wanted }
        return writtenGeneration >= wanted
    }

    /**
     * Tries the changes left to write again now rather than after the retry's delay, as once the project's folder is back.
     */
    public fun retryWritesNow() {
        retryJob?.cancel()
        writeRequests.trySend(Unit)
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
            is FailedWrite.Subject.CustomEvent -> DefinitionPaths.customEventPath(subject.name)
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

    override val takenNames: List<String> get() = _types.value.map { it.name } + _unreadableFiles.value.map { it.name } + _convertedNames.value + definitions.customEvents.value.map { it.name }

    override operator fun get(name: String): BlockTypeDefinition? = if (name == ProjectCustomBlocks.TYPE_NAME) {
        ProjectCustomBlocks.standIn(definitions.projectBlocks.value)
    } else {
        _types.value.firstOrNull { it.name == name }
    }

    override fun actorType(name: String): ActorTypeDefinition? = _types.value.firstOrNull { it.name == name } as? ActorTypeDefinition

    override fun managerType(name: String): ManagerTypeDefinition? = _types.value.firstOrNull { it.name == name } as? ManagerTypeDefinition

    @EditorMutation
    override fun putProjectBlock(block: EventDefinition): Unit = definitions.putProjectBlock(block)

    @EditorMutation
    override fun deleteProjectBlock(name: String): Unit = definitions.deleteProjectBlock(name)

    @EditorMutation
    override fun putCustomEvent(event: CustomEventDefinition): Unit = definitions.putCustomEvent(event)

    @EditorMutation
    override fun deleteCustomEvent(name: String): Unit = definitions.deleteCustomEvent(name)

    @EditorMutation
    override fun put(definition: BlockTypeDefinition): Unit = putAll(listOf(definition))

    @EditorMutation
    override fun putAll(types: Collection<BlockTypeDefinition>) {
        types.lastOrNull { it.name == ProjectCustomBlocks.TYPE_NAME }?.let { definitions.putProjectBlocks(it.events) }
        val byName = types.filter { it.name != ProjectCustomBlocks.TYPE_NAME }.associateBy { it.name }
        if (byName.isEmpty()) return
        byName.values.filter { it.folder.isNotEmpty() }.forEach { knownFolders = knownFolders.withFolder(it.kind, it.folder) }
        setTypes(_types.value.filter { it.name !in byName } + byName.values)
        byName.values.forEach { queue(PendingWrite.Save(it)) }
    }

    @EditorMutation
    override fun createFolder(kind: BlockTypeKind, path: String) {
        knownFolders = knownFolders.withFolder(kind, path)
        setTypes(_types.value)
        queue(PendingWrite.CreateFolder(kind, path), haveTypesChanged = false)
    }

    @EditorMutation
    override fun deleteFolder(kind: BlockTypeKind, path: String) {
        knownFolders = knownFolders + (kind to knownFolders[kind].orEmpty().filterTo(mutableSetOf()) { it != path && !it.startsWith("$path/") })
        setTypes(_types.value)
        queue(PendingWrite.DeleteFolder(kind, path), haveTypesChanged = false)
    }

    @EditorMutation
    override fun delete(name: String) {
        // A deleted type leaves its folder behind, as a type moved out of it does.
        get(name)?.takeIf { it.folder.isNotEmpty() }?.let { deleted -> knownFolders = knownFolders.withFolder(deleted.kind, deleted.folder) }
        setTypes(_types.value.filter { it.name != name })
        if (_selectedName.value == name) _selectedName.value = null
        queue(PendingWrite.Delete(name))
    }

    @EditorMutation
    override fun rename(oldName: String, newName: String) {
        val isManagerType = get(oldName) is ManagerTypeDefinition
        fun withReferencesRenamed(definition: BlockTypeDefinition) = if (isManagerType) definition.withManagerRenamed(oldName, newName) else definition.withOtherActorTypeRenamed(oldName, newName)
        val renamed = _types.value.mapNotNull { definition ->
            val withReferences = withReferencesRenamed(definition)
            when {
                definition.name == oldName -> withReferences.withName(newName)
                withReferences != definition -> withReferences
                else -> null
            }
        }
        setTypes(_types.value.filter { definition -> definition.name != oldName && renamed.none { it.name == definition.name } } + renamed)
        if (_selectedName.value == oldName) _selectedName.value = newName
        renamed.forEach { definition -> queue(PendingWrite.Save(definition)) }
        definitions.putProjectBlocks(withReferencesRenamed(ProjectCustomBlocks.standIn(definitions.projectBlocks.value)).events)
        if (!isManagerType) definitions.customEvents.value.forEach { event -> event.withActorTypeRenamed(oldName, newName).takeIf { it != event }?.let(definitions::putCustomEvent) }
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
    override suspend fun reload(): Boolean {
        repeat(RELOAD_ATTEMPTS) {
            if (hasUnwritten) {
                isReloadRequested = true
                return false
            }
            val generation = typeGeneration
            val (loaded, storedFolders) = try {
                withContext(ioDispatcher) { repository.load() to BlockTypeKind.entries.associateWith(repository::folders) }
            } catch (exception: Exception) {
                if (exception is CancellationException) throw exception
                return false
            }
            if (generation == typeGeneration && pendingWrites.none { it.subject != null }) {
                if (loaded.types != _types.value || storedFolders != knownFolders || loaded.unreadableFiles != _unreadableFiles.value || loaded.convertedNames != _convertedNames.value || definitions.differFrom(loaded)) {
                    knownFolders = storedFolders
                    setUnreadableFiles(loaded.unreadableFiles)
                    _convertedNames.value = loaded.convertedNames
                    definitions.reload(loaded)
                    setTypes(loaded.types)
                    if (_selectedName.value.let { it != ProjectCustomBlocks.TYPE_NAME && it !in loaded.types.map { type -> type.name } }) _selectedName.value = null
                    queue(PendingWrite.Regenerate)
                }
                return true
            }
        }
        isReloadRequested = true
        return false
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
            sorted.filter { it.kind == kind && it.folder.isNotEmpty() }.fold(knownFolders[kind].orEmpty().withParents()) { folders, type -> folders + setOf(type.folder).withParents() }
        }
    }

    private fun Map<BlockTypeKind, Set<String>>.withFolder(kind: BlockTypeKind, path: String) = this + (kind to (get(kind).orEmpty() + path).withParents())

    private fun queue(write: PendingWrite, haveTypesChanged: Boolean = true) {
        pendingWrites += write.writtenBy(repository.currentWriters())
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
            val types = ProjectCustomBlocks.mergedInto(_types.value, definitions.projectBlocks.value)
            val customEvents = definitions.customEvents.value
            val unregenerated = if (_unreadableFiles.value.isEmpty() && !isReadOnly()) null else RegeneratedCode(changedByHand = _changedByHand.value, leftoversChangedByHand = leftoversChangedByHand, managersNotCreated = managersNotCreated)
            result = withContext(ioDispatcher) { batchWriter.write(batch, types, customEvents, unregenerated) }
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
                if (regenerated.managersNotCreated.any { it !in managersNotCreated }) listener.onManagersNotCreated(regenerated.managersNotCreated)
                managersNotCreated = regenerated.managersNotCreated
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
