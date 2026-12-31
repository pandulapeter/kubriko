/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.context

import com.pandulapeter.kubrikoCreator.actors.silentSound
import com.pandulapeter.kubrikoCreator.commands.commandContext
import kotlinx.coroutines.test.runTest
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals

class SoundChecksTest {

    @Test
    fun aSoundPutIntoTheProjectOutsideKubrikoCreatorIsFoundUntilItIsSavedOverWithOneAndroidPlays() = runTest {
        val context = commandContext()
        fun write(path: String, sound: ByteArray) = File(context.project.rootDirectory, "src/commonMain/composeResources/files/$path").apply { parentFile.mkdirs() }.writeBytes(sound)
        suspend fun findings() = context.healthFindings().filter { it.subject is RelationSubject.Resource }
        write("sounds/fine.wav", silentSound(frameCount = 48_000))
        write("sounds/broken.wav", ByteArray(3))
        write("sounds/sharp.wav", silentSound(sampleRate = 96_000))
        write("sounds/long.wav", silentSound(frameCount = 8 * 48_000))
        val long = HealthFinding(HealthFinding.Kind.SOUND_TOO_LONG, RelationSubject.Resource("files/sounds/long.wav"), detail = "8.0", usage = "5.4")
        assertEquals(listOf(long, HealthFinding(HealthFinding.Kind.SOUND_SAMPLE_RATE, RelationSubject.Resource("files/sounds/sharp.wav"), detail = "96000")), findings())
        write("sounds/sharp.wav", silentSound())
        assertEquals(listOf(long), findings())
    }

    @Test
    fun musicTheDesktopDoesNotPlayIsFound() = runTest {
        val context = commandContext()
        val folder = File(context.project.rootDirectory, "src/commonMain/composeResources/files/music").apply { mkdirs() }
        for (name in listOf("boss.OGG", "theme.mp3", "title.ogg")) File(folder, name).writeText(name)
        assertEquals(
            listOf("files/music/boss.OGG", "files/music/title.ogg").map { HealthFinding(HealthFinding.Kind.MUSIC_FORMAT, RelationSubject.Resource(it)) },
            context.healthFindings().filter { it.subject is RelationSubject.Resource },
        )
    }

    @Test
    fun musicOnlyOtherPlatformsGetIsNotFound() = runTest {
        val context = commandContext()
        listOf("androidMain/composeResources/files/theme.ogg", "webMain/composeResources/files/music/theme.ogg", "desktopMain/composeResources/files/music/boss.ogg", "androidMain/composeResources/files/music/boss.ogg")
            .forEach { File(context.project.rootDirectory, "src/$it").apply { parentFile.mkdirs() }.writeText(it) }
        assertEquals(
            listOf(HealthFinding(HealthFinding.Kind.MUSIC_FORMAT, RelationSubject.Resource("files/music/boss.ogg"))),
            context.healthFindings().filter { it.subject is RelationSubject.Resource },
        )
    }
}
