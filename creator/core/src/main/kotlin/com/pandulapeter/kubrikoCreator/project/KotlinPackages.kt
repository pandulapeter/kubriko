/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.project

import com.pandulapeter.kubrikoCreator.actors.KotlinScanner
import com.pandulapeter.kubrikoCreator.actors.KotlinText
import java.io.File
import java.io.IOException
import java.io.Reader

/**
 * The packages of the project's Kotlin files, for the resource tree.
 */
public object KotlinPackages {
    private const val HEADER_LENGTH = 4096

    /**
     * The package [file] declares, reading only as much of it as says so (empty when it declares none), or, when it can't be
     * read, the package its folders below the source set's `kotlin` folder stand for ([relativePath] being its path in the
     * project).
     */
    public fun of(file: File, relativePath: String): String = try {
        file.bufferedReader().use { declaredPackage(it) }
    } catch (_: IOException) {
        packageOfFolders(relativePath)
    }

    private fun declaredPackage(reader: Reader): String {
        val text = StringBuilder()
        val buffer = CharArray(HEADER_LENGTH)
        while (true) {
            // Twice as much each time, so that a long header isn't gone through once for each of its parts.
            val wantedLength = maxOf(HEADER_LENGTH, text.length * 2)
            var isWhole = false
            while (text.length < wantedLength && !isWhole) {
                val count = reader.read(buffer)
                if (count < 0) isWhole = true else text.appendRange(buffer, 0, count)
            }
            if (isWhole) return declaredPackage(text.toString())
            val scanner = KotlinScanner(text.substring(0, text.lastIndexOf('\n') + 1))
            // A comment that hasn't ended so far may end further on.
            if (!scanner.isUnfinished) packageIn(KotlinText.codeOf(scanner))?.let { return it }
        }
    }

    /**
     * The package the Kotlin file holding [text] declares, or empty when it declares none.
     */
    internal fun declaredPackage(text: String): String = packageIn(KotlinText.codeOf(text)).orEmpty()

    /**
     * The package a Kotlin file declares, whose [code] has its comments and strings blanked out: what follows `package` on the
     * first line that is neither blank nor a file annotation, empty when that line is something else, or null when there is
     * none. A byte order mark is skipped.
     */
    internal fun packageIn(code: String): String? {
        var annotationDepth = 0
        for (rawLine in code.removePrefix("\uFEFF").lineSequence()) {
            val line = rawLine.trim()
            when {
                line.isEmpty() || line.startsWith("#!") -> Unit
                line.startsWith("@file:") || (annotationDepth > 0 && !line.isPackageLine) -> annotationDepth += line.count { it in "([" } - line.count { it in ")]" }
                line.isPackageLine -> return line.removePrefix("package").substringBefore(';').trim().replace("`", "")
                else -> return ""
            }
        }
        return null
    }

    private val String.isPackageLine get() = startsWith("package ") || startsWith("package\t")

    /**
     * The package the folders of a file at [relativePath] stand for, below the `kotlin` folder of its source set
     * (`src/commonMain/kotlin/game/ui/Menu.kt` is in `game.ui`), or empty outside one.
     */
    internal fun packageOfFolders(relativePath: String): String {
        val segments = relativePath.split('/')
        val source = segments.indexOf("src")
        val kotlinFolder = if (source < 0) -1 else segments.subList(source, segments.size).indexOf("kotlin").let { if (it < 0) -1 else source + it }
        return if (kotlinFolder < 0) "" else segments.subList(kotlinFolder + 1, segments.size - 1).joinToString(".")
    }
}
