/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.scenes

import com.pandulapeter.kubrikoCreator.actors.FolderIndex
import com.pandulapeter.kubrikoCreator.actors.FolderPaths
import com.pandulapeter.kubrikoCreator.foundation.EditorMutation
import com.pandulapeter.kubrikoCreator.foundation.moveWithoutReplacing
import com.pandulapeter.kubrikoCreator.foundation.writeTextAtomically
import com.pandulapeter.kubrikoCreator.project.OwnWrites
import com.pandulapeter.kubrikoCreator.project.ProjectResource
import com.pandulapeter.kubrikoCreator.project.ProjectRoot
import com.pandulapeter.kubrikoCreator.project.ProjectTree
import com.pandulapeter.kubrikoCreator.project.withLineBreaksOf
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.JsonObject
import java.io.File
import java.io.IOException
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.ConcurrentLinkedQueue

/**
 * The Scene files of a project, by name: the file's path in the Scenes folder without `.json` (`levels/1-1`), since
 * Scenes can be in folders. Calls that write block, so callers run them off the main thread. Each Scene is kept parsed
 * in memory while its file has the length and modification time it was read or written with, so that commands check
 * and change a large Scene without reading it again; a file changed elsewhere is read again the next time it is asked for.
 * The names are known from the last [refresh] and Creator's own writes, so validating a command reads nothing. What
 * changes every Scene finds them on disk instead ([scanNames]), so that it doesn't miss one made outside Creator since.
 * Every change it makes is recorded for [takeChanges], so that what changed is known without each caller saying so.
 *
 * @param sceneResources The Scene files the last scan of the project found. Scenes created since then are found in the
 *   folder new Scenes go to.
 * @param homeDirectory The Scenes folder the game loads its Scenes from, when Kubriko Creator knows it (from the generated
 *   code's module), which new Scenes go to even when another module has Scenes, or none has any yet.
 * @param ownWrites The record of Kubriko Creator's own writes to the project, which the stores of its other shared files
 *   (the screenplay's pages) record into too.
 * @param writeText Writes a Scene file, replaceable so that tests can make one fail.
 * @param readText Reads a Scene file, replaceable so that tests can make one fail.
 * @param parse Parses a Scene file's text, replaceable so that tests can count when it happens.
 * @param beforeIndexing Runs between a [refresh]'s walk through the Scenes and its update of the names, so that tests can
 *   write meanwhile.
 */
