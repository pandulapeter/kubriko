/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.sceneRuntime

import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.toComposeImageBitmap
import com.pandulapeter.kubriko.sceneEditor.Editable
import com.pandulapeter.kubriko.sceneEditor.EditableMetadata
import com.pandulapeter.kubriko.serialization.SerializationManager
import com.pandulapeter.kubrikoCreator.project.FileStamp
import com.pandulapeter.kubrikoCreator.scenes.SceneActorEntry
import com.pandulapeter.kubrikoCreator.scenes.SceneDocument
import org.jetbrains.skia.Image
import java.io.File

/**
 * Creates the Actors of a [SceneView] from the Scene's entries: of the project's own classes, or [PreviewActor]s of the
 * types whose classes aren't compiled yet.
 */
internal class SceneActorCreation(private val serializationManager: SerializationManager<EditableMetadata<*>, Editable<*>>) {
    /**
     * The previews' sprites as last read, each read again once its file changes.
     */
    private val previewSprites = HashMap<File, PreviewSprite>()

    /**
     * The Actor of [entry], drawn from its type's look if it is among [previews], or null if it can't be created.
     */
    fun create(entry: SceneActorEntry, previews: Map<String, ActorTypeLook>, spriteStamps: Map<File, FileStamp>): Editable<*>? = previews[entry.typeId]?.let { look ->
        PreviewActor(entry.state, look, look.spriteFile?.let { file -> previewSpriteOf(file, spriteStamps[file]) })
    } ?: try {
        serializationManager.deserializeActors(SceneDocument.format(listOf(entry))).firstOrNull()
    } catch (_: Exception) {
        null
    } catch (_: LinkageError) {
        // Classes compiled from older sources than the ones they use; Reload compiles them all again.
        null
    }

    private fun previewSpriteOf(file: File, stamp: FileStamp?) = synchronized(previewSprites) {
        previewSprites[file]?.takeIf { it.stamp == stamp } ?: PreviewSprite(stamp, readSprite(file)).also { previewSprites[file] = it }
    }.image

    private fun readSprite(file: File) = try {
        Image.makeFromEncoded(file.readBytes()).toComposeImageBitmap()
    } catch (_: Exception) {
        null
    } catch (_: LinkageError) {
        null
    }

    /**
     * A preview's sprite as it was read from the file that had [stamp], null if it couldn't be read.
     */
    private class PreviewSprite(val stamp: FileStamp?, val image: ImageBitmap?)
}

/**
 * The IDs of [entries] whose Actors, at the same indices of [actors], couldn't be created.
 */
internal fun uncreatedIdsOf(entries: List<SceneActorEntry>, actors: List<Any?>) = entries.indices.filter { actors.getOrNull(it) == null }.mapTo(HashSet()) { entries[it].id }
