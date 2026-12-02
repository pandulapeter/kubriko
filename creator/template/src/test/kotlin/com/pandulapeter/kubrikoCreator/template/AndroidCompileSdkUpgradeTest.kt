/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.template

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class AndroidCompileSdkUpgradeTest {
    private val context = TemplateContext("com.example.mygame", "src/commonMain/kotlin", { null }) { "my-game" }

    @Test
    fun theCompileSdkLineBecomesABlockNamingTheMinorApiLevelAtItsIndentation() {
        val before = "kotlin {\n    android {\n        namespace = \"com.example.mygame\"\n        compileSdk = libs.versions.android.compileSdk.get().toInt()\n    }\n}\n"
        val step = AndroidCompileSdkUpgrade.BuildFileStep
        assertFalse(step.isDone(before, context))
        val after = step.change(before, context)
        assertEquals(
            "kotlin {\n    android {\n        namespace = \"com.example.mygame\"\n        compileSdk {\n" +
                "            version = release(libs.versions.android.compileSdk.get().toInt()) {\n" +
                "                minorApiLevel = libs.versions.android.compileSdkMinor.get().toInt()\n            }\n        }\n    }\n}\n",
            after,
        )
        assertTrue(step.isDone(after, context))
    }

    @Test
    fun aBuildFileWithoutTheTemplatesLineCountsAsDone() = listOf(
        "kotlin {\n    jvm(\"desktop\")\n}\n",
        "android {\n    compileSdk = 37\n}\n",
    ).forEach { text ->
        assertTrue(AndroidCompileSdkUpgrade.BuildFileStep.isDone(text, context), text)
    }

    @Test
    fun theCatalogOfAProjectCompilingAgainstApi37GetsMinorLevelOne() {
        val before = "[versions]\nandroid-compileSdk = \"37\" # The API level\nandroid-minSdk = \"29\"\n"
        val step = AndroidCompileSdkUpgrade.CatalogStep
        assertFalse(step.isDone(before, context))
        val after = step.change(before, context)
        assertEquals("[versions]\nandroid-compileSdk = \"37\" # The API level\nandroid-compileSdkMinor = \"1\"\nandroid-minSdk = \"29\"\n", after)
        assertTrue(step.isDone(after, context))
    }

    @Test
    fun theCatalogOfAProjectCompilingAgainstAnotherApiLevelGetsMinorLevelZero() =
        assertEquals(
            "[versions]\nandroid-compileSdk = \"36\"\nandroid-compileSdkMinor = \"0\"\n",
            AndroidCompileSdkUpgrade.CatalogStep.change("[versions]\nandroid-compileSdk = \"36\"\n", context),
        )

    @Test
    fun aCatalogWithoutAnAndroidTargetOrWithTheMinorLevelCountsAsDone() = listOf(
        "[versions]\nkotlin = \"2.4.21\"\n",
        "[versions]\nandroid-compileSdk = \"37\"\nandroid-compileSdkMinor = \"2\"\n",
    ).forEach { text ->
        assertTrue(AndroidCompileSdkUpgrade.CatalogStep.isDone(text, context), text)
    }
}
