/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.commands
import com.pandulapeter.kubrikoCreator.actors.AudioFiles
import com.pandulapeter.kubrikoCreator.actors.AudioFolders
import com.pandulapeter.kubrikoCreator.actors.FolderIndex
import com.pandulapeter.kubrikoCreator.actors.FontFiles
import com.pandulapeter.kubrikoCreator.actors.ProjectModel
import com.pandulapeter.kubrikoCreator.actors.ResourceKind
import com.pandulapeter.kubrikoCreator.actors.SpriteFiles
import com.pandulapeter.kubrikoCreator.actors.store.BlockTypes
import com.pandulapeter.kubrikoCreator.actors.store.SavedNamesFile
import com.pandulapeter.kubrikoCreator.actors.store.UnsavedWrites
import com.pandulapeter.kubrikoCreator.actors.store.awaitWrites
import com.pandulapeter.kubrikoCreator.code.CodeFile
import com.pandulapeter.kubrikoCreator.code.CodeFiles
import com.pandulapeter.kubrikoCreator.commands.folders.FolderGroup
import com.pandulapeter.kubrikoCreator.commands.folders.FolderMoves
import com.pandulapeter.kubrikoCreator.console.ConsoleEntry
import com.pandulapeter.kubrikoCreator.console.ConsoleLines
import com.pandulapeter.kubrikoCreator.context.HandWrittenKotlin
import com.pandulapeter.kubrikoCreator.context.KeyedCache
import com.pandulapeter.kubrikoCreator.context.KnownTexts
import com.pandulapeter.kubrikoCreator.context.ScreenplayTexts
import com.pandulapeter.kubrikoCreator.git.GitController
import com.pandulapeter.kubrikoCreator.myBlocks.MyBlocksLibrary
import com.pandulapeter.kubrikoCreator.project.CreatorProject
import com.pandulapeter.kubrikoCreator.project.FileCheckpoints
import com.pandulapeter.kubrikoCreator.project.FontFolderStore
import com.pandulapeter.kubrikoCreator.project.ProjectResource
import com.pandulapeter.kubrikoCreator.project.ResourceGroup
import com.pandulapeter.kubrikoCreator.project.VirtualFolderStore
import com.pandulapeter.kubrikoCreator.project.allOrNothing
import com.pandulapeter.kubrikoCreator.scenes.HandWrittenActorTypes
import com.pandulapeter.kubrikoCreator.scenes.SceneStore
import com.pandulapeter.kubrikoCreator.screenplay.DocumentStore
import com.pandulapeter.kubrikoCreator.screenplay.MovedFiles
import com.pandulapeter.kubrikoCreator.screenplay.ScreenplayStore
import com.pandulapeter.kubrikoCreator.sprites.SpriteFolderStore
import com.pandulapeter.kubrikoCreator.sprites.SpritePalette
import com.pandulapeter.kubrikoCreator.sprites.SpriteSheet
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException

/**
 * What commands read and change: the parts of the open project.
 *
 * @param blockTypes The project's block-built types, or null if the project hasn't opted in to them.
 * @param scannedFiles What the last resource scan found of the files commands check against.
 * @param buildFiles The project's build files that came from its template: the upgrade they need, as last checked in the
 *   background, so that validating reads no files, who to tell once a command changed them, and the game's targets.
 * @param rejectChanges Why no change may be made to the project at all right now (it was saved by a newer Kubriko
 *   Creator), or null if changes may be made.
 * @param handWrittenActorTypes The Actor types of the project's loaded classes, which Actors of types written by hand are
 *   placed from.
 * @param myBlocks The user's own Blocks, which every project shares.
 */
