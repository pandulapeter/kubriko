/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.myBlocks

import com.pandulapeter.kubrikoCreator.actors.CustomBlockNaming
import com.pandulapeter.kubrikoCreator.actors.EventDefinition
import com.pandulapeter.kubrikoCreator.actors.store.DefinitionJson
import com.pandulapeter.kubrikoCreator.foundation.settingsDirectory
import com.pandulapeter.kubrikoCreator.foundation.writeTextAtomically
import com.pandulapeter.kubrikoCreator.project.ProjectFormat
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import java.io.File
import java.io.IOException
import java.nio.channels.FileChannel
import java.nio.channels.OverlappingFileLockException
import java.nio.file.StandardOpenOption

/**
 * The user's own Blocks, which every project can copy: a file each in [folder], named after it, so that two Kubriko Creators
 * adding different ones never meet. What changes them says what it expects there, checked and written while no other Kubriko
 * Creator writes any. A file that can't be read is left as it is.
 *
 * @param formatVersion The project format this Kubriko Creator reads, which the Blocks in the files are in.
 */
public class MyBlocksLibrary(
    private val folder: File,
    private val formatVersion: Int = ProjectFormat.CURRENT_VERSION,
    private val lockTimeoutInMilliseconds: Long = LOCK_TIMEOUT_IN_MILLISECONDS,
) {
    private val _state = MutableStateFlow(MyBlocks())

    /**
     * The Blocks as last read, by [refresh] or a change; none before.
     */
    public val state: StateFlow<MyBlocks> = _state.asStateFlow()

    /**
     * Reads the files again, since another Kubriko Creator may have changed them. Blocks.
     */
    public fun refresh(): MyBlocks = synchronized(this) { read().also { _state.value = it } }

    /**
     * Makes [change], or none of it. Blocks, a few seconds at most while another Kubriko Creator writes.
     */
    public fun apply(change: Change): Outcome = synchronized(this) {
        val lock = try {
            folder.mkdirs()
            lock() ?: return Outcome.Busy
        } catch (exception: IOException) {
            return Outcome.NotWritten(folder.path, exception.message ?: exception.toString())
        }
        lock.use {
            val current = refresh()
            val names = change.put.map { it.name } + change.remove
            current.unreadable.firstOrNull { file -> names.any { it.equals(file.name, ignoreCase = true) } }?.let { return Outcome.Unreadable(it) }
            names.firstOrNull { current[it]?.version != change.expected[it] }?.let { return Outcome.ChangedMeanwhile(it) }
            change.put.firstOrNull { added -> current.blocks.any { it.name != added.name && it.name.equals(added.name, ignoreCase = true) } }?.let { return Outcome.ChangedMeanwhile(it.name) }
            val written = ArrayList<String>()
            try {
                change.put.forEach { block ->
                    written += block.name
                    write(block)
                }
                change.remove.forEach { name ->
                    written += name
                    delete(name)
                }
            } catch (exception: IOException) {
                val failed = written.last()
                written.forEach { name -> putBack(name, current[name], exception) }
                refresh()
                return Outcome.NotWritten(fileOf(failed).path, exception.message ?: exception.toString())
            }
            refresh()
            Outcome.Made(Change(put = names.mapNotNull(current::get), remove = names.filterTo(LinkedHashSet()) { current[it] == null }, expected = change.put.associate { it.name to it.version }))
        }
    }

    private fun putBack(name: String, previous: MyBlock?, cause: IOException) = try {
        if (previous == null) delete(name) else write(previous)
    } catch (exception: IOException) {
        cause.addSuppressed(exception)
    }

    private fun write(block: MyBlock) = fileOf(block.name).writeTextAtomically(DefinitionJson.encode(FileContent.serializer(), FileContent(formatVersion, block.definition)))

    private fun delete(name: String) {
        val file = fileOf(name)
        if (!file.delete() && file.exists()) throw IOException("${file.path} couldn't be deleted.")
    }

    private fun fileOf(name: String) = File(folder, "$name.$EXTENSION")

    private fun read(): MyBlocks {
        val blocks = ArrayList<MyBlock>()
        val unreadable = ArrayList<MyBlocks.Unreadable>()
        folder.listFiles { file -> file.isFile && file.extension == EXTENSION }.orEmpty().sortedBy { it.name }.forEach { file ->
            val name = file.nameWithoutExtension
            var isNewer = false
            val block = try {
                val text = file.readText()
                isNewer = (json.parseToJsonElement(text).jsonObject[FORMAT_VERSION_KEY]?.jsonPrimitive?.intOrNull ?: formatVersion) > formatVersion
                if (isNewer) null else json.decodeFromString(FileContent.serializer(), text).block.takeIf { it.type.isCustomBlock && !it.kotlinBody && it.name == name && CustomBlockNaming.isValid(name) }
            } catch (_: IOException) {
                null
            } catch (_: SerializationException) {
                null
            } catch (_: IllegalArgumentException) {
                null
            }
            if (block != null) blocks += MyBlock.of(block) else unreadable += MyBlocks.Unreadable(name, file.path, isNewer)
        }
        return MyBlocks(blocks, unreadable)
    }

    /**
     * Keeps every other Kubriko Creator, and another library of this one, from writing until closed, or null when one still
     * does after a while. A file system without locks gives one that keeps nobody out.
     */
    private fun lock(): AutoCloseable? {
        val channel = FileChannel.open(File(folder, LOCK_FILE_NAME).toPath(), StandardOpenOption.CREATE, StandardOpenOption.WRITE)
        val deadline = System.nanoTime() + lockTimeoutInMilliseconds * 1_000_000
        while (true) {
            val lock = try {
                channel.tryLock()
            } catch (_: OverlappingFileLockException) {
                null
            } catch (_: IOException) {
                return channel
            }
            if (lock != null) return channel
            if (System.nanoTime() >= deadline) {
                channel.close()
                return null
            }
            Thread.sleep(LOCK_RETRY_IN_MILLISECONDS)
        }
    }

    /**
     * @param put Blocks to add, or to put in place of those of their names.
     * @param remove The names of Blocks to remove.
     * @param expected The version of each Block changed that the change was made for, those not there left out.
     */
    public data class Change(
        val put: List<MyBlock> = emptyList(),
        val remove: Set<String> = emptySet(),
        val expected: Map<String, String> = emptyMap(),
    )

    public sealed interface Outcome {

        /**
         * @param inverse What puts back what was there.
         */
        public data class Made(val inverse: Change) : Outcome

        /**
         * The Block called [name] isn't the one the change was made for.
         */
        public data class ChangedMeanwhile(val name: String) : Outcome

        /**
         * A file that would be replaced can't be read.
         */
        public data class Unreadable(val file: MyBlocks.Unreadable) : Outcome

        /**
         * Another Kubriko Creator has been writing the library for seconds.
         */
        public data object Busy : Outcome

        /**
         * The file at [path] couldn't be written, so nothing changed.
         */
        public data class NotWritten(val path: String, val reason: String) : Outcome
    }

    @Serializable
    private class FileContent(
        @SerialName(FORMAT_VERSION_KEY) val formatVersion: Int,
        @SerialName("block") val block: EventDefinition,
    )

    public companion object {
        private const val EXTENSION = "json"
        private const val FORMAT_VERSION_KEY = "formatVersion"
        private const val LOCK_FILE_NAME = "library.lock"
        private const val LOCK_TIMEOUT_IN_MILLISECONDS = 3_000L
        private const val LOCK_RETRY_IN_MILLISECONDS = 20L

        /**
         * Refuses what this Kubriko Creator doesn't know, unlike a project's files: writing such a Block again, or a copy of it,
         * would lose it silently.
         */
        private val json = Json

        /**
         * The library of this computer's user, in Kubriko Creator's settings folder.
         */
        public fun default(): MyBlocksLibrary = MyBlocksLibrary(File(settingsDirectory(), "blocks"))
    }
}
