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
import com.pandulapeter.kubrikoCreator.actors.CreatorProjectSettings
import com.pandulapeter.kubrikoCreator.actors.CustomEventDefinition
import com.pandulapeter.kubrikoCreator.actors.DefinitionPaths.CREATOR_DIRECTORY
import com.pandulapeter.kubrikoCreator.actors.DefinitionPaths.definitionPath
import com.pandulapeter.kubrikoCreator.actors.DefinitionPaths.definitionsFolder
import com.pandulapeter.kubrikoCreator.actors.EventDefinition
import com.pandulapeter.kubrikoCreator.actors.GeneratedCodeLocation
import com.pandulapeter.kubrikoCreator.actors.GeneratedNames
import com.pandulapeter.kubrikoCreator.actors.KotlinParent
import com.pandulapeter.kubrikoCreator.actors.KotlinWord
import com.pandulapeter.kubrikoCreator.actors.ManagerTypeDefinition
import com.pandulapeter.kubrikoCreator.actors.ProjectCustomBlocks
import com.pandulapeter.kubrikoCreator.actors.PropertyNaming
import com.pandulapeter.kubrikoCreator.actors.codegen.ActedOnCode
import com.pandulapeter.kubrikoCreator.actors.codegen.ActorListsCode
import com.pandulapeter.kubrikoCreator.actors.codegen.ActorTypeCodeGenerator
import com.pandulapeter.kubrikoCreator.actors.codegen.AudioCodeGenerator
import com.pandulapeter.kubrikoCreator.actors.codegen.ConvertedCode
import com.pandulapeter.kubrikoCreator.actors.codegen.CustomEventCode
import com.pandulapeter.kubrikoCreator.actors.codegen.CustomEventDelivery
import com.pandulapeter.kubrikoCreator.actors.codegen.GeneratedFamilies
import com.pandulapeter.kubrikoCreator.actors.codegen.GeneratedFile
import com.pandulapeter.kubrikoCreator.actors.codegen.KotlinManagerCode
import com.pandulapeter.kubrikoCreator.actors.codegen.ManagerTypeCodeGenerator
import com.pandulapeter.kubrikoCreator.actors.codegen.NamedActorCode
import com.pandulapeter.kubrikoCreator.actors.codegen.PluginManagers
import com.pandulapeter.kubrikoCreator.actors.codegen.SceneSettingsCodeGenerator
import com.pandulapeter.kubrikoCreator.actors.codegen.ScenesCodeGenerator
import com.pandulapeter.kubrikoCreator.actors.codegen.SightCode
import com.pandulapeter.kubrikoCreator.actors.codegen.SizeCode
import com.pandulapeter.kubrikoCreator.actors.codegen.SpritesCodeGenerator
import com.pandulapeter.kubrikoCreator.foundation.writeTextAtomically
import com.pandulapeter.kubrikoCreator.project.OwnWrites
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
    override val codeLocation: GeneratedCodeLocation get() = GeneratedCodeLocation(settings.sourceDirectory, settings.packageName)

    /**
     * Where the generated classes are written, relative to the project root.
     */
    public val generatedPath: String get() = codeLocation.directoryOf(ActorTypeCodeGenerator.GENERATED_PACKAGE)
    private val generatedDirectory get() = File(rootDirectory, generatedPath)
    private val converted = ConvertedTypes(rootDirectory, codeLocation, ownWrites)
    private val projectBlockFiles = NamedDefinitionFiles.projectBlocks(rootDirectory, ownWrites)
    private val wordFiles = KotlinWordFiles(rootDirectory, File(rootDirectory, settings.sourceDirectory), "${settings.packageName}.${ActorTypeCodeGenerator.GENERATED_PACKAGE}")
    private val customEventFiles = NamedDefinitionFiles.customEvents(rootDirectory, ownWrites)

    /**
     * The Scenes folder the generated code loads Scenes from (in `composeResources`, next to the source folder), relative
     * to the project root, which is the one Scenes are made in.
     */
    public val scenePath: String get() = File(File(settings.sourceDirectory).parentFile, "composeResources/${ScenesCodeGenerator.SCENE_DIRECTORY}").invariantSeparatorsPath

    /**
     * The definition files the last [load] couldn't read, which [save] and [delete] leave alone.
     */
    private var unreadableFiles = emptySet<File>()

    /**
     * The definition files of each kind by name, as the last [load] found them and [save] and [delete] changed them since,
     * so that a write needn't walk the definitions folder. Until the first [load] ([isIndexed]), writes walk it instead.
     */
    private val filesByName = HashMap<BlockTypeKind, HashMap<String, MutableSet<File>>>()
    private var isIndexed = false

    /**
     * Synchronized with [save] and [delete], which a write batch may run on another thread while a reload loads.
     */
    @Synchronized
    override fun load(): LoadedBlockTypes {
        val readable = ArrayList<Pair<String, BlockTypeDefinition>>()
        val unreadable = ArrayList<UnreadableBlockTypeFile>()
        filesByName.clear()
        BlockTypeKind.entries.forEach { kind ->
            val index = filesByName.getOrPut(kind) { HashMap() }
            definitionFiles(kind).forEach { file ->
                index.getOrPut(file.nameWithoutExtension) { HashSet() } += file
                val path = file.relativeTo(rootDirectory).invariantSeparatorsPath
                val definition = try {
                    decode(kind, file.readText()).withFolder(folderOf(kind, file))
                } catch (exception: Exception) {
                    unreadable += UnreadableBlockTypeFile(path, BlockTypeFileProblem.Unparsable(reasonOf(exception)))
                    return@forEach
                }
                when {
                    definition.name != file.nameWithoutExtension -> BlockTypeFileProblem.NameMismatch(definition.name)
                    !BlockTypeNaming.isWellFormed(definition.name) -> BlockTypeFileProblem.InvalidName(definition.name)
                    BlockTypeNaming.isReserved(definition.name, kind) -> BlockTypeFileProblem.ReservedName(definition.name)
                    else -> invalidPropertyNameOf(definition)?.let(BlockTypeFileProblem::InvalidPropertyName)
                }?.let { unreadable += UnreadableBlockTypeFile(path, it) } ?: run { readable += path to definition }
            }
        }
        val pathsByName = readable.groupBy({ it.second.name.lowercase() }, { it.first })
        val types = readable.mapNotNull { (path, definition) ->
            val paths = pathsByName.getValue(definition.name.lowercase())
            if (paths.size == 1) {
                definition
            } else {
                unreadable += UnreadableBlockTypeFile(path, BlockTypeFileProblem.DuplicateName((paths - path).sorted()))
                null
            }
        }
        unreadable += converted.read()
        val projectBlocks = projectBlockFiles.read(unreadable)
        val customEvents = customEventFiles.read(unreadable)
        unreadableFiles = unreadable.mapTo(HashSet()) { File(rootDirectory, it.path) }
        isIndexed = true
        val kotlin = wordFiles.read()
        val words = KotlinWord.withCategoriesOf(ProjectCustomBlocks.withStandIn(types, projectBlocks), kotlin.words)
        return LoadedBlockTypes(types.sortedBy { it.name }, unreadable.sortedBy { it.path }, converted.types.map { it.name }, projectBlocks, customEvents, words, kotlin.parents, kotlin.managers, kotlin.history)
    }

    override fun saveProjectBlock(block: EventDefinition) {
        val file = projectBlockFiles.fileOf(checkNotNull(block.name))
        if (file in unreadableFiles) throw IOException("${file.path} couldn't be read, so it isn't written over.")
        projectBlockFiles.write(file, block)
    }

    override fun deleteProjectBlock(name: String) {
        projectBlockFiles.delete(projectBlockFiles.fileOf(name))
    }

    override fun saveCustomEvent(event: CustomEventDefinition) {
        val file = customEventFiles.fileOf(event.name)
        if (file in unreadableFiles) throw IOException("${file.path} couldn't be read, so it isn't written over.")
        customEventFiles.write(file, event)
    }

    override fun deleteCustomEvent(name: String) {
        customEventFiles.delete(customEventFiles.fileOf(name))
    }

    /**
     * The first of the type's own Properties whose name can't be one among the others (a name listed twice counts as
     * taken), or null. Inherited Properties are left to the commands, since a child may repeat one to change its value.
     */
    private fun invalidPropertyNameOf(definition: BlockTypeDefinition): String? {
        val names = definition.properties.map { it.name }
        return names.firstOrNull { name -> PropertyNaming.validate(name, names - name, definition.kind) != null }
    }

    private fun decode(kind: BlockTypeKind, text: String): BlockTypeDefinition = when (kind) {
        BlockTypeKind.ACTOR -> DefinitionJson.decode(ActorTypeDefinition.serializer(), text)
        BlockTypeKind.MANAGER -> DefinitionJson.decode(ManagerTypeDefinition.serializer(), text)
    }

    override fun folders(kind: BlockTypeKind): Set<String> = definitionsDirectory(kind).walkTopDown()
        .filter { it.isDirectory && it != definitionsDirectory(kind) }
        .mapTo(sortedSetOf()) { it.relativeTo(definitionsDirectory(kind)).invariantSeparatorsPath }

    override fun createFolder(kind: BlockTypeKind, path: String) {
        File(definitionsDirectory(kind), path).mkdirs()
    }

    override fun deleteFolder(kind: BlockTypeKind, path: String) {
        val folder = File(definitionsDirectory(kind), path)
        if (folder.walkTopDown().none { it.isFile }) folder.deleteRecursively()
    }

    /**
     * Writes [definition], without regenerating any code ([regenerate] does that, once for many changes), and deletes the
     * other files of its name and kind that the last [load] found or this store wrote since (those of a type moved to
     * another folder). A file of the same name copied into another folder after that load is left alone, and the next
     * load reports both as the same name held twice.
     */
    @Synchronized
    override fun save(definition: BlockTypeDefinition, isReplacing: Boolean) {
        val text = when (definition) {
            is ActorTypeDefinition -> DefinitionJson.encode(ActorTypeDefinition.serializer(), definition)
            is ManagerTypeDefinition -> DefinitionJson.encode(ManagerTypeDefinition.serializer(), definition)
        }
        val file = File(rootDirectory, definitionPath(definition))
        if (file in unreadableFiles) throw IOException("${file.path} couldn't be read, so it isn't written over.")
        deleteDefinitionFiles(definition.kind, definition.name, except = file)
        file.parentFile.mkdirs()
        file.writeTextAtomically(text)
        ownWrites.record(file)
        if (isIndexed) filesByName.getValue(definition.kind).getOrPut(definition.name) { HashSet() } += file
        if (isReplacing) {
            BlockTypeKind.entries.filter { it != definition.kind }.forEach { kind -> deleteDefinitionFiles(kind, definition.name) }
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
        converted.convert(definition, convertedClass(definition.name))
        BlockTypeKind.entries.forEach { kind -> deleteDefinitionFiles(kind, definition.name) }
        if (BlockTypeKind.entries.any { kind -> definitionFilesNamed(kind, definition.name).any(File::exists) }) {
            // Left half deleted, it would come back as a block-built type beside the converted class.
            converted.undo(definition.name)
            save(definition)
            throw IOException("The definition of ${definition.name} couldn't be deleted, so it isn't converted.")
        }
        ownWrites.record(generatedFile(definition.name))
        deleteGeneratedCode(definition.name)
    }

    @Synchronized
    override fun convertedClass(name: String): String {
        val generated = generatedFile(name)
        if (!generated.isFile) throw IOException("$name has no generated class to convert.")
        // The file of a type with children also holds the base class others reach its Actors through.
        val generatedNames = generatedDirectory.listFiles().orEmpty().filter { it.isFile && it.extension == "kt" }
            .flatMapTo(HashSet()) { listOf(it.nameWithoutExtension, it.nameWithoutExtension + BlockTypeNaming.BASE_SUFFIX) }
        return ConvertedCode.of(generated.readText(), name, settings.packageName, generatedNames)
    }

    /**
     * Where the class of the converted Actor type [name] goes, relative to the project root.
     */
    override fun convertedClassPath(name: String): String = converted.classPath(name)

    @Synchronized
    override fun delete(name: String) {
        BlockTypeKind.entries.forEach { kind -> deleteDefinitionFiles(kind, name) }
        deleteGeneratedCode(name)
    }

    private fun deleteGeneratedCode(name: String) {
        generatedFile(name).delete()
        generatedTexts.remove(name)
        changedByHand.remove(name)
        // Its code is gone, so the next regeneration writes it even from the same types, as after an undone delete.
        lastGeneration = null
    }

    /**
     * What each generated file held when Kubriko Creator last read or wrote it, by type name, with the length and
     * modification time it had then, so that a file whose new code is the same isn't read again unless it changed since.
     */
    private val generatedTexts = HashMap<String, KnownFile>()

    private class KnownFile(val text: String, val length: Long, val lastModified: Long)

    /**
     * The types whose generated code was changed by hand, as last found: one whose code didn't change since stays here.
     */
    private val changedByHand = HashSet<String>()

    /**
     * What the last [regenerate] generated from, and what it found, so that regenerating from the same types, Scene
     * music, sprite sheets, and Kubriko version (after a Scene change, for example) does nothing.
     */
    private var lastGeneration: Generation? = null

    private val spriteSheetFiles = SpriteSheetFiles()

    private data class Generation(
        val definitions: List<BlockTypeDefinition>,
        val converted: List<ActorTypeDefinition>,
        val sceneMusic: Set<String>,
        val spriteSheets: Map<String, SpriteSheet>,
        val kubrikoVersion: String?,
        val customEvents: List<CustomEventDefinition>,
        val kotlin: ProjectKotlin,
    )

    override fun regenerate(definitions: List<BlockTypeDefinition>, overwriting: Set<String>, customEvents: List<CustomEventDefinition>): RegeneratedCode {
        val typeNames = definitions.mapTo(HashSet()) { it.name }
        val generation = Generation(definitions, converted.types.filter { it.name !in typeNames }, sceneMusic(), spriteSheetFiles.read(rootDirectory), kubrikoVersion(), customEvents, wordFiles.read())
        if (overwriting.isEmpty() && lastGeneration == generation && generatedFilesAreAsLeft()) return found(typeNames, removeLeftovers(typeNames))
        lastGeneration = null
        val receivable = CustomEventCode.withReceivable(KotlinParent.applyTo(definitions, generation.kotlin.parents), customEvents, generation.kotlin.words)
        val actorTypes = receivable.filterIsInstance<ActorTypeDefinition>()
        val family = ActorTypeFamily(actorTypes)
        val actorTypeNames = actorTypes.map { it.name }
        val managerTypes = receivable.filterIsInstance<ManagerTypeDefinition>()
        // Converted types get no class, but what the others' code gives the game (sprites, sounds, plugins, counts) still
        // counts them, since their classes, now the user's, still use it.
        val supportTypes = KotlinParent.withSpritesDrawn(definitions, generation.kotlin.parents) + generation.converted
        val pluginManagers = PluginManagers.of(supportTypes, generation.sceneMusic, ActorTypeFamily(actorTypes + generation.converted), KotlinWord.withEventsOf(generation.kotlin.words, customEvents), generation.kotlin.parents)
            .copy(createdByGame = generation.kotlin.createdPluginManagers)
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
        )
        generatedDirectory.mkdirs()
        receivable.forEach { definition ->
            writeUnlessChangedByHand(
                name = definition.name,
                isOverwriting = definition.name in overwriting,
                text = when (definition) {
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
                    is ManagerTypeDefinition -> ManagerTypeCodeGenerator.generateManagerType(definition, settings.packageName, actorTypeNames, managerTypes, family, customEvents, generation.kotlin.words, generation.kotlin.parents)
                },
            )
        }
        writeUnlessChangedByHand(ActorTypeCodeGenerator.REGISTRY_NAME, ActorTypeCodeGenerator.generateRegistry(actorTypeNames, settings.packageName, managerTypes, family.namesWithChildren))
        writeUnlessChangedByHand(ScenesCodeGenerator.SCENES_NAME, ScenesCodeGenerator.generate(settings.packageName, families.countedTypes, CustomEventDelivery.of(receivable, customEvents, family)))
        writeUnlessChangedByHand(ActorListsCode.NAME, ActorListsCode.generate(settings.packageName))
        writeUnlessChangedByHand(SightCode.NAME, SightCode.generate(settings.packageName))
        writeUnlessChangedByHand(NamedActorCode.INTERFACE, NamedActorCode.generate(settings.packageName))
        writeUnlessChangedByHand(ActedOnCode.INTERFACE, ActedOnCode.generate(settings.packageName))
        writeUnlessChangedByHand(SceneSettingsCodeGenerator.SETTINGS_NAME, SceneSettingsCodeGenerator.generate(settings.packageName))
        writeUnlessChangedByHand(ManagerTypeCodeGenerator.WIRING_NAME, ManagerTypeCodeGenerator.generateWiring(managerTypes.map { it.name }, settings.packageName, pluginManagers, generation.kotlin.managers, managerTypes.filter { it.kotlinParent != null }.mapTo(HashSet()) { it.name }))
        writeUnlessChangedByHand(
            AudioCodeGenerator.AUDIO_NAME,
            if (pluginManagers.usesAudio) {
                AudioCodeGenerator.generate(settings.packageName, pluginManagers.sounds, pluginManagers.music, AudioCodeGenerator.takesSoundVolume(generation.kubrikoVersion, pluginManagers.usesSoundVolume))
            } else {
                null
            },
        )
        writeUnlessChangedByHand(
            SpritesCodeGenerator.SPRITES_NAME,
            if (pluginManagers.usesSprites) SpritesCodeGenerator.generate(settings.packageName, pluginManagers.sprites) else null,
        )
        neededManagers = managerTypes.map { it.name } + pluginManagers.managerNames + generation.kotlin.managers + ActorListsCode.NAME
        val removedLeftovers = removeLeftovers(typeNames)
        lastGeneration = generation
        return found(typeNames, removedLeftovers)
    }

    private fun found(typeNames: Set<String>, removedLeftovers: List<String> = emptyList()) = RegeneratedCode(
        changedByHand = changedByHand.filterTo(HashSet()) { it in typeNames },
        removedLeftovers = removedLeftovers,
        leftoversChangedByHand = leftoversChangedByHand,
        managersNotCreated = if (ManagerTypeCodeGenerator.WIRING_NAME in changedByHand) KotlinManagerCode.notCreatedBy(generatedFile(ManagerTypeCodeGenerator.WIRING_NAME).readText(), neededManagers) else emptySet(),
    )

    /**
     * The Managers the last generated wiring creates.
     */
    private var neededManagers = emptyList<String>()

    /**
     * The generated files the last [removeLeftovers] kept because they were changed by hand, by path from the project root.
     */
    private var leftoversChangedByHand = emptySet<String>()

    /**
     * Deletes the generated files that belong to none of [typeNames] and aren't one of the files every project has,
     * unless they were changed by hand, and returns their paths from the project root. Names are compared ignoring case,
     * since on most file systems a file differing only in case is the type's own.
     */
    private fun removeLeftovers(typeNames: Set<String>): List<String> {
        val currentNames = (typeNames + GeneratedNames.ALL).mapTo(HashSet()) { it.lowercase() }
        val removed = ArrayList<String>()
        val keptChangedByHand = HashSet<String>()
        generatedDirectory.listFiles().orEmpty().filter { it.isFile && it.extension == "kt" && it.nameWithoutExtension.lowercase() !in currentNames }.forEach { file ->
            val path = file.relativeTo(rootDirectory).invariantSeparatorsPath
            when {
                !GeneratedFile.isUnchanged(file.readText()) -> keptChangedByHand += path
                file.delete() -> removed += path
            }
            generatedTexts.remove(file.nameWithoutExtension)
            changedByHand.remove(file.nameWithoutExtension)
        }
        leftoversChangedByHand = keptChangedByHand
        return removed.sorted()
    }

    /**
     * Whether every generated file this store knows is still as it left it.
     */
    private fun generatedFilesAreAsLeft() = generatedTexts.all { (name, known) ->
        val file = generatedFile(name)
        known.length == file.length() && known.lastModified == file.lastModified()
    }

    /**
     * Writes the generated file [name], or deletes it if [text] is null, unless it was changed by hand (and isn't being
     * [isOverwriting]). A file that already holds [text] is left alone, without even reading it when this store wrote
     * or read that text last.
     */
    private fun writeUnlessChangedByHand(name: String, text: String?, isOverwriting: Boolean = false) {
        val file = generatedFile(name)
        val known = generatedTexts[name]
        if (!isOverwriting && known != null && known.text == text && known.length == file.length() && known.lastModified == file.lastModified()) return
        val current = if (file.isFile) file.readText() else null
        if (current != null && !isOverwriting && !GeneratedFile.isUnchanged(current)) {
            changedByHand += name
            generatedTexts.remove(name)
            return
        }
        changedByHand -= name
        if (text == null) {
            file.delete()
            generatedTexts.remove(name)
        } else {
            if (current?.replace("\r\n", "\n") != text) file.writeTextAtomically(text)
            generatedTexts[name] = KnownFile(text, file.length(), file.lastModified())
        }
    }

    /**
     * The project's Kubriko version, as its version catalog names it, or null if it doesn't.
     */
    private fun kubrikoVersion() = File(rootDirectory, VersionCatalog.FILE).takeIf { it.isFile }?.readText()?.let(VersionCatalog::kubrikoVersion)

    /**
     * The music of every Scene the game can load (those next to the source folder, in `composeResources`) that has some.
     */
    private fun sceneMusic(): Set<String> = sceneMusicCache.musicIn(File(rootDirectory, scenePath))

    private val sceneMusicCache = SceneMusicCache()

    private fun definitionsDirectory(kind: BlockTypeKind) = File(rootDirectory, "$CREATOR_DIRECTORY/${definitionsFolder(kind)}")

    private fun definitionFiles(kind: BlockTypeKind) = definitionsDirectory(kind).walkTopDown().filter { it.isFile && it.extension == "json" }.toList()

    private fun definitionFilesNamed(kind: BlockTypeKind, name: String): Set<File> = if (isIndexed) {
        filesByName.getValue(kind)[name].orEmpty()
    } else {
        definitionFiles(kind).filterTo(HashSet()) { it.nameWithoutExtension == name }
    }

    /**
     * Deletes the readable definition files of [name] and [kind] other than [except], keeping the index in step.
     */
    private fun deleteDefinitionFiles(kind: BlockTypeKind, name: String, except: File? = null) {
        val deleted = definitionFilesNamed(kind, name).filter { it != except && it !in unreadableFiles }.onEach { file ->
            file.delete()
            ownWrites.record(file)
        }
        if (isIndexed && deleted.isNotEmpty()) {
            val index = filesByName.getValue(kind)
            index[name]?.let { files ->
                files.removeAll { it in deleted && !it.exists() }
                if (files.isEmpty()) index.remove(name)
            }
        }
    }

    private fun folderOf(kind: BlockTypeKind, file: File) = file.parentFile.relativeTo(definitionsDirectory(kind)).invariantSeparatorsPath

    private fun generatedFile(name: String) = File(generatedDirectory, "$name.kt")

    private fun reasonOf(exception: Exception) = exception.message?.lineSequence()?.firstOrNull { it.isNotBlank() }?.trim() ?: exception::class.simpleName.orEmpty()

    public companion object {
        public const val SETTINGS_FILE: String = "$CREATOR_DIRECTORY/project.json"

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