public class CommandContext(
    public val project: CreatorProject,
    console: ProjectConsole,
    public val blockTypes: BlockTypes?,
    public val git: GitController,
    public val scenes: SceneStore,
    public val runner: ProjectRunner,
    public val ioDispatcher: CoroutineDispatcher,
    scannedFiles: ScannedFiles = ScannedFiles(),
    public val buildFiles: ProjectBuildFiles = ProjectBuildFiles.UpToDate,
    public val rejectChanges: () -> Rejection? = { null },
    public val handWrittenActorTypes: HandWrittenActorTypes = HandWrittenActorTypes.None,
    public val myBlocks: MyBlocksLibrary = MyBlocksLibrary.default(),
) {
    /**
     * The lines of the console.
     */
    public val console: StateFlow<ConsoleLines> = console.lines

    /**
     * Adds an entry to the console, for what the user should know after a command.
     */
    public val report: (ConsoleEntry) -> Unit = console.report

    /**
     * The types and what they share as they are now, empty for a project without block-built types.
     */
    internal val model: ProjectModel get() = blockTypes?.model?.value ?: ProjectModel.EMPTY

    /**
     * Keeps the project's files as they are before and after each of the assistant's turns, so that one can be undone.
     */
    public val checkpoints: FileCheckpoints = FileCheckpoints(project.rootDirectory, File(project.rootDirectory, ".kubriko/local/checkpoints"), scenes.ownWrites)

    internal val userEdits = UserEdits()

    /**
     * The questions an AI asks the user ([com.pandulapeter.kubrikoCreator.commands.project.AskUser]) that wait for an answer.
     */
    public val questions: UserQuestions = UserQuestions()

    /**
     * What the assistant's conversations noted for the next one ([com.pandulapeter.kubrikoCreator.commands.project.RememberForNextTime]).
     */
    public val summaries: ConversationSummaries = ConversationSummaries()

    /**
     * The plans the assistant's conversations laid out ([ConversationPlans]).
     */
    public val plans: ConversationPlans = ConversationPlans()

    /**
     * Where Kubriko Creator moved files to, so that what shows one follows it.
     */
    public val movedFiles: MovedFiles = MovedFiles()

    /**
     * Where commands move folders to, so that the sidebar's open folders follow them.
     */
    public val folderMoves: FolderMoves = FolderMoves()

    /**
     * The folders of the game's own `files` folders, which sounds and music are kept in, as of the last resource scan
     * and the commands' changes since.
     */
    public val audioFolders: FolderIndex = FolderIndex { AudioFolders.foldersBeside(scenes.resourcesDirectory) }

    /**
     * The sidebar's folders of sprites, whose writes are recorded as Kubriko Creator's own with the Scenes'.
     */
    public val spriteFolders: SpriteFolderStore = SpriteFolderStore(project.rootDirectory, scenes.ownWrites)

    /**
     * The sidebar's folders of fonts, whose writes are recorded as Kubriko Creator's own with the Scenes'.
     */
    public val fontFolders: FontFolderStore = FontFolderStore(project.rootDirectory, scenes.ownWrites)

    /**
     * Reads again what the context keeps about the project's files besides the resource scan (the audio folders, the
     * palette, and the sprites' and fonts' folders), returning how the sprites are cut into frames. Blocks.
     */
    public fun refreshKeptFiles(): Map<String, SpriteSheet> {
        audioFolders.refresh()
        palette.refresh()
        fontFolders.refresh()
        return spriteFolders.refresh().sheets
    }

    /**
     * The store of the virtual folders of files of [kind] (the sprites' or the fonts'), or null for a kind whose folders
     * are real ones.
     */
    internal fun virtualFoldersOf(kind: ResourceKind?): VirtualFolderStore<*>? = when (kind) {
        ResourceKind.SPRITE -> spriteFolders
        ResourceKind.FONT -> fontFolders
        ResourceKind.SOUND, ResourceKind.MUSIC, null -> null
    }

    /**
     * The store of [group]'s virtual folders ([FolderGroup.hasVirtualFolders]).
     */
    internal fun virtualFoldersOf(group: FolderGroup): VirtualFolderStore<*> = checkNotNull(virtualFoldersOf(group.resourceKind)) { "$group has no virtual folders." }

    /**
     * The colors the project keeps for drawing its sprites, whose writes are recorded as Kubriko Creator's own with the Scenes'.
     */
    public val palette: SpritePalette = SpritePalette(project.rootDirectory, scenes.ownWrites)

    /**
     * The screenplay's pages, whose writes are recorded as Kubriko Creator's own with the Scenes'.
     */
    public val screenplay: ScreenplayStore = ScreenplayStore(project.rootDirectory, scenes.ownWrites, movedFiles)

    /**
     * The sounds and music of the project, or null if they aren't known, so they aren't checked.
     */
    public val audioFiles: () -> AudioFiles? = scannedFiles.audioFiles

    /**
     * The images Actor types can be drawn as, or null if they aren't known, so they aren't checked.
     */
    public val spriteFiles: () -> SpriteFiles? = scannedFiles.spriteFiles

    /**
     * The fonts texts can be drawn in, or null if they aren't known, so they aren't checked.
     */
    public val fontFiles: () -> FontFiles? = scannedFiles.fontFiles

    /**
     * Every file the last resource scan found, by group, or null before the first scan.
     */
    internal val scannedResources: () -> Map<ResourceGroup, List<ProjectResource>>? = scannedFiles.resources

    /**
     * Scans the project again, so that the files made since the last scan are known.
     */
    public val rescanFiles: suspend () -> Unit = scannedFiles.rescan

    private val _filesRevision = MutableStateFlow(0)

    /**
     * Raised whenever a command created, deleted, or moved a file no store reports on its own (a sprite, a font, a sound, music,
     * or a page's image), which the watcher never reports either, being Kubriko Creator's own write, so that the
     * resource tree is scanned again.
     */
    public val filesRevision: StateFlow<Int> = _filesRevision.asStateFlow()

    internal fun onFilesChanged() = _filesRevision.update { it + 1 }

    private val _spriteImagesRevision = MutableStateFlow(0)

    /**
     * Raised whenever a command wrote, deleted, or renamed a sprite's image, which the watcher never reports, being Kubriko
     * Creator's own write, so that the Scene view and the playing game follow it as they follow one made outside.
     */
    public val spriteImagesRevision: StateFlow<Int> = _spriteImagesRevision.asStateFlow()

    internal fun onSpriteImagesChanged() = _spriteImagesRevision.update { it + 1 }

    /**
     * What saved games call what was renamed or deleted, whose writes are recorded as Kubriko Creator's own with the Scenes'.
     */
    internal val savedNames = SavedNamesFile(project.rootDirectory, scenes.ownWrites)

    /**
     * The project's Markdown files that aren't pages, whose writes are recorded as Kubriko Creator's own with the Scenes'.
     */
    public val documents: DocumentStore = DocumentStore(project.rootDirectory, scenes.ownWrites, movedFiles)

    /**
     * The project's text files, for the code editor.
     */
    public val codeFiles: CodeFiles = CodeFiles(project.rootDirectory)

    /**
     * The project's Markdown as last read ([com.pandulapeter.kubrikoCreator.context.screenplayTexts]).
     */
    internal val screenplayTextsCache = KeyedCache<ScreenplayTexts>()

    /**
     * The hand-written Kotlin as last read ([com.pandulapeter.kubrikoCreator.context.handWrittenKotlin]).
     */
    internal val handWrittenKotlinFiles = HandWrittenKotlin(project.rootDirectory)

    /**
     * The other text files as last read ([com.pandulapeter.kubrikoCreator.commands.code.otherTextFiles]).
     */
    internal val otherTexts = KnownTexts(project.rootDirectory) { path -> (codeFiles.read(path) as? CodeFile.Text)?.text }

    /**
     * The hand-written Kotlin read once for a change that looks through it many times
     * ([com.pandulapeter.kubrikoCreator.context.withKotlinFilesHeld]), or null outside one.
     */
    internal var heldKotlinFiles: Map<String, String>? = null

    /**
     * Returns once every change made so far is on disk, for what reads the files next. If some couldn't be written,
     * [onUnwritten] is given why a command that reads them is refused, and either returns from the caller or says why it goes
     * on with the files as they are.
     */
    internal suspend inline fun awaitWrites(onUnwritten: (Rejection) -> Unit) {
        blockTypes?.awaitWrites { unsaved -> onUnwritten(rejectionOf(unsaved)) }
    }

    internal fun rejectionOf(unsaved: UnsavedWrites): Rejection = when (val subjects = unsaved.subjects) {
        null -> Rejection(CommandProblem.GENERATED_CODE_NOT_WRITTEN, unsaved.reason)
        else -> Rejection(CommandProblem.CHANGES_NOT_WRITTEN, subjects, unsaved.reason)
    }

    /**
     * Runs [edit], which changes the files at [paths] (from the project's root) in place and which the watcher reports
     * ([com.pandulapeter.kubrikoCreator.project.OwnWrites.editing]), as whoever the command runs for. One that throws
     * leaves every one of them as it was ([allOrNothing]).
     */
    internal fun <T> editing(paths: Collection<String>, edit: () -> T): T {
        val files = paths.map { File(project.rootDirectory, it) }
        return scenes.ownWrites.editing(files) { scenes.ownWrites.allOrNothing(files, edit) }
    }

    /**
     * Reads the types again after a change rewrote their files, so that the next command doesn't write the old ones back,
     * returning once they are in memory. While they can't be read, or a change of one can't be written, they are read later.
     */
    internal suspend fun reloadTypes() {
        blockTypes?.reload(isPartOfChange = true)
    }

    /**
     * Reads the files again, for an agent that asks right after editing them, before the watcher has seen its edits.
     */
    internal suspend fun catchUpWithFiles() {
        rescanFiles()
        reloadTypes()
    }

    /**
     * A hash of the content of each type, Scene, Scene description, page, and file in [targets], by its target without Event
     * or Block indices, for telling whether it changed since. A deleted type, Scene, or file hashes as 0, so one that is
     * still deleted matches. A Scene that exists but can't be read right now (the running game holds it open on Windows)
     * gets null, and so does every other kind of target: a null hash isn't compared.
     */
    internal suspend fun contentHashesOf(targets: Collection<CommandTarget>): Map<CommandTarget, Int?> {
        val hashes = LinkedHashMap<CommandTarget, Int?>()
        val sceneNames = ArrayList<String>()
        val describedScenes = ArrayList<String>()
        val pageNames = ArrayList<String>()
        val filesByTarget = LinkedHashMap<CommandTarget, File>()
        targets.forEach { target ->
            when (target) {
                is CommandTarget.BlockType -> hashes[CommandTarget.BlockType(target.name)] = blockTypes?.let { it[target.name].hashCode() }
                is CommandTarget.Scene -> sceneNames += target.name
                is CommandTarget.SceneDescription -> describedScenes += target.name
                is CommandTarget.Page -> pageNames += target.name
                is CommandTarget.Document -> filesByTarget[target] = documents.fileOf(target.path)
                is CommandTarget.File -> filesByTarget[target] = File(project.rootDirectory, target.path)
                is CommandTarget.CustomEvent -> hashes[target] = blockTypes?.let { types -> types.customEvents.value.firstOrNull { it.name == target.name }.hashCode() }
                is CommandTarget.CastMember -> hashes[target] = blockTypes?.let { it.model.value.castMember(target.name).hashCode() }
                CommandTarget.VersionControl, CommandTarget.Game, CommandTarget.Project -> hashes[target] = null
            }
        }
        if (pageNames.isNotEmpty()) {
            withContext(ioDispatcher) { pageNames.forEach { name -> hashes[CommandTarget.Page(name)] = screenplay.readBytes(name)?.contentHashCode() ?: 0 } }
        }
        if (filesByTarget.isNotEmpty()) {
            withContext(ioDispatcher) { filesByTarget.forEach { (target, file) -> hashes[target] = hashOf(file) } }
        }
        if (sceneNames.isNotEmpty()) {
            withContext(ioDispatcher) {
                sceneNames.forEach { name -> hashes[CommandTarget.Scene(name)] = if (scenes.fileOf(name).isFile) scenes.read(name)?.hashCode() else 0 }
            }
        }
        if (describedScenes.isNotEmpty()) {
            val descriptions = withContext(ioDispatcher) { scenes.descriptions.allOrNull() }
            describedScenes.forEach { name -> hashes[CommandTarget.SceneDescription(name)] = descriptions?.let { it[name]?.hashCode() ?: 0 } }
        }
        return hashes
    }

    private fun hashOf(file: File): Int? = try {
        if (file.isFile) file.readBytes().contentHashCode() else 0
    } catch (_: IOException) {
        null
    }
}
