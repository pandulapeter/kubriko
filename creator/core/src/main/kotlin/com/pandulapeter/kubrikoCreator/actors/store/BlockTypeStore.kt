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
import com.pandulapeter.kubrikoCreator.actors.ActorTypeFamily
import com.pandulapeter.kubrikoCreator.actors.BlockTypeDefinition
import com.pandulapeter.kubrikoCreator.actors.BlockTypeKind
import com.pandulapeter.kubrikoCreator.actors.BlockTypeNaming
import com.pandulapeter.kubrikoCreator.actors.Conversations
import com.pandulapeter.kubrikoCreator.actors.CreatorProjectSettings
import com.pandulapeter.kubrikoCreator.actors.DefinitionKind
import com.pandulapeter.kubrikoCreator.actors.DefinitionKinds
import com.pandulapeter.kubrikoCreator.actors.DefinitionPaths
import com.pandulapeter.kubrikoCreator.actors.DefinitionPaths.CREATOR_DIRECTORY
import com.pandulapeter.kubrikoCreator.actors.DefinitionSets
import com.pandulapeter.kubrikoCreator.actors.FolderedKind
import com.pandulapeter.kubrikoCreator.actors.GeneratedCodeLocation
import com.pandulapeter.kubrikoCreator.actors.GeneratedNames
import com.pandulapeter.kubrikoCreator.actors.KotlinParent
import com.pandulapeter.kubrikoCreator.actors.KotlinWord
import com.pandulapeter.kubrikoCreator.actors.ManagerTypeDefinition
import com.pandulapeter.kubrikoCreator.actors.NameList
import com.pandulapeter.kubrikoCreator.actors.ProjectModel
import com.pandulapeter.kubrikoCreator.actors.SavedNames
import com.pandulapeter.kubrikoCreator.actors.StandIn
import com.pandulapeter.kubrikoCreator.actors.codegen.ActorListsCode
import com.pandulapeter.kubrikoCreator.actors.codegen.ActorTypeCodeGenerator
import com.pandulapeter.kubrikoCreator.actors.codegen.CastCode
import com.pandulapeter.kubrikoCreator.actors.codegen.ConversationsCode
import com.pandulapeter.kubrikoCreator.actors.codegen.ConvertedCode
import com.pandulapeter.kubrikoCreator.actors.codegen.CustomEventCode
import com.pandulapeter.kubrikoCreator.actors.codegen.GeneratedFamilies
import com.pandulapeter.kubrikoCreator.actors.codegen.GeneratedFile
import com.pandulapeter.kubrikoCreator.actors.codegen.KotlinManagerCode
import com.pandulapeter.kubrikoCreator.actors.codegen.ManagerTypeCodeGenerator
import com.pandulapeter.kubrikoCreator.actors.codegen.NavigationCode
import com.pandulapeter.kubrikoCreator.actors.codegen.OlderRoots
import com.pandulapeter.kubrikoCreator.actors.codegen.PluginManagers
import com.pandulapeter.kubrikoCreator.actors.codegen.SavingCode
import com.pandulapeter.kubrikoCreator.actors.codegen.ScenesCodeGenerator
import com.pandulapeter.kubrikoCreator.actors.codegen.SizeCode
import com.pandulapeter.kubrikoCreator.actors.codegen.StartsCode
import com.pandulapeter.kubrikoCreator.project.OwnWrites
import com.pandulapeter.kubrikoCreator.project.ProjectFormat
import com.pandulapeter.kubrikoCreator.project.ProjectRoot
import com.pandulapeter.kubrikoCreator.project.ProjectTree
import com.pandulapeter.kubrikoCreator.project.VersionCatalog
import com.pandulapeter.kubrikoCreator.sprites.SpriteSheet
import com.pandulapeter.kubrikoCreator.sprites.SpriteSheetFiles
import java.io.File
import java.io.IOException

/**
 * Reads and writes the block-built Actor types and Manager types of a project, keeping their generated Kotlin in sync.
 *
 * Definitions live in `.kubriko/actors` and `.kubriko/managers`, generated classes in the `generated` package of the
 * project's source folder. Deleting `.kubriko` leaves the generated classes in place, so the project keeps building.
 */
