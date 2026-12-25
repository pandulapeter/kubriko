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
import com.pandulapeter.kubrikoCreator.testing.testDirectory
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class AndroidAppTest {
    private val directory = testDirectory()

    @Test
    fun theAppIsTheOneTheBuildDescribesWithItsApplicationId() {
        File(directory, "androidApp-debug.apk").writeText("apk")
        File(directory, "output-metadata.json").writeText(METADATA)
        assertEquals(AndroidApp(File(directory, "androidApp-debug.apk"), "com.example.mygame"), AndroidApp.builtIn(directory))
    }

    @Test
    fun noAppIsFoundWithoutADescriptionOrItsFile() {
        assertNull(AndroidApp.builtIn(directory))
        File(directory, "output-metadata.json").writeText(METADATA)
        assertNull(AndroidApp.builtIn(directory))
        File(directory, "output-metadata.json").writeText("{ not json")
        File(directory, "androidApp-debug.apk").writeText("apk")
        assertNull(AndroidApp.builtIn(directory))
    }

    @Test
    fun theAppOfAVariantIsFoundInWhicheverFolderItsBuildDescribesItIn() {
        val module = File(directory, "app")
        fun build(folder: String, variant: String) = File(module, "build/outputs/apk/$folder").apply { mkdirs() }.let {
            File(it, "app.apk").writeText("apk")
            File(it, "output-metadata.json").writeText("""{ "variantName": "$variant", "applicationId": "com.example.$variant", "elements": [{ "outputFile": "app.apk" }] }""")
        }
        build("debug", "debug")
        build("qaDebug", "qaDebug")
        build("Demo/debug", "DemoDebug")
        build("Demo/release", "DemoRelease")
        fun idOf(variant: String?) = AndroidApp.builtBy(entryPoint(EntryPoint.Kind.ANDROID, ":app", directory, variant = variant))?.applicationId
        assertEquals(listOf("com.example.debug", "com.example.qaDebug", "com.example.DemoDebug", null), listOf(null, "qa", "demo", "full").map(::idOf))
    }

    private companion object {
        val METADATA = """
            {
              "version": 3,
              "artifactType": { "type": "APK", "kind": "Directory" },
              "applicationId": "com.example.mygame",
              "variantName": "debug",
              "elements": [
                { "type": "SINGLE", "filters": [], "attributes": [], "versionCode": 1, "versionName": "1.0.0", "outputFile": "androidApp-debug.apk" }
              ],
              "elementType": "File"
            }
        """.trimIndent()
    }
}
