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

import com.pandulapeter.kubrikoCreator.actors.KotlinParent
import com.pandulapeter.kubrikoCreator.actors.KotlinWord
import com.pandulapeter.kubrikoCreator.actors.KotlinWordHistory
import com.pandulapeter.kubrikoCreator.actors.codegen.CastCode
import com.pandulapeter.kubrikoCreator.actors.codegen.ConversationsCode
import com.pandulapeter.kubrikoCreator.actors.codegen.KotlinEventCode
import com.pandulapeter.kubrikoCreator.actors.codegen.NavigationCode
import com.pandulapeter.kubrikoCreator.actors.codegen.SavingCode
import com.pandulapeter.kubrikoCreator.project.FileStamp
import com.pandulapeter.kubrikoCreator.project.LocalProjectStore
import com.pandulapeter.kubrikoCreator.project.ProjectTree
import com.pandulapeter.kubrikoCreator.project.withUnixLineBreaks
import java.io.File
import java.io.IOException

/**
 * The words of a project ([KotlinWordReader]) in [sourceDirectory], the folder its generated code can call functions of,
 * reading again only the files that changed since they were last read. Its generated classes are in
 * [generatedPackage].
 */
internal class KotlinWordFiles(private val rootDirectory: File, private val sourceDirectory: File, private val generatedPackage: String) {
    private val knownFiles = HashMap<File, KnownFile>()
    private val historyStore = LocalProjectStore(rootDirectory, "words.json", KotlinWordHistory.serializer())
    private var history: KotlinWordHistory? = null

    /**
     * The words, sorted by name; those of a file that can't be read now are the ones last read from it. Of several functions of
     * one name, which a call couldn't tell apart, only the first is one.
     */
    @Synchronized
    fun read(): ProjectKotlin = projectOf(readFiles(), isRemembered = true)

    /**
     * The words there would be if the file at [path], from the project's root, held [text], none of which is remembered.
     */
    @Synchronized
    fun wordsWith(path: String, text: String): List<KotlinWord> {
        val changed = KnownFile(stamp = null, KotlinSource(text), path)
        val known = readFiles()
        val files = if (known.any { it.path == path }) known.map { if (it.path == path) changed else it } else known + changed
        return projectOf(files, isRemembered = false).words
    }

    private fun readFiles(): List<KnownFile> {
        val files = ProjectTree.walkWithinSources(sourceDirectory).filter { it.isFile && it.extension == "kt" }.toSet()
        knownFiles.keys.retainAll(files)
        files.forEach { file ->
            val stamp = FileStamp.of(file)
            if (knownFiles[file]?.stamp != stamp) {
                try {
                    knownFiles[file] = KnownFile(stamp, KotlinSource(file.readText().withUnixLineBreaks()), file.relativeTo(rootDirectory).invariantSeparatorsPath)
                } catch (_: IOException) {
                    // What was last read from it stays.
                }
            }
        }
        return files.sorted().mapNotNull(knownFiles::get)
    }

    /**
     * @param isRemembered Whether the words are what the next ones are compared with, to follow those renamed.
     */
    private fun projectOf(known: List<KnownFile>, isRemembered: Boolean): ProjectKotlin {
        val surroundings = KotlinSurroundings(known.flatMap { it.enums }, generatedPackage, known.flatMapTo(HashSet()) { it.classNames })
        val classes = known.flatMap { it.classes }.filterNot { it.qualifiedName.startsWith("$generatedPackage.") }.associateBy { it.qualifiedName }
        val parents = classes.values.mapNotNull { it.parentIn(classes) ?: KotlinManagerClass.parentOf(it, classes) }.sortedBy { it.qualifiedName }
        val creations = known.map { it.creations }.filterNot { it.packageName == generatedPackage }
        val words = known.flatMap { it.wordsWith(surroundings) }.mapNotNull { word ->
            val owner = word.owner ?: return@mapNotNull word
            if (classes[owner]?.isManager == true) return@mapNotNull if (word.isEvent || word.isProtected) null else word.copy(isInManager = true)
            val parameters = classes[owner]?.members.orEmpty().firstOrNull { it.isFunction && it.name == word.functionName }?.parameters.orEmpty()
            val callable = parents.filter { parent ->
                if (word.isEvent) return@filter owner in parent.types && parent.leavesOpen(word, classes)
                owner in parent.types && parent.types.takeWhile { it != owner }.none { classes[it]?.renamesParametersOf(word.functionName, parameters) == true }
            }
            callable.mapTo(HashSet()) { it.qualifiedName }.ifEmpty { null }?.let { word.copy(parents = it) }
        }
        val distinctWords = words.sortedBy { it.isEvent }.distinctBy { it.qualifiedName }.withOneEventEach(parents).sortedBy { it.qualifiedName }
        return ProjectKotlin(
            words = distinctWords,
            history = if (isRemembered) historyWith(distinctWords) else KotlinWordHistory(),
            parents = parents,
            managers = words.filter { it.isInManager }.mapNotNull { it.owner }.distinct().filterNot { manager -> creations.any { it.creates(manager) } && creations.none { it.hidesCreationOf(manager) } }.sorted(),
            createdPluginManagers = creations.flatMapTo(HashSet()) { it.pluginManagers },
            typeIds = known.filterNot { it.creations.packageName == generatedPackage }.flatMap { it.typeIds }.distinct().sorted(),
            usesNavigation = known.any { it.usesNavigation && it.creations.packageName != generatedPackage },
            usesCast = known.any { it.usesCast && it.creations.packageName != generatedPackage },
            usesConversations = known.any { it.usesConversations && it.creations.packageName != generatedPackage },
            usesSaving = known.any { it.usesSaving && it.creations.packageName != generatedPackage },
        )
    }

