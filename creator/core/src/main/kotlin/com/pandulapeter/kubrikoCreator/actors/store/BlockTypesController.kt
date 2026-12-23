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
import com.pandulapeter.kubrikoCreator.actors.DefinitionKind
import com.pandulapeter.kubrikoCreator.actors.DefinitionKinds
import com.pandulapeter.kubrikoCreator.actors.DefinitionPaths
import com.pandulapeter.kubrikoCreator.actors.GeneratedCodeLocation
import com.pandulapeter.kubrikoCreator.actors.KotlinParent
import com.pandulapeter.kubrikoCreator.actors.KotlinWord
import com.pandulapeter.kubrikoCreator.actors.KotlinWordHistory
import com.pandulapeter.kubrikoCreator.actors.ManagerTypeDefinition
import com.pandulapeter.kubrikoCreator.actors.NamedKind
import com.pandulapeter.kubrikoCreator.actors.ProjectCustomBlocks
import com.pandulapeter.kubrikoCreator.actors.ProjectModel
import com.pandulapeter.kubrikoCreator.actors.renaming
import com.pandulapeter.kubrikoCreator.actors.withManagerRenamed
import com.pandulapeter.kubrikoCreator.actors.withOtherActorTypeRenamed
import com.pandulapeter.kubrikoCreator.actors.withParents
import com.pandulapeter.kubrikoCreator.foundation.EditorMutation
import com.pandulapeter.kubrikoCreator.project.KubrikoBuildFileChanges
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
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
 * either: the project was saved by a newer Kubriko Creator, whose code this one would generate wrongly. The changes to a
 * type whose file turns out to be unreadable only when they are written are kept aside and dropped, with the rest of a
 * rename they were part of, and the files are read again.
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
    override val words: StateFlow<List<KotlinWord>> = definitions.words
    override val wordHistory: StateFlow<KotlinWordHistory> = definitions.wordHistory
    override val kotlinParents: StateFlow<List<KotlinParent>> = definitions.kotlinParents
    private val _model = MutableStateFlow(ProjectModel.EMPTY)
    override val model: StateFlow<ProjectModel> = _model.asStateFlow()

    /**
     * How many [changing] calls are being made, one inside the other, and whether one of them queued a write.
     */
    private var changeDepth = 0
    private var isBatchRequested = false
    private val _selectedName = MutableStateFlow<String?>(null)
    public val selectedName: StateFlow<String?> = _selectedName.asStateFlow()
    private val _selectionIdentity = MutableStateFlow(0)

    /**
     * What tells the type selected apart from the one before it, whatever it is called: raised when another one is
     * selected, and the same while the selected one is renamed.
     */
    public val selectionIdentity: StateFlow<Int> = _selectionIdentity.asStateFlow()
    private val findings = RegenerationFindings(listener)
    override val changedByHand: StateFlow<Set<String>> = findings.changedByHand
    override val supportFilesChangedByHand: StateFlow<Set<String>> = findings.supportFilesChangedByHand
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

    private val batchWriter = BlockTypeBatchWriter(repository, syncBuildFiles)
    private val writes = WriteQueue()
    private var isReloadRequested = false

    /**
     * What the last batch left out because its files can't be read, until the reload it asks for has the code regenerated.
     */
    private var refused = emptyMap<FailedWrite.Subject, UnreadableDefinitionException>()

    /**
     * The names whose changes made by hand the next regeneration writes over, however many batches end without one.
     */
    private val overwriting = LinkedHashSet<String>()
    private val writeRequests = Channel<Unit>(Channel.CONFLATED)
    private val readRetries = ReadRetries(scope, ::reloadFromDisk)
    private val retries = WriteRetries(scope, listener) { writeRequests.trySend(Unit) }

    /**
     * Held by a batch from its snapshot of the types to its result, by a conversion until the converted type is out of them,
     * so a batch never regenerates the class of a type converted meanwhile, and by a load until its result is taken or
     * dropped, so that nothing is written between memory and [repository] taking it.
     */
    private val writing = Mutex()
    internal val unwrittenCount get() = writes.unwrittenCount

    /**
     * What the last batch couldn't write, or null if it succeeded.
     */
    internal val failure = retries.failure

    init {
        // The generated code of a project last opened in an older Kubriko Creator is brought up to date right away,
        // before the first build, so no classes loaded from it are outdated.
        queue(PendingWrite.Regenerate, haveTypesChanged = false)
        scope.launch {
            try {
                writing.withLock {
                    val (loaded, storedFolders) = readRepository()
                    knownFolders = storedFolders
                    setUnreadableFiles(loaded.unreadableFiles)
                    _convertedNames.value = loaded.convertedNames
                    changing {
                        definitions.setLoaded(loaded)
                        setTypes(loaded.types)
                    }
                    withContext(ioDispatcher) { repository.onReadTaken() }
                    readAgainIfUnopened(loaded)
                }
                listener.onFirstLoaded(_types.value)
            } catch (exception: Throwable) {
                if (exception is CancellationException) throw exception
                setUnreadableFiles(listOf(UnreadableBlockTypeFile(DefinitionPaths.CREATOR_DIRECTORY, BlockTypeFileProblem.Unparsable(exception.message ?: exception.toString()))))
                readRetries.onFailed()
            }
            _isLoaded.value = true
            for (request in writeRequests) {
                delay(writeDelayInMilliseconds)
                try {
                    writePending()
                } catch (exception: Throwable) {
                    if (exception is CancellationException) throw exception
                    currentCoroutineContext()[CoroutineExceptionHandler]?.handleException(currentCoroutineContext(), exception)
                }
            }
        }
    }

    override suspend fun awaitLoaded() {
        _isLoaded.first { it }
    }

    override suspend fun awaitWrites(): Boolean = writes.awaitAttempted()

    /**
     * Tries the changes left to write again now rather than after the retry's delay, as once the project's folder is back.
     */
    public fun retryWritesNow() {
        retries.cancel()
        writeRequests.trySend(Unit)
    }

    /**
     * Returns once no change is left to write, however many times a failed one has to be tried again.
     */
    public suspend fun awaitWritten(): Unit = writes.awaitEmpty()

    internal fun unsavedNames() = writes.unsavedNames()

    override fun unsavedWrites(): UnsavedWrites = UnsavedWrites(
        subjects = unsavedNames().ifEmpty { listOfNotNull((failure.value?.subject as? FailedWrite.Subject.Folder)?.path) }
            .ifEmpty { refused.values.map { it.file.name }.distinct() }
            .joinToString().ifEmpty { null },
        reason = failure.value?.reason ?: refused.values.firstOrNull()?.message.orEmpty(),
    )

    /**
     * Selects the type [name], or none; the workspace selects through its `SelectionController`, which closes the Scene shown.
     */
    public fun select(name: String?) {
        if (name != null && name != _selectedName.value) _selectionIdentity.value++
        _selectedName.value = name
    }

    override val codeLocation: GeneratedCodeLocation? get() = repository.codeLocation

    override val takenNames: List<String> get() = (_types.value.map { it.name } + _unreadableFiles.value.map { it.name } + _convertedNames.value + definitions.namesSharedWithTypes).distinct()

    override operator fun get(name: String): BlockTypeDefinition? = if (name == ProjectCustomBlocks.TYPE_NAME) {
        ProjectCustomBlocks.standIn(projectBlocks.value)
    } else {
        _types.value.firstOrNull { it.name == name }
    }

    override fun actorType(name: String): ActorTypeDefinition? = _types.value.firstOrNull { it.name == name } as? ActorTypeDefinition

    override fun managerType(name: String): ManagerTypeDefinition? = _types.value.firstOrNull { it.name == name } as? ManagerTypeDefinition

    override fun <T : Any> definitions(kind: DefinitionKind<T>): StateFlow<List<T>> = definitions[kind].all

    @EditorMutation
    override fun <T : Any> replaceDefinitions(kind: DefinitionKind<T>, put: List<T>, delete: List<String>): Unit = changing { definitions[kind].replace(put, delete) }

    @EditorMutation
    override fun put(definition: BlockTypeDefinition): Unit = putAll(listOf(definition))

    @EditorMutation
    override fun putAll(types: Collection<BlockTypeDefinition>): Unit = changing {
        types.lastOrNull { it.name == ProjectCustomBlocks.TYPE_NAME }?.let { definitions[DefinitionKinds.PROJECT_BLOCKS].setAll(it.events) }
        val byName = types.filter { it.name != ProjectCustomBlocks.TYPE_NAME }.associateBy { it.name }
        if (byName.isEmpty()) return@changing
        byName.values.filter { it.folder.isNotEmpty() }.forEach { knownFolders = knownFolders.withFolder(it.kind, it.folder) }
        setTypes(_types.value.filter { it.name !in byName } + byName.values)
        byName.values.forEach { queue(PendingWrite.Save(it)) }
    }

    @EditorMutation
    override fun createFolder(kind: BlockTypeKind, path: String) {
        knownFolders = knownFolders.withFolder(kind, path)
        updateFolders()
        queue(PendingWrite.CreateFolder(kind, path), haveTypesChanged = false)
    }

    @EditorMutation
    override fun deleteFolder(kind: BlockTypeKind, path: String) {
        knownFolders = knownFolders + (kind to knownFolders[kind].orEmpty().filterTo(mutableSetOf()) { it != path && !it.startsWith("$path/") })
        updateFolders()
        queue(PendingWrite.DeleteFolder(kind, path), haveTypesChanged = false)
    }

    @EditorMutation
    override fun delete(name: String): Unit = changing {
        // A deleted type leaves its folder behind, as a type moved out of it does.
        get(name)?.takeIf { it.folder.isNotEmpty() }?.let { deleted -> knownFolders = knownFolders.withFolder(deleted.kind, deleted.folder) }
        setTypes(_types.value.filter { it.name != name })
        if (_selectedName.value == name) _selectedName.value = null
        queue(PendingWrite.Delete(name))
    }

    @EditorMutation
    override fun rename(oldName: String, newName: String): Unit = changing {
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
        val isCaseOnly = oldName.equals(newName, ignoreCase = true)
        if (isCaseOnly) get(oldName)?.let { queue(PendingWrite.RenameCase(it.kind, oldName, newName)) }
        setTypes(_types.value.filter { definition -> definition.name != oldName && renamed.none { it.name == definition.name } } + renamed)
        if (_selectedName.value == oldName) _selectedName.value = newName
        renamed.forEach { definition -> queue(PendingWrite.Save(definition)) }
        // Through the stand-in, since the Kotlin of a custom Block names types too.
        definitions[DefinitionKinds.PROJECT_BLOCKS].setAll(withReferencesRenamed(ProjectCustomBlocks.standIn(projectBlocks.value)).events)
        if (!isManagerType) (DefinitionKinds.all - DefinitionKinds.PROJECT_BLOCKS).forEach { definitions[it].mapNames(renaming(NamedKind.TYPE, oldName, newName)) }
        if (!isCaseOnly) queue(PendingWrite.Delete(oldName, newNames = setOf(newName)))
    }

    @EditorMutation
    override fun discardChangesMadeByHand(name: String): Unit = queue(PendingWrite.Overwrite(name))

    @EditorMutation
    override suspend fun convertToCode(name: String) {
        val definition = actorType(name) ?: throw IOException("$name isn't an Actor type.")
        if (!awaitWrites()) throw IOException("The changes before converting $name couldn't be saved.")
        writing.withLock {
            withContext(ioDispatcher) { repository.convertToCode(definition) }
            _convertedNames.value = (_convertedNames.value + name).sorted()
            changing { setTypes(_types.value.filter { it.name != name }) }
        }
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
     * failing, they are read only after it succeeds, so the retried write wins over an outside change to the same file,
     * which is kept ([OverwrittenDefinition]), as is one a write takes the place of before it was read.
     */
    public fun reloadFromDisk() {
        if (writes.hasUnwritten) {
            isReloadRequested = true
            return
        }
        scope.launch { reload() }
    }

    /**
     * Reads the definitions again, as [reloadFromDisk] does, and again after a while when files can't be opened, whose
     * definitions stay as they were meanwhile, returning once they are in memory, unless a change of a type was queued while they were read, after which they are read again
     * once it is written.
     */
    override suspend fun reload(): Boolean = writing.withLock {
        if (writes.hasUnwritten) {
            isReloadRequested = true
            return false
        }
        val (loaded, storedFolders) = try {
            readRepository()
        } catch (exception: Throwable) {
            if (exception is CancellationException) throw exception
            isReloadRequested = true
            readRetries.onFailed()
            return false
        }
        // Changed while the files were read, so what they held is older than what is in memory.
        if (writes.hasPendingFileChanges) {
            isReloadRequested = true
            return false
        }
        if (refused.isNotEmpty() || loaded.types != _types.value || storedFolders != knownFolders || loaded.unreadableFiles != _unreadableFiles.value || loaded.convertedNames != _convertedNames.value || definitions.differFrom(loaded)) {
            knownFolders = storedFolders
            setUnreadableFiles(loaded.unreadableFiles)
            _convertedNames.value = loaded.convertedNames
            changing {
                definitions.reload(loaded)
                setTypes(loaded.types)
            }
            refused = emptyMap()
            if (_selectedName.value.let { it != ProjectCustomBlocks.TYPE_NAME && it !in loaded.types.map { type -> type.name } }) _selectedName.value = null
            queue(PendingWrite.Regenerate)
        }
        // Even for a caller that gave up: memory holds what was read by now.
        withContext(NonCancellable + ioDispatcher) { repository.onReadTaken() }
        readAgainIfUnopened(loaded)
        true
    }

    private fun readAgainIfUnopened(loaded: LoadedBlockTypes) = if (loaded.unreadableFiles.any { it.problem is BlockTypeFileProblem.Unopened }) readRetries.onFailed() else readRetries.onSucceeded()

    private suspend fun readRepository() = withContext(ioDispatcher) { repository.read() to BlockTypeKind.entries.associateWith(repository::folders) }

    private fun setUnreadableFiles(files: List<UnreadableBlockTypeFile>) {
        val previous = _unreadableFiles.value
        _unreadableFiles.value = files
        files.filter { it !in previous }.forEach(listener::onFileUnreadable)
        if (files.isEmpty() && previous.isNotEmpty()) listener.onFilesReadableAgain()
    }

    /**
     * Makes [change], through which everything [model] holds is changed, as one change: [model] follows once, when all of it is
     * made, and only then may a batch begin, which writes what [model] holds.
     */
    private inline fun changing(change: () -> Unit) {
        changeDepth++
        try {
            change()
        } finally {
            changeDepth--
            if (changeDepth == 0) {
                _model.value = ProjectModel(_types.value, definitions.toSets(), words.value, wordHistory.value, kotlinParents.value)
                if (isBatchRequested) requestBatch()
            }
        }
    }

    /**
     * Shows [types]; only within [changing].
     */
    private fun setTypes(types: List<BlockTypeDefinition>) {
        val sorted = types.sortedBy { it.name }
        _types.value = sorted
        _actorTypes.value = sorted.filterIsInstance<ActorTypeDefinition>()
        _managerTypes.value = sorted.filterIsInstance<ManagerTypeDefinition>()
        updateFolders()
    }

    private fun updateFolders() {
        _folders.value = BlockTypeKind.entries.associateWith { kind ->
            _types.value.filter { it.kind == kind && it.folder.isNotEmpty() }.fold(knownFolders[kind].orEmpty().withParents()) { folders, type -> folders + setOf(type.folder).withParents() }
        }
    }

    private fun Map<BlockTypeKind, Set<String>>.withFolder(kind: BlockTypeKind, path: String) = this + (kind to (get(kind).orEmpty() + path).withParents())

    private fun queue(write: PendingWrite, haveTypesChanged: Boolean = true) {
        writes.add(write.writtenBy(repository.currentWriters()), haveTypesChanged)
        retries.cancel()
        requestBatch()
    }

    /**
     * Has what is queued written, once the change being made is whole.
     */
    private fun requestBatch() {
        isBatchRequested = changeDepth > 0
        if (!isBatchRequested) writeRequests.trySend(Unit)
    }

    /**
     * Writes every change queued so far as one batch, then regenerates the code from the types as they are in memory.
     */
    private suspend fun writePending(): Unit = writing.withLock {
        val batch = writes.take() ?: return
        // This batch covers the requests made so far, so a failed one waits for its retry rather than going again at once.
        writeRequests.tryReceive()
        batch.writes.forEach { write -> if (write is PendingWrite.Overwrite) overwriting += write.name }
        val completed = try {
            val types = ProjectCustomBlocks.mergedInto(_types.value, projectBlocks.value)
            val projectDefinitions = definitions.toSets()
            // While changes are dropped but not yet out of memory, the code would be generated with them.
            val isRegenerating = _unreadableFiles.value.isEmpty() && refused.isEmpty() && !isReadOnly()
            val written = withContext(ioDispatcher) { batchWriter.write(batch.writes, types, projectDefinitions, overwriting.toSet(), unregenerated = if (isRegenerating) null else findings.unchanged()) }
            if (isRegenerating && written.regenerated != null) overwriting.clear()
            if (written.refused.isEmpty()) written else writes.leaveOutQueuedSince(batch, written).let { result -> withContext(NonCancellable + ioDispatcher) { batchWriter.keepLeftOut(result) } }
        } catch (exception: Throwable) {
            if (exception is CancellationException) {
                writes.finish(batch, result = null)
                throw exception
            }
            BatchResult(writtenCount = 0, failure = BatchFailure(write = null, exception = exception))
        }
        writes.finish(batch, completed)
        if (completed.refused.isNotEmpty()) {
            refused = completed.refused
            isReloadRequested = true
        }
        try {
            completed.dropped.forEach { listener.onChangesDropped(it.file, it.keptPaths) }
            completed.overwritten.forEach(listener::onOverwritten)
            val failure = completed.failure
            if (failure != null) {
                retries.onFailed(FailedWrite.of(failure.write?.subject ?: FailedWrite.Subject.GeneratedCode, failure.exception))
            } else {
                retries.onSucceeded()
                completed.regenerated?.let(findings::update)
                completed.buildFileChanges?.let(listener::onBuildFilesSynced)
                listener.onSaved(batch.haveTypesChanged)
            }
        } finally {
            if (isReloadRequested && !writes.hasUnwritten) {
                isReloadRequested = false
                scope.launch { reload() }
            }
        }
    }
}