public class SceneStore(
    private val rootDirectory: File,
    public val ownWrites: OwnWrites = OwnWrites(),
    private val writeText: (File, String) -> Unit = { file, text -> file.writeTextAtomically(text) },
    private val readText: (File) -> String = { file -> file.readText() },
    private val parse: (String) -> List<SceneActorEntry> = SceneDocument::parse,
    private val beforeIndexing: () -> Unit = {},
    private val homeDirectory: File? = null,
    private val sceneResources: () -> List<ProjectResource>,
) {
    /**
     * What each Scene is for, which moves and goes with it.
     */
    public val descriptions: SceneDescriptions = SceneDescriptions(rootDirectory, ownWrites)

    private val sceneDirectory get() = newSceneDirectoryOf(rootDirectory, sceneResources(), homeDirectory)

    /**
     * The `composeResources` folder holding the Scenes folder new Scenes go to, which new sprites, sounds, and music go to
     * too, so the game finds them where it finds its Scenes.
     */
    public val resourcesDirectory: File get() = sceneDirectory.parentFile.parentFile

    private val indexLock = Any()
    private val refreshLock = Any()

    /**
     * The names of every Scene as of the last [refresh] and Creator's writes since, sorted; null before the first refresh.
     */
    @Volatile
    private var knownNames: List<String>? = null
    private val addedDuringWalk = HashSet<String>()
    private val removedDuringWalk = HashSet<String>()
    private val folderIndex = FolderIndex { foldersIn(sceneDirectory) }
    private val recordedChanges = ConcurrentLinkedQueue<SceneChange>()

    /**
     * The changes made since the last call, oldest first.
     */
    public fun takeChanges(): List<SceneChange> = buildList {
        while (true) add(recordedChanges.poll() ?: break)
    }

    /**
     * The names of every Scene, sorted, as of the last [refresh] and Creator's own writes since (before the first refresh,
     * as the files are now).
     */
    public fun names(): List<String> = knownNames ?: scanNames()

    /**
     * The names of every Scene as the files are now, which walks the Scenes folder, for what changes every Scene.
     */
    public fun scanNames(): List<String> = sceneFiles().map(::nameOf).distinct().sorted()

    private fun sceneFiles() = (sceneResources().map { it.file } + sceneDirectory.walkTopDown().filter { it.extension == EXTENSION }.toList())
        .filter { it.isFile }

    /**
     * Finds every Scene again for [names], and reads and parses each whose file changed since it was last read, so that
     * commands validated afterwards read and parse nothing, and the [descriptions] again. Blocks, so callers run it off
     * the main thread.
     */
    public fun refresh(): Unit = synchronized(refreshLock) {
        synchronized(indexLock) {
            addedDuringWalk.clear()
            removedDuringWalk.clear()
        }
        val files = sceneFiles()
        files.forEach { cached(it)?.parseNow() }
        folderIndex.refresh()
        val walked = files.map(::nameOf)
        beforeIndexing()
        synchronized(indexLock) {
            knownNames = (walked - removedDuringWalk + addedDuringWalk).distinct().sorted()
        }
        descriptions.all()
    }

    private fun onWritten(name: String, file: File) {
        synchronized(indexLock) {
            removedDuringWalk -= name
            addedDuringWalk += name
            knownNames = knownNames?.let { names -> if (names.binarySearch(name) >= 0) names else (names + name).sorted() }
        }
        val folder = FolderPaths.parentOf(name)
        // Another module's Scenes are in folders of its own.
        if (folder.isNotEmpty() && file.startsWith(sceneDirectory)) folderIndex.onCreated(folder)
    }

    private fun onRemoved(name: String) = synchronized(indexLock) {
        addedDuringWalk -= name
        removedDuringWalk += name
        knownNames = knownNames?.let { names -> names - name }
    }

    /**
     * Every folder of the Scenes folder, as paths (`levels/forest`), empty ones too, as of the last [refresh] and Creator's own
     * changes since (before the first refresh, as they are now).
     */
    public fun folders(): Set<String> = folderIndex.folders()

    /**
     * Finds the [folders] again, for what is about to make one. Blocks.
     */
    public fun refreshFolders(): Unit = folderIndex.refresh()

    @EditorMutation
    public fun createFolder(path: String) {
        ProjectRoot.requirePresent(rootDirectory)
        val folder = File(sceneDirectory, path)
        if (folder.mkdirs()) recordedChanges += SceneChange.FoldersChanged
        if (folder.isDirectory) folderIndex.onCreated(path)
    }

    /**
     * Deletes the folder at [path] if no Scene is in it any more.
     */
    @EditorMutation
    public fun deleteFolder(path: String) {
        val folder = File(sceneDirectory, path)
        if (ProjectTree.deleteIfEmpty(folder)) recordedChanges += SceneChange.FoldersChanged
        if (!folder.exists()) folderIndex.onDeleted(path)
    }

    /**
     * Moves the Scene [oldName] to [newName], into another folder if its path says so, within the Scenes folder it is in
     * (in a project of several modules, each may have one).
     *
     * @return Whether it was moved: Windows refuses to move a file another program (the running game) has open.
     * @throws IOException When its description can't be moved, which leaves the Scene where it was.
     */
    @EditorMutation
    public fun move(oldName: String, newName: String): Boolean {
        ProjectRoot.requirePresent(rootDirectory)
        val source = file(oldName) ?: return false
        val target = movedFile(source, newName)
        val previous = descriptions.all()
        descriptions.move(oldName, newName)
        ownWrites.noteFound(source)
        if (!source.moveWithoutReplacing(target)) {
            descriptions.restore(previous)
            return false
        }
        cache.remove(source)
        ownWrites.record(source)
        ownWrites.record(target)
        onRemoved(oldName)
        onWritten(newName, target)
        recordedChanges += SceneChange.Moved(oldName, newName)
        return true
    }

    /**
     * Where the Scene [name] is, or would be written to.
     */
    public fun fileOf(name: String): File = file(name) ?: File(sceneDirectory, "$name.$EXTENSION")

    /**
     * Where [move] would put the Scene [name] called [newName].
     */
    public fun movedFileOf(name: String, newName: String): File = movedFile(fileOf(name), newName)

    private fun movedFile(file: File, newName: String) = File(rootOf(file) ?: sceneDirectory, "$newName.$EXTENSION")

    public fun exists(name: String): Boolean = knownNames?.let { names -> names.binarySearch(name) >= 0 } ?: (file(name) != null)

    public fun read(name: String): String? = cached(name)?.text

    /**
     * The text of the Scene [name] if it isn't what [write] would write for its Actors, or null if it is, or
     * if there is no such file to read. Only a Scene written elsewhere is laid out again to tell, once, so callers run it
     * off the main thread.
     */
    public fun textLaidOutElsewhere(name: String): String? = cached(name)?.takeIf { !it.isInOwnLayout }?.text

    /**
     * The Actors of the Scene [name], or null if it doesn't exist or isn't a Scene file.
     */
    public fun actors(name: String): List<SceneActorEntry>? = cached(name)?.actors

    /**
     * Whether the Scene [name] exists, and Kubriko can read every Actor in it.
     */
    public fun isValid(name: String): Boolean = cached(name)?.isValid == true

    /**
     * Why the Scene [name] can't be read, or null if it can (or doesn't exist).
     */
    public fun problemOf(name: String): SceneFileProblem? = cached(name)?.problem

    @EditorMutation
    public fun write(name: String, content: String) {
        recordedChanges += writeFile(name, content, actors = null)
    }

    /**
     * Writes [content] as the new Scene [name] with its [description], or neither.
     *
     * @throws IOException When the description or the file can't be written.
     */
    @EditorMutation
    public fun create(name: String, content: String, description: String?) {
        ProjectRoot.requirePresent(rootDirectory)
        val previous = descriptions.all()
        descriptions.set(name, description)
        try {
            write(name, content)
        } catch (exception: IOException) {
            descriptions.restore(previous)
            throw exception
        }
    }

    /**
     * Writes [actors] as the Scene [name], keeping them as they are for the next command instead of parsing them again.
     */
    @EditorMutation
    public fun write(name: String, actors: List<SceneActorEntry>) {
        recordedChanges += writeFile(name, SceneDocument.format(actors), actors)
    }

    private fun writeFile(name: String, content: String, actors: List<SceneActorEntry>?): SceneChange.Written {
        ProjectRoot.requirePresent(rootDirectory)
        val existing = file(name)
        val file = existing ?: File(sceneDirectory, "$name.$EXTENSION")
        val text = if (actors == null) content else existing?.let { cached(it) }?.text?.let(content::withLineBreaksOf) ?: content
        file.parentFile.mkdirs()
        ownWrites.noteFound(file)
        writeText(file, text)
        ownWrites.record(file)
        cache[file] = CachedScene(text, file.length(), file.lastModified(), parse, actors).apply { parseNow() }
        onWritten(name, file)
        return SceneChange.Written(name, isNew = existing == null)
    }

    private val cache = ConcurrentHashMap<File, CachedScene>()

    private fun cached(name: String): CachedScene? = file(name)?.let { cached(it) }

    private fun cached(file: File): CachedScene? {
        val length = file.length()
        val lastModified = file.lastModified()
        return cache[file]?.takeIf { it.length == length && it.lastModified == lastModified }
            ?: try {
                CachedScene(readText(file), length, lastModified, parse).also { cache[file] = it }
            } catch (_: IOException) {
                null
            }
    }

    /**
     * A Scene file's [text] as it was read or written, parsed with [parse] once (unless [knownActors] are given): when
     * first needed, or ahead of that by [parseNow].
     */
    private class CachedScene(
        val text: String,
        val length: Long,
        val lastModified: Long,
        parse: (String) -> List<SceneActorEntry>,
        private val knownActors: List<SceneActorEntry>? = null,
    ) {
        private val parsed by lazy {
            knownActors?.let { Result.success(it) } ?: try {
                Result.success(parse(text))
            } catch (exception: SerializationException) {
                Result.failure(exception)
            } catch (exception: IllegalArgumentException) {
                Result.failure(exception)
            }
        }
        val actors get() = parsed.getOrNull()
        val problem by lazy {
            parsed.fold(
                onSuccess = { actors -> actors.firstOrNull { SceneDocument.stateObject(it.state) == null }?.let { SceneFileProblem.StateNotAnObject(it.id) } },
                onFailure = { SceneFileProblem.Unparsable(it.message?.lineSequence()?.first() ?: it.toString()) },
            )
        }
        val isValid by lazy { actors != null && problem == null }
        val isInOwnLayout by lazy { knownActors != null || actors?.let { SceneDocument.format(it).withLineBreaksOf(text) } == text }

        /**
         * Parses the Scene and checks it now, off the main thread, so that validating a command there doesn't.
         */
        fun parseNow() {
            isValid
        }
    }

    /**
     * Deletes the Scene [name] and its description, or neither.
     *
     * @throws IOException When its file is there but can't be deleted, or its description can't be taken away.
     */
    @EditorMutation
    public fun delete(name: String) {
        ProjectRoot.requirePresent(rootDirectory)
        val previous = descriptions.all()
        descriptions.set(name, null)
        val isDeleted = try {
            deleteFile(name)
        } catch (exception: IOException) {
            descriptions.restore(previous)
            throw exception
        }
        if (isDeleted) recordedChanges += SceneChange.Deleted(name)
    }

    /**
     * Deletes the Scene [name]'s file, and forgets the name even when the file is gone already (deleted outside Creator
     * since the last scan).
     *
     * @return Whether there was a file to delete.
     * @throws IOException When the file is there but can't be deleted.
     */
    private fun deleteFile(name: String): Boolean {
        val file = file(name)
        if (file == null) {
            onRemoved(name)
            return false
        }
        ownWrites.noteFound(file)
        if (!file.delete() && file.exists()) throw IOException("Couldn't delete $file.")
        cache.remove(file)
        ownWrites.record(file)
        onRemoved(name)
        return true
    }

    /**
     * Points the Actors of every Scene that are of the [oldTypeId] type to [newTypeId], and the values of the Properties
     * [references] names for each type ID (after the rename) that name [oldTypeId] to [newTypeId] too, in one write of
     * every Scene, all or none.
     *
     * @return What each Scene it changed held before, by the Scene's name ([writeAllTexts] puts it back).
     */
    @EditorMutation
    public fun renameTypeId(oldTypeId: String, newTypeId: String, references: Map<String, Set<String>> = emptyMap()): Map<String, String> =
        changeActors { actor -> SceneDocument.withTypeRenamed(actor, oldTypeId, newTypeId, references) }

    /**
     * Changes the state of every Actor of the [typeIds] types in every Scene with [change], writing them all or none
     * ([writeAll]). States that aren't JSON objects are left alone.
     *
     * @return What each Scene it changed held before, by the Scene's name ([writeAllTexts] puts it back).
     */
    @EditorMutation
    public fun changeStates(typeIds: Set<String>, change: (JsonObject) -> JsonObject): Map<String, String> = changeActors { actor ->
        if (actor.typeId in typeIds) SceneDocument.withStateChanged(actor.state, change)?.let { actor.copy(state = it) } ?: actor else actor
    }

    /**
     * Writes every Scene in [changes], or, when one can't be written, puts back those written before it and throws,
     * recording no change.
     */
    @EditorMutation
    internal fun writeAll(changes: Map<String, List<SceneActorEntry>>): Unit = writeFiles(changes.mapValues { (_, actors) -> SceneDocument.format(actors) to actors })

    /**
     * Writes each Scene in [contents] as the exact text given, all or none, as [writeAll] does: how a change to several
     * Scenes is undone byte for byte.
     */
    @EditorMutation
    public fun writeAllTexts(contents: Map<String, String>): Unit = writeFiles(contents.mapValues { (_, content) -> content to null })

    private fun writeFiles(changes: Map<String, Pair<String, List<SceneActorEntry>?>>) {
        val originals = changes.keys.associateWith { name -> cached(name)?.text }
        val written = ArrayList<SceneChange.Written>()
        try {
            changes.forEach { (name, change) -> written += writeFile(name, change.first, change.second) }
        } catch (exception: IOException) {
            written.forEach { change ->
                try {
                    val original = originals.getValue(change.name)
                    if (original != null) writeFile(change.name, original, actors = null) else deleteFile(change.name)
                } catch (restoreException: IOException) {
                    exception.addSuppressed(restoreException)
                }
            }
            throw exception
        }
        recordedChanges += written
    }

    /**
     * Changes the Actors of every Scene with [change], and returns what each Scene that changed held before, by its name.
     */
    @EditorMutation
    private fun changeActors(change: (SceneActorEntry) -> SceneActorEntry): Map<String, String> {
        val changes = LinkedHashMap<String, List<SceneActorEntry>>()
        val previous = LinkedHashMap<String, String>()
        scanNames().forEach { name ->
            val scene = cached(name) ?: return@forEach
            val actors = scene.actors ?: return@forEach
            val changed = actors.map(change)
            if (changed != actors) {
                changes[name] = changed
                previous[name] = scene.text
            }
        }
        writeAll(changes)
        return previous
    }

    private fun file(name: String) = sceneResources().firstOrNull { nameOf(it.file) == name && it.file.isFile }?.file
        ?: File(sceneDirectory, "$name.$EXTENSION").takeIf { it.isFile }

    public companion object {

        /**
         * The name of the Scene in [file]: its path from the Scenes folder (`files/scenes` in `composeResources`) without
         * `.json`, or its file name for one outside it.
         */
        public fun nameOf(file: File): String = rootOf(file)?.let { file.relativeTo(it).invariantSeparatorsPath.removeSuffix(".$EXTENSION") } ?: file.nameWithoutExtension

        /**
         * The Scenes folder [file] is in, if any.
         */
        private fun rootOf(file: File) = generateSequence(file.parentFile) { it.parentFile }.firstOrNull { it.name == "scenes" && it.parentFile?.name == "files" }

        /**
         * The folder new Scenes and Scene folders of the project in [rootDirectory] go to, which has the Scene files
         * [sceneResources]: the [homeDirectory] the game loads them from if known, or else next to the existing Scenes, or
         * where the project templates keep them.
         */
        public fun newSceneDirectoryOf(rootDirectory: File, sceneResources: List<ProjectResource>, homeDirectory: File? = null): File =
            homeDirectory ?: sceneResources.firstNotNullOfOrNull { rootOf(it.file) } ?: File(rootDirectory, DEFAULT_SCENE_DIRECTORY)

        /**
         * Every folder of the Scenes folder [directory], as paths (`levels/forest`), empty ones too.
         */
        public fun foldersIn(directory: File): Set<String> = directory.walkTopDown()
            .filter { it.isDirectory && it != directory }
            .mapTo(sortedSetOf()) { it.relativeTo(directory).invariantSeparatorsPath }

        public const val DEFAULT_SCENE_DIRECTORY: String = "src/commonMain/composeResources/files/scenes"
        private const val EXTENSION = "json"
    }
}
