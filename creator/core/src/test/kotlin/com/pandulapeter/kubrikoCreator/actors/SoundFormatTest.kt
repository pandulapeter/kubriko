/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.actors

import com.pandulapeter.kubrikoCreator.testing.testDirectory
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class SoundFormatTest {

    private fun formatOf(bytes: ByteArray) = SoundFormat.of(File(testDirectory(), "hit.wav").apply { writeBytes(bytes) })

    @Test
    fun theFormatIsTheOneTheFileWasWrittenWith() {
        assertEquals(SoundFormat(8_000, 1, 7), formatOf(silentSound(sampleRate = 8_000, channelCount = 1, frameCount = 7)))
        assertEquals(SoundFormat(192_000, 2, 10), formatOf(silentSound(sampleRate = 192_000, bitsPerSample = 24)))
    }

    @Test
    fun theFormatIsFoundAfterAChunkOfAnOddSize() {
        val file = silentSound(sampleRate = 96_000)
        val list = "LIST".toByteArray() + byteArrayOf(3, 0, 0, 0) + "abc\u0000".toByteArray()
        assertEquals(SoundFormat(96_000, 2, 10), formatOf(file.copyOf(12) + list + file.drop(12)))
    }

    @Test
    fun aFileCutShortOrWithAnEndlessChunkHasNoFormat() {
        val file = silentSound()
        for (size in 0 until 34) assertNull(formatOf(file.copyOf(size)), "$size bytes")
        assertNull(formatOf(file.copyOf(12) + "LIST".toByteArray() + byteArrayOf(-1, -1, -1, -1) + file.drop(12)))
        assertNull(SoundFormat.of(File(testDirectory(), "gone.wav")))
    }

    @Test
    fun aSoundWithoutAKnownSizeIsAsLongAsItsFile() {
        val file = silentSound(frameCount = 25)
        for (size in listOf(-1, 0)) {
            file.fill(size.toByte(), fromIndex = 40, toIndex = 44)
            assertEquals(25, formatOf(file)?.frameCount, "$size")
        }
        assertEquals(0, formatOf(silentSound(frameCount = 0))?.frameCount)
    }

    @Test
    fun theLengthOfASoundCompressedInBlocksIsNotJudged() {
        val file = silentSound(sampleRate = 44_100, channelCount = 1, frameCount = 1_000)
        // The tag of IMA ADPCM, blocks of 1024 bytes, and samples of 4 bits.
        listOf(20 to 0x11, 32 to 0, 33 to 4, 34 to 4).forEach { (index, value) -> file[index] = value.toByte() }
        assertEquals(SoundFormat(44_100, 1, 0), formatOf(file))
    }

    @Test
    fun aFileThatIsNoSoundHasNoFormat() {
        val file = silentSound()
        for (index in listOf(0, 8)) assertNull(formatOf(file.copyOf().also { it[index] = 'X'.code.toByte() }))
    }

    @Test
    fun aFileOfEmptyChunksIsNotReadToItsEnd() {
        val file = silentSound()
        assertNull(formatOf(file.copyOf(12) + ByteArray(1024 * 1024) + file.drop(12)))
        assertEquals(10, formatOf(file.copyOf(12) + ByteArray(8 * 10) + file.drop(12))?.frameCount)
    }

    @Test
    fun onlyASampleRateAbove48KhzIsAProblem() {
        assertEquals(emptyList(), SoundFormat(48_000, 2, 10).problems)
        assertEquals(listOf(SoundProblem.SAMPLE_RATE), SoundFormat(48_001, 2, 10).problems)
    }

    @Test
    fun onlyASoundOfMoreThanAMegabyteOnceDecodedIsTooLong() {
        assertEquals(emptyList(), SoundFormat(48_000, 2, 262_144).problems)
        assertEquals(listOf(SoundProblem.LENGTH), SoundFormat(48_000, 2, 262_145).problems)
        assertEquals(emptyList(), SoundFormat(48_000, 1, 524_288).problems)
        assertEquals(listOf(SoundProblem.SAMPLE_RATE, SoundProblem.LENGTH), SoundFormat(96_000, 2, 1_000_000).problems)
    }

    @Test
    fun androidPlaysAMegabyteOfALongSoundAndAllOfAShortOne() {
        assertEquals("5.9", SoundFormat(44_100, 2, 1_000_000).secondsOnAndroidText)
        assertEquals("0.5", SoundFormat(44_100, 2, 22_050).secondsOnAndroidText)
    }

    @Test
    fun aSoundJustTooLongIsToldAsLongerThanWhatAndroidPlaysOfIt() {
        val sound = SoundFormat(48_000, 2, 262_145)
        assertEquals("5.5" to "5.4", sound.secondsText to sound.secondsOnAndroidText)
    }
}
