/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.actors

import com.pandulapeter.kubrikoCreator.actors.codegen.KotlinBodies
import com.pandulapeter.kubrikoCreator.actors.codegen.ManagerComposables
import com.pandulapeter.kubrikoCreator.actors.store.BlockTypeStore
import com.pandulapeter.kubrikoCreator.foundation.EditorMutation
import com.pandulapeter.kubrikoCreator.project.OwnWrites
import com.pandulapeter.kubrikoCreator.sprites.SpriteFolderStore
import java.awt.image.BufferedImage
import java.io.ByteArrayInputStream
import java.io.File
import javax.imageio.ImageIO
import javax.sound.sampled.AudioFileFormat
import javax.sound.sampled.AudioFormat
import javax.sound.sampled.AudioInputStream
import javax.sound.sampled.AudioSystem

/**
 * The project of [EveryBlockTypes]: its Block types, and the files beside them its generated code needs to build (the
 * sprite, the font, the Hud's Composable, the Kotlin body of `shout`, and [EveryKotlinWord]).
 */
@OptIn(EditorMutation::class)
object EveryBlockProject {
    const val PACKAGE_NAME = "com.example.integration"

    /**
     * Creates the project in [directory], which holds no project yet, and generates its code.
     */
    fun create(directory: File): BlockTypeStore {
        val store = FixtureProjectWriter.openProject(directory, PACKAGE_NAME)
        writeHandWrittenFiles(directory, store.codeLocation)
        save(directory, store)
        FixtureProjectWriter.generate(store)
        return store
    }

    /**
     * Writes the files the generated code needs beside it into the project in [directory], whose code is in [code].
     */
    fun writeHandWrittenFiles(directory: File, code: GeneratedCodeLocation) {
        File(directory, "$RESOURCES/drawable/every-block.png").apply { parentFile.mkdirs() }.let { image ->
            ImageIO.write(BufferedImage(32, 16, BufferedImage.TYPE_INT_ARGB), "png", image)
        }
        // Only built, never drawn, so the font file needs only to be one by its name and signature.
        File(directory, "$RESOURCES/${EveryBlockTypes.FONT_FILE}").apply { parentFile.mkdirs() }.writeBytes(byteArrayOf(0, 1, 0, 0))
        val composable = EveryBlockTypes.COMPOSABLE.substringAfterLast('.')
        File(directory, ManagerComposables.pathOf(code, composable)).apply { parentFile.mkdirs() }.writeText(ManagerComposables.textOf(code, HUD, composable))
        val shout = EveryBlockTypes.kotlinBodyEvents.first()
        val shoutName = checkNotNull(shout.name)
        File(directory, KotlinBodies.pathOf(code, HUD, shoutName)).apply { parentFile.mkdirs() }
            .writeText(KotlinBodies.textOf(code, HUD, shoutName, shout.parameters, shout.result, shout.description))
        File(directory, EveryKotlinWord.PATH).apply { parentFile.mkdirs() }.writeText(EveryKotlinWord.text)
        SOUNDS.forEach { path -> writeSilence(File(directory, "$RESOURCES/$path")) }
        // Only loaded, never decoded, since nothing plays without a viewport, so music needs only to be a file of its name.
        MUSIC.forEach { path -> File(directory, "$RESOURCES/$path").apply { parentFile.mkdirs() }.writeBytes(byteArrayOf(0)) }
    }

    private fun writeSilence(file: File) {
        file.parentFile.mkdirs()
        val format = AudioFormat(SAMPLE_RATE, 16, 1, true, false)
        val samples = ByteArray(SAMPLE_RATE.toInt() / 10 * 2)
        AudioInputStream(ByteArrayInputStream(samples), format, samples.size / 2L).use { stream ->
            AudioSystem.write(stream, AudioFileFormat.Type.WAVE, file)
        }
    }

    /**
     * Saves the sprite sheets, the Actor and Manager types, the shared custom Blocks, and the custom Events into the project
     * in [directory], whose [store] is given.
     */
    fun save(directory: File, store: BlockTypeStore) {
        val sprites = SpriteFolderStore(directory, OwnWrites())
        EveryBlockTypes.spriteSheets.forEach { (name, sheet) -> sprites.setSheet(name, sheet) }
        EveryBlockTypes.all.forEach(store::save)
        EveryBlockTypes.projectBlocks.forEach { store.saveDefinition(DefinitionKinds.PROJECT_BLOCKS, it) }
        EveryBlockTypes.customEvents.forEach { store.saveDefinition(DefinitionKinds.CUSTOM_EVENTS, it) }
        EveryBlockTypes.cast.forEach { store.saveDefinition(DefinitionKinds.CAST, it) }
        EveryBlockTypes.conversations.forEach { store.saveDefinition(DefinitionKinds.CONVERSATIONS, it) }
    }

    private const val HUD = "Hud"
    private const val RESOURCES = "src/commonMain/composeResources"
    private const val SAMPLE_RATE = 44_100f

    /**
     * The sounds and the music the Blocks and Properties of [EveryBlockTypes] name.
     */
    private val SOUNDS = listOf("files/sounds/hit.wav", "files/sounds/say \$hi.wav")
    private val MUSIC = listOf("files/music/theme.mp3", "files/music/win.mp3")
}