    private fun historyWith(words: List<KotlinWord>): KotlinWordHistory {
        val before = history ?: historyStore.read() ?: KotlinWordHistory()
        val now = before.after(words)
        if (now != before) historyStore.write(now)
        history = now
        return now
    }

    /**
     * [this] with at most one Event for the functions of one name in each of [parents], which is the nearest declaration's, and
     * none for those Blocks call, which would run themselves again in their own Event.
     */
    private fun List<KotlinWord>.withOneEventEach(parents: List<KotlinParent>): List<KotlinWord> {
        val members = filter { it.owner != null }.groupBy { it.functionName }
        return mapNotNull { word ->
            if (!word.isEvent) return@mapNotNull word
            val others = members.getValue(word.functionName) - word
            val receiving = parents.filter { parent ->
                parent.qualifiedName in word.parents &&
                    others.none { parent.qualifiedName in it.parents && (!it.isEvent || parent.types.indexOf(it.owner) < parent.types.indexOf(word.owner)) }
            }
            receiving.mapTo(HashSet()) { it.qualifiedName }.ifEmpty { null }?.let { word.copy(parents = it) }
        }
    }

    /**
     * Whether the classes extending [this] one can override the function of [event], and have room for the one its Blocks run in.
     */
    private fun KotlinParent.leavesOpen(event: KotlinWord, classes: Map<String, KotlinClass>): Boolean {
        val declaring = types.mapNotNull(classes::get)
        val generatedNames = setOf(KotlinEventCode.handlerName(event.functionName), KotlinEventCode.IN_GAME_FIELD)
        if (event.functionName in overrides || declaring.any { type -> type.members.any { it.name in generatedNames } }) return false
        // A Property of the type and what its Event is given would be one name in its Blocks.
        if (properties.any { property -> event.asCustomEvent.parameters.any { it.name == property.name } }) return false
        return declaring.firstNotNullOfOrNull { type -> type.isOpen(event.functionName, event.parameters.map { it.kotlinType.substringAfterLast('.') }) } == true
    }

    /**
     * What a file said when its [stamp] was taken, whose [source] is kept only if it declares words, since the types their
     * parameters take are in any file.
     */
    private class KnownFile(val stamp: FileStamp?, source: KotlinSource, val path: String) {
        val enums = KotlinEnum.allIn(source)
        val creations = KotlinCreations(source, enums)
        val classes = KotlinClass.allIn(source, path)
        val classNames = KotlinSurroundings.classNamesIn(source)
        val typeIds = typeId.findAll(if (METADATA in source.text) source.codeWithStrings else "").mapTo(LinkedHashSet()) { it.groupValues[1] }
        val usesNavigation = NavigationCode.NAME in source.text
        val usesCast = CastCode.NAME in source.text
        val usesSaving = SavingCode.NAME in source.text
        val usesConversations = ConversationsCode.NAME in source.text || ConversationsCode.PLAYER in source.text
        private val source = source.takeIf { KotlinWordReader.mayHaveWords(it.text) }
        private var words: Pair<KotlinSurroundings, List<KotlinWord>>? = null

        fun wordsWith(surroundings: KotlinSurroundings): List<KotlinWord> {
            val source = source ?: return emptyList()
            words?.takeIf { it.first == surroundings }?.let { return it.second }
            return KotlinWordReader.read(source, path, surroundings).also { words = surroundings to it }
        }
    }

    private companion object {
        const val METADATA = "EditableMetadata"

        /**
         * The type ID an Actor type is registered with for Scenes, written first, as it usually is.
         */
        val typeId = Regex("\\b$METADATA(?:\\s*\\.\\s*create)?\\s*(?:<[^()\"]*>)?\\s*\\(\\s*(?:typeId\\s*=\\s*)?\"(\\w+)\"")
    }
}
