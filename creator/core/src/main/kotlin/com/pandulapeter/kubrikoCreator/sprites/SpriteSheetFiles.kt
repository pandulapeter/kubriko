/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.sprites

import com.pandulapeter.kubrikoCreator.project.FileStamp
import java.io.File

/**
 * Reads the sheets kept in the sprites' files ([SpriteFolderStore]), since the code is regenerated from them after every
 * batch of changes. A file is read again only when its length or time changed, or when it last changed within
 * [RECENT_IN_MILLISECONDS] of being read: two quick writes of a sheet differing in one digit can leave both the same, so
 * the text of such a file is compared instead. Calls block, and are safe from any thread.
 *
 * @param now The current time, in the files' milliseconds.
 */
public class SpriteSheetFiles internal constructor(
    private val now: () -> Long,
) {
    public constructor() : this(System::currentTimeMillis)

    private val known = HashMap<File, Known>()

    /**
     * What a file held when it was last read, and whether its [stamp] alone tells a later change apart.
     */
    private class Known(val stamp: FileStamp, val isSettled: Boolean, val text: String?, val sheet: SpriteSheet?)

    /**
     * How each sprite of the project at [rootDirectory] is cut into frames, by its name, as [SpriteFolderStore.State.sheets]
     * says.
     */
    public fun read(rootDirectory: File): Map<String, SpriteSheet> = sheetsOf(SpriteFolderStore.filesByNameIn(rootDirectory))

    /**
     * The sheets of [filesByName] (each sprite's files, by its name, the one counting first), leaving out the ones that
     * can't be read or played.
     */
    @Synchronized
    internal fun sheetsOf(filesByName: Map<String, List<File>>): Map<String, SpriteSheet> {
        val firsts = filesByName.mapValues { (_, files) -> files.first() }
        known.keys.retainAll(firsts.values.toSet())
        return firsts.mapNotNull { (name, file) -> sheetOf(file)?.let { name to it } }.toMap()
    }

    private fun sheetOf(file: File): SpriteSheet? {
        val stamp = FileStamp.of(file)
        val previous = known[file]
        if (previous != null && previous.isSettled && previous.stamp == stamp) return previous.sheet
        val text = SpriteFolderStore.textOf(file)
        val sheet = if (previous != null && previous.text == text) previous.sheet else SpriteFolderStore.sheetOf(text)
        known[file] = Known(stamp, isSettled = now() - stamp.lastModified > RECENT_IN_MILLISECONDS, text, sheet)
        return sheet
    }

    private companion object {
        /**
         * How long after a write its file may be written again without its time changing, on the coarsest file systems.
         */
        const val RECENT_IN_MILLISECONDS = 3_000L
    }
}
