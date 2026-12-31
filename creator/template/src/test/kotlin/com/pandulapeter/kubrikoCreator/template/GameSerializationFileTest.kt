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
import kotlin.test.assertNull

class GameSerializationFileTest {
    private val template = javaClass.getResource("/templates/starter/src/commonMain/kotlin/__PACKAGE__/GameSerialization.kt.template")!!.readText()

    @Test
    fun aConvertedTypeIsRegisteredAfterTheGeneratedOnesAndThoseConvertedBefore() {
        val withSpark = checkNotNull(GameSerializationFile.withMetadataOf(template, "Spark"))
        assertEquals(
            "        *GeneratedActorTypes.metadata.toTypedArray(),\n        Spark.metadata,\n        Bolt.metadata,\n    )",
            checkNotNull(GameSerializationFile.withMetadataOf(withSpark, "Bolt")).substringAfter("newSerializationManagerInstance(\n").substringBefore("\n}"),
        )
    }

    @Test
    fun aTypeRegisteredAlreadyLeavesTheFileAsItIs() {
        val withSpark = checkNotNull(GameSerializationFile.withMetadataOf(template, "Spark"))
        assertEquals(withSpark, GameSerializationFile.withMetadataOf(withSpark, "Spark"))
    }

    @Test
    fun aTypeRegisteredByHandWithoutATrailingCommaIsNotRegisteredAgain() {
        val byHand = template.replace("*GeneratedActorTypes.metadata.toTypedArray(),", "*GeneratedActorTypes.metadata.toTypedArray(), Spark.metadata")
        assertEquals(byHand, GameSerializationFile.withMetadataOf(byHand, "Spark"))
        val withBigSpark = checkNotNull(GameSerializationFile.withMetadataOf(byHand, "BigSpark"))
        assertEquals(1, Regex("\\bSpark\\.metadata").findAll(withBigSpark).count())
        assertEquals(1, Regex("\\bBigSpark\\.metadata,").findAll(withBigSpark).count())
    }

    @Test
    fun windowsLineBreaksAreKept() {
        val windows = template.replace("\n", "\r\n")
        assertEquals(checkNotNull(GameSerializationFile.withMetadataOf(template, "Spark")).replace("\n", "\r\n"), GameSerializationFile.withMetadataOf(windows, "Spark"))
    }

    @Test
    fun mixedLineBreaksAreKept() {
        val mixed = template.replaceFirst("\n", "\r\n")
        assertEquals(checkNotNull(GameSerializationFile.withMetadataOf(template, "Spark")).replaceFirst("\n", "\r\n"), GameSerializationFile.withMetadataOf(mixed, "Spark"))
    }

    @Test
    fun aFileWithoutTheTemplatesLineIsLeftToTheUser() {
        assertNull(GameSerializationFile.withMetadataOf("object GameSerialization", "Spark"))
    }
}