public class BlockTypeStore private constructor(
    private val rootDirectory: File,
    private val settings: CreatorProjectSettings,
    private val ownWrites: OwnWrites,
) : BlockTypeRepository {
    override val codeLocation: GeneratedCodeLocation = settings.resourcesPackage.let { resources ->
        if (resources == null) GeneratedCodeLocation(settings.sourceDirectory, settings.packageName) else GeneratedCodeLocation(settings.sourceDirectory, settings.packageName, resources)
    }

    override fun currentWriters(): Set<String> = ownWrites.currentWriters()

    override fun <T> writingAs(writers: Set<String>, write: () -> T): T = ownWrites.writingAs(writers, write)

    /**
     * Where the generated classes are written, relative to the project root.
     */
    public val generatedPath: String get() = codeLocation.directoryOf(ActorTypeCodeGenerator.GENERATED_PACKAGE)
    private val generatedDirectory get() = File(rootDirectory, generatedPath)
    private val generatedCode = GeneratedCodeFiles(rootDirectory, generatedDirectory, codeLocation) { ownWrites.record(it) }
    private val supportFiles = GeneratedSupportFiles(generatedCode)
    private val converted = ConvertedTypes(rootDirectory, codeLocation, ownWrites)
    private val overwritten = OverwrittenDefinitions(rootDirectory)
    private val definitionFiles: Map<DefinitionKind<*>, NamedDefinitionFiles<*>> = DefinitionKinds.all.associateWith { NamedDefinitionFiles(it, rootDirectory, ownWrites, overwritten) }
    private val wordFiles = KotlinWordFiles(rootDirectory, File(rootDirectory, settings.sourceDirectory), "${settings.packageName}.${ActorTypeCodeGenerator.GENERATED_PACKAGE}")
    private val savedNamesFile = SavedNamesFile(rootDirectory, ownWrites)
    private val typeFiles = TypeDefinitionFiles(rootDirectory, ownWrites, overwritten)

    /**
     * The Scenes folder the generated code loads Scenes from (in `composeResources`, next to the source folder), relative
     * to the project root, which is the one Scenes are made in.
     */
    public val scenePath: String get() = File(File(settings.sourceDirectory).parentFile, "composeResources/${ScenesCodeGenerator.SCENE_DIRECTORY}").invariantSeparatorsPath

    /**
     * Synchronized with the writes, as every function that reads or changes what is known of the files.
     */
    @Synchronized
    override fun read(): LoadedBlockTypes {
        val unreadable = ArrayList<UnreadableBlockTypeFile>()
        val texts = HashMap<File, String?>()
        val types = typeFiles.read(unreadable, texts)
        val convertedTypes = converted.read(unreadable)
        fun <T : Any> DefinitionSets.withReadOf(files: NamedDefinitionFiles<T>) = with(files.kind, files.read(unreadable, texts))
        val definitions = definitionFiles.values.fold(DefinitionSets.EMPTY) { sets, files -> sets.withReadOf(files) }
        val kotlin = wordFiles.read()
        val words = KotlinWord.withCategoriesOf(StandIn.addedTo(types, definitions), kotlin.words)
        overwritten.onRead(texts)
        return LoadedBlockTypes(types.sortedBy { it.name }, unreadable.sortedBy { it.path }, convertedTypes.map { it.name }, definitions, words, kotlin.parents, kotlin.managers, kotlin.history, kotlin.typeIds)
    }

    override fun wordsWith(path: String, text: String): List<KotlinWord> = wordFiles.wordsWith(path, text)

    @Synchronized
    override fun onReadTaken() {
        overwritten.onReadTaken()
        typeFiles.onReadTaken()
        converted.onReadTaken()
        definitionFiles.values.forEach { it.onReadTaken() }
    }

    @Synchronized
    override fun requireReadable(path: String) {
        val file = File(rootDirectory, path)
        typeFiles.requireReadable(file)
        definitionFiles.values.forEach { it.requireReadable(file) }
    }

    @Synchronized
    override fun keepDropped(texts: Map<String, String>): List<String> {
        requireRoot()
        return overwritten.keep(texts.map { (path, text) -> path.substringAfterLast('/') to text.encodeToByteArray() })
    }

    @Synchronized
    override fun takeOverwritten(): List<OverwrittenDefinition> = overwritten.take()

    @Synchronized
    override fun <T : Any> saveDefinition(kind: DefinitionKind<T>, definition: T) {
        requireRoot()
        @Suppress("UNCHECKED_CAST")
        val files = definitionFiles.getValue(kind) as NamedDefinitionFiles<T>
        files.write(definition)
    }

    @Synchronized
    override fun deleteDefinition(kind: DefinitionKind<*>, name: String) {
        requireRoot()
        definitionFiles.getValue(kind).delete(name)
    }

    @Synchronized
    override fun renameDefinitionCase(kind: DefinitionKind<*>, oldName: String, newName: String) {
        requireRoot()
        definitionFiles.getValue(kind).renameCase(oldName, newName)
    }

    override fun folders(kind: FolderedKind): Set<String> {
        val directory = File(rootDirectory, kind.directory)
        return ProjectTree.walkListable(directory).filter { it.isDirectory && it != directory }.mapTo(sortedSetOf()) { it.relativeTo(directory).invariantSeparatorsPath }
    }

    override fun createFolder(kind: FolderedKind, path: String) {
        requireRoot()
        File(rootDirectory, DefinitionPaths.folderPath(kind, path)).mkdirs()
    }

    override fun deleteFolder(kind: FolderedKind, path: String) {
        requireRoot()
        val folder = File(rootDirectory, DefinitionPaths.folderPath(kind, path))
        if (folder.walkTopDown().none { it.isFile }) folder.deleteRecursively()
    }

    /**
     * Writes [definition], without regenerating any code ([regenerate] does that, once for many changes), and deletes the
     * other files of its name and kind that the last [load] found or this store wrote since (those of a type moved to
     * another folder), only once it is written, so a failed write leaves the type where it was. A file of the same name
     * copied into another folder after that load is left alone, and the next load reports both as the same name held twice.
     */
    @Synchronized
    override fun save(definition: BlockTypeDefinition, isReplacing: Boolean) {
        requireRoot()
        typeFiles.write(definition)
        if (isReplacing) {
            BlockTypeKind.entries.filter { it != definition.kind }.forEach { kind -> typeFiles.delete(kind, definition.name) }
            deleteGeneratedCode(definition.name)
        }
    }

    /**
     * Moves the class of the Actor type [definition] out of the generated code into the project's package as the user's
     * own ([convertedClass], [ConvertedTypes]), then deletes its definition and generated class, so that from the next
     * [regenerate] on it is no longer generated, while what the others' code gives the game still counts it.
     *
     * @throws IOException If it has no generated class, its class can't be written where it goes, or its definition
     *   can't be deleted (a file another program holds open), each of which leaves it as it was.
     */
    @Synchronized
    override fun convertToCode(definition: ActorTypeDefinition) {
        requireRoot()
        converted.convert(definition, convertedClass(definition.name))
        BlockTypeKind.entries.forEach { kind -> typeFiles.tryDeleting(kind, definition.name) }
        if (BlockTypeKind.entries.any { kind -> typeFiles.named(kind, definition.name).any(File::exists) }) {
            // Left half deleted, it would come back as a block-built type beside the converted class.
            converted.undo(definition.name)
            save(definition)
            throw IOException("The definition of ${definition.name} couldn't be deleted, so it isn't converted.")
        }
        ownWrites.record(generatedFile(definition.name))
        deleteGeneratedCode(definition.name, evenIfChangedByHand = true)
    }

    @Synchronized
    override fun convertedClass(name: String): String {
        val generated = generatedFile(name)
        if (!generated.isFile) throw IOException("$name has no generated class to convert.")
        // The file of a type with children also holds the base class others reach its Actors through.
        val generatedNames = generatedDirectory.listFiles().orEmpty().filter { it.isFile && it.extension == "kt" }
            .flatMapTo(HashSet()) { listOf(it.nameWithoutExtension, it.nameWithoutExtension + BlockTypeNaming.BASE_SUFFIX) + GeneratedNames.ALSO_DECLARED[it.nameWithoutExtension].orEmpty() }
        return ConvertedCode.of(generated.readText(), name, settings.packageName, generatedNames)
    }

    /**
     * Where the class of the converted Actor type [name] goes, relative to the project root.
     */
    override fun convertedClassPath(name: String): String = converted.classPath(name)

    @Synchronized
    override fun delete(name: String) {
        requireRoot()
        BlockTypeKind.entries.forEach { kind -> typeFiles.delete(kind, name) }
        deleteGeneratedCode(name)
    }

    /**
     * Moves what [delete] would delete of [oldName] to [newName] instead, files that are already gone (moved by a try that
     * failed after) left out, keeping the index in step.
     */
    @Synchronized
    override fun renameCase(kind: BlockTypeKind, oldName: String, newName: String) {
        requireRoot()
        val definitionMoves = typeFiles.movesTo(kind, oldName, newName)
        val generatedMove = generatedFile(oldName).takeIf { it.exists() }?.let { it to generatedFile(newName) }
        definitionMoves.forEach { (source, _) -> ownWrites.noteFound(source) }
        CaseRenames.move(definitionMoves + listOfNotNull(generatedMove)) { ownWrites.record(it) }
        typeFiles.onMoved(kind, oldName, newName, definitionMoves)
        generatedCode.forget(oldName)
        lastGeneration = null
    }

    /**
     * Gives the files of what was being renamed only in capital letters when Kubriko Creator ended the name they hold back, and
     * finishes what was being moved to another folder.
     * Called before the first [read], while no other Kubriko Creator has the project open. Blocks.
     */
    @Synchronized
    public fun cleanUpInterruptedChanges() {
        InterruptedCaseRenames.undo(rootDirectory, generatedDirectory) { ownWrites.record(it) }
        InterruptedMoves.finish(rootDirectory) { ownWrites.record(it) }
    }

    /**
     * Deletes the generated code of [name], unless it was changed by hand and isn't [evenIfChangedByHand]: the next
     * [regenerate] keeps that and reports it as a leftover.
     */
    private fun deleteGeneratedCode(name: String, evenIfChangedByHand: Boolean = false) {
        val file = generatedFile(name)
        if ((evenIfChangedByHand || !file.isFile || GeneratedFile.isUnchanged(file.readText())) && file.delete()) ownWrites.record(file)
        generatedCode.forget(name)
        // Its code may be gone, so the next regeneration writes it even from the same types, as after an undone delete.
        lastGeneration = null
    }

    /**
     * What the last [regenerate] generated from, and what it found, so that regenerating from the same types, Scene
     * music, sprite sheets, and Kubriko version (after a Scene change, for example) does nothing.
     */
    private var lastGeneration: Generation? = null

    private val spriteSheetFiles = SpriteSheetFiles()
    private val typeCode = GeneratedTypeCode()

    private data class Generation(
        val definitions: List<BlockTypeDefinition>,
        val converted: List<ActorTypeDefinition>,
        val sceneMusic: Set<String>,
        val spriteSheets: Map<String, SpriteSheet>,
        val kubrikoVersion: String?,
        val projectDefinitions: DefinitionSets,
        val kotlin: ProjectKotlin,
        val savedNames: SavedNames,
    )

    /**
     * Synchronized with the writes, since [delete] and [convertToCode] change what it knows of the generated files.
     */
    @Synchronized
    override fun regenerate(project: ProjectModel, overwriting: Set<String>): RegeneratedCode {
        requireRoot()
        val definitions = project.typesAsGenerated
        val typeNames = definitions.mapTo(HashSet()) { it.name }
        val generation = Generation(definitions, converted.types.filter { it.name !in typeNames }, sceneMusic(), spriteSheetFiles.read(rootDirectory), VersionCatalog.kubrikoVersionIn(rootDirectory), project.definitions, wordFiles.read(), savedNamesFile.read())
        if (overwriting.isEmpty() && lastGeneration == generation && isGeneratedCodeAsLeft()) return found(typeNames, generatedCode.removeLeftovers(typeNames))
        lastGeneration = null
        val customEvents = project.customEvents
        val receivable = CustomEventCode.withReceivable(KotlinParent.applyTo(definitions, generation.kotlin.parents), customEvents, generation.kotlin.words)
        val actorTypes = receivable.filterIsInstance<ActorTypeDefinition>()
        val family = ActorTypeFamily(actorTypes, project.cast)
        val actorTypeNames = NameList(actorTypes.map { it.name })
        val managerTypes = receivable.filterIsInstance<ManagerTypeDefinition>()
        // Converted types get no class, but what the others' code gives the game (sprites, sounds, plugins, counts) still
        // counts them, since their classes, now the user's, still use it.
        val supportTypes = KotlinParent.withSpritesDrawn(definitions, generation.kotlin.parents) + generation.converted + Conversations.standIn(project.conversations)
        val pluginManagers = PluginManagers.of(supportTypes, generation.sceneMusic, ActorTypeFamily(actorTypes + generation.converted, project.cast), KotlinWord.withEventsOf(generation.kotlin.words, customEvents), generation.kotlin.parents)
            .let { it.copy(createdByGame = generation.kotlin.createdPluginManagers, usesSaving = it.usesSaving || generation.kotlin.usesSaving, savesBeats = it.savesBeats || generation.kotlin.usesSaving) }
            .let { if (NavigationCode.isIn(generation.kubrikoVersion)) it else it.copy(navigatingActorTypeNames = emptySet()) }
        val families = GeneratedFamilies(
            actorTypes = actorTypes + generation.converted,
            managerTypes = managerTypes,
            collidableActorTypeNames = pluginManagers.collidableActorTypeNames,
            family = family,
            spriteSheets = generation.spriteSheets,
            hasResizableMasks = SizeCode.hasResizableMasks(generation.kubrikoVersion),
            customEvents = customEvents,
            words = generation.kotlin.words,
            kotlinParents = generation.kotlin.parents,
            navigatingActorTypeNames = pluginManagers.navigatingActorTypeNames,
            conversations = project.conversations,
            olderRoots = OlderRoots.of(family.namesWithChildren.filterTo(HashSet()) { it !in overwriting }, generatedCode::isKeptWithout),
        )
        generatedDirectory.mkdirs()
        typeCode.begin(ProjectShape.of(settings.packageName, receivable, generation.converted, generation.kotlin, generation.kubrikoVersion, project.definitions, families, pluginManagers.usesSaving))
        receivable.forEach { definition ->
            val isInFamily = family.parentOf(definition.name) != null || family.hasChildren(definition.name)
            generatedCode.writeUnlessChangedByHand(
                name = definition.name,
                isOverwriting = definition.name in overwriting,
                text = typeCode.textOf(definition, isCached = !isInFamily && definition.name !in overwriting) {
                    when (definition) {
                        is ActorTypeDefinition -> ActorTypeCodeGenerator.generateActorType(
                            definition = definition,
                            packageName = settings.packageName,
                            knownActorTypeNames = actorTypeNames,
                            managerTypes = managerTypes,
                            collidableActorTypeNames = pluginManagers.collidableActorTypeNames,
                            actorTypes = actorTypes,
                            spriteSheets = generation.spriteSheets,
                            families = families,
                        )
                        is ManagerTypeDefinition -> ManagerTypeCodeGenerator.generateManagerType(definition, settings.packageName, actorTypeNames, managerTypes, family, customEvents, generation.kotlin.words, generation.kotlin.parents, families.conversations, pluginManagers.usesSaving)
                    }
                },
            )
        }
        supportFiles.write(
            packageName = settings.packageName,
            overwriting = overwriting,
            receivable = receivable,
            actorTypeNames = actorTypeNames,
            managerTypes = managerTypes,
            family = family,
            families = families,
            customEvents = customEvents,
            conversations = project.conversations,
            pluginManagers = pluginManagers,
            kubrikoVersion = generation.kubrikoVersion,
            kotlin = generation.kotlin,
            savedNames = generation.savedNames,
        )
        val hasConversations = GeneratedSupportFiles.needsConversations(project.conversations, receivable, generation.kotlin)
        neededManagers = managerTypes.map { it.name } + pluginManagers.managerNames + generation.kotlin.managers + StartsCode.NAME + ActorListsCode.NAME + listOfNotNull(CastCode.NAME.takeIf { GeneratedSupportFiles.needsCast(family, hasConversations, pluginManagers, generation.kotlin) }, SavingCode.NAME.takeIf { pluginManagers.usesSaving }, ConversationsCode.NAME.takeIf { hasConversations })
        val removedLeftovers = generatedCode.removeLeftovers(typeNames)
        lastGeneration = generation
        return found(typeNames, removedLeftovers)
    }

    @Synchronized
    override fun isGeneratedCodeAsLeft(): Boolean = generatedCode.areAsLeft() && !generatedCode.hasUnknown()

    private fun found(typeNames: Set<String>, removedLeftovers: List<String> = emptyList()) = RegeneratedCode(
        changedByHand = generatedCode.changedByHand.filterTo(HashSet()) { it in typeNames },
        supportFilesChangedByHand = generatedCode.changedByHand.filterTo(HashSet()) { it in GeneratedNames.ALL },
        removedLeftovers = removedLeftovers,
        leftoversChangedByHand = generatedCode.leftoversChangedByHand,
        managersNotCreated = if (ManagerTypeCodeGenerator.WIRING_NAME in generatedCode.changedByHand) KotlinManagerCode.notCreatedBy(generatedFile(ManagerTypeCodeGenerator.WIRING_NAME).readText(), neededManagers) else emptySet(),
    )

    /**
     * The Managers the last generated wiring creates.
     */
    private var neededManagers = emptyList<String>()

    /**
     * The music of every Scene the game can load (those next to the source folder, in `composeResources`) that has some.
     */
    private fun sceneMusic(): Set<String> = sceneMusicCache.musicIn(File(rootDirectory, scenePath))

    private val sceneMusicCache = SceneMusicCache()

    private fun generatedFile(name: String) = generatedCode.fileOf(name)

    /**
     * Called before every write, move, and delete, which would otherwise build a project of folders at the old path.
     */
    private fun requireRoot() = ProjectRoot.requirePresent(rootDirectory)

    public companion object {
        public const val SETTINGS_FILE: String = "$CREATOR_DIRECTORY/project.json"

        /**
         * The template version of a project whose files never came from a template.
         */
        public const val NOT_FROM_TEMPLATE: Int = CreatorProjectSettings.NOT_FROM_TEMPLATE

        /**
         * The [SETTINGS_FILE] of a project that wasn't made from a template and keeps its code at [location], as
         * [creatorVersion] of Kubriko Creator opts it in to block-built Actor types.
         */
        public fun settingsTextOf(location: GeneratedCodeLocation, creatorVersion: String): String = DefinitionJson.encode(
            CreatorProjectSettings.serializer(),
            CreatorProjectSettings(
                packageName = location.packageName,
                sourceDirectory = location.sourceDirectory,
                resourcesPackage = location.resourcesPackage.takeIf { it != "${location.packageName}.${GeneratedCodeLocation.RESOURCES_PACKAGE}" },
                templateVersion = CreatorProjectSettings.NOT_FROM_TEMPLATE,
                formatVersion = ProjectFormat.CURRENT_VERSION,
                minimumCreatorVersion = creatorVersion,
            ),
        )

        /**
         * The store of the project in [rootDirectory], or null if the project hasn't opted in to block-built Actor types.
         *
         * @throws com.pandulapeter.kubrikoCreator.project.UnreadableProjectFileException If its `.kubriko/project.json`
         *   can't be read or doesn't hold valid settings, saying what is wrong in it.
         */
        public fun open(rootDirectory: File, ownWrites: OwnWrites = OwnWrites()): BlockTypeStore? = File(rootDirectory, SETTINGS_FILE).takeIf { it.isFile }?.let { settingsFile ->
            BlockTypeStore(rootDirectory, ProjectSettingsReader.read(settingsFile, DefinitionJson.json), ownWrites)
        }
    }
}
