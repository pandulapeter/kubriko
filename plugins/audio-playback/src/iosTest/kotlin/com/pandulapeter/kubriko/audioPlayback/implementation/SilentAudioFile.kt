/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubriko.audioPlayback.implementation

import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.addressOf
import kotlinx.cinterop.convert
import kotlinx.cinterop.usePinned
import platform.Foundation.NSTemporaryDirectory
import platform.Foundation.NSURL
import platform.posix.fclose
import platform.posix.fopen
import platform.posix.fwrite

private const val SAMPLE_RATE = 8_000

/** Writes a silent WAV file and returns its URI. */
@OptIn(ExperimentalForeignApi::class)
internal fun silentAudioFile(durationInMilliseconds: Int): String {
    val dataSize = SAMPLE_RATE * durationInMilliseconds / 1_000 * 2
    val bytes = ArrayList<Byte>(44 + dataSize)
    fun write(text: String) = text.forEach { bytes.add(it.code.toByte()) }
    fun write(value: Int, size: Int) = repeat(size) { bytes.add((value shr (8 * it)).toByte()) }
    write("RIFF")
    write(36 + dataSize, size = 4)
    write("WAVEfmt ")
    write(16, size = 4)
    write(1, size = 2)
    write(1, size = 2)
    write(SAMPLE_RATE, size = 4)
    write(SAMPLE_RATE * 2, size = 4)
    write(2, size = 2)
    write(16, size = 2)
    write("data")
    write(dataSize, size = 4)
    repeat(dataSize) { bytes.add(0) }
    val path = NSTemporaryDirectory() + "silence-$durationInMilliseconds.wav"
    val file = fopen(path, "wb")
    bytes.toByteArray().usePinned { fwrite(it.addressOf(0), 1.convert(), bytes.size.convert(), file) }
    fclose(file)
    return NSURL.fileURLWithPath(path).absoluteString!!
}
