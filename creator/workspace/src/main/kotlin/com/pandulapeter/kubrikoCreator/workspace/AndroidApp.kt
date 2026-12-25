/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.workspace

import com.pandulapeter.kubrikoCreator.gradle.EntryPoint
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import java.io.File

/**
 * The debug app a build of an Android entry point made, as the Android Gradle plugin describes it next to the APK, so
 * the application ID is the one the build used, however the build file sets it.
 */
internal data class AndroidApp(
    val file: File,
    val applicationId: String,
) {
    companion object {
        /**
         * The folder the builds of [entryPoint]'s module put its apps in, one of a variant each.
         */
        fun outputDirectoryOf(entryPoint: EntryPoint): File = File(entryPoint.directory, listOf("build", "outputs", "apk").joinToString(File.separator))

        /**
         * The app the debug build of [entryPoint] left, or null if there is none, or its description can't be read. Its folder is
         * told by the variant it describes, since the task's name doesn't tell where a flavor's name ends and a build type's starts.
         * Blocks.
         */
        fun builtBy(entryPoint: EntryPoint): AndroidApp? = outputDirectoryOf(entryPoint).walkTopDown().maxDepth(VARIANT_DEPTH)
            .filter { it.name == METADATA_FILE && variantIn(it).equals(entryPoint.variant.orEmpty() + "Debug", ignoreCase = true) }
            .firstNotNullOfOrNull { builtIn(it.parentFile) }

        private fun variantIn(metadata: File): String? = try {
            ((Json.parseToJsonElement(metadata.readText()) as? JsonObject)?.get("variantName") as? JsonPrimitive)?.content
        } catch (_: Exception) {
            null
        }

        /**
         * How deep the description of an app is in the output folder at most: in its flavor's folder and its build type's.
         */
        private const val VARIANT_DEPTH = 3

        /**
         * The path of the task that builds the debug app of [entryPoint].
         */
        fun buildTaskPathOf(entryPoint: EntryPoint): String =
            entryPoint.taskPathOf("assemble${entryPoint.variant.orEmpty().replaceFirstChar(Char::uppercaseChar)}Debug")

        private const val METADATA_FILE = "output-metadata.json"

        /**
         * The app the build left in [directory], or null if there is none, or its description can't be read. Blocks.
         */
        fun builtIn(directory: File): AndroidApp? = try {
            val metadata = Json.parseToJsonElement(File(directory, METADATA_FILE).readText()) as? JsonObject
            val applicationId = (metadata?.get("applicationId") as? JsonPrimitive)?.content
            val outputFile = ((metadata?.get("elements") as? JsonArray)?.firstOrNull() as? JsonObject)?.get("outputFile") as? JsonPrimitive
            val file = outputFile?.content?.let { File(directory, it) }
            if (applicationId != null && file != null && file.isFile) AndroidApp(file, applicationId) else null
        } catch (_: Exception) {
            null
        }
    }
}
