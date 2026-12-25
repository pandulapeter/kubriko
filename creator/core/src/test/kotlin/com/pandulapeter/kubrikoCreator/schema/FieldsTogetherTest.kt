/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.schema

import com.pandulapeter.kubrikoCreator.actors.BlockDefinition
import com.pandulapeter.kubrikoCreator.actors.PropertyDefinition
import com.pandulapeter.kubrikoCreator.actors.ScreenTextDefinition
import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.descriptors.SerialDescriptor
import kotlinx.serialization.descriptors.StructureKind
import kotlinx.serialization.descriptors.elementDescriptors
import kotlinx.serialization.descriptors.elementNames
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

@OptIn(ExperimentalSerializationApi::class)
class FieldsTogetherTest {

    /**
     * The fields that may be left out, or are called after another, but mean the same whatever the others of their class are.
     */
    private val standingAlone = setOf(
        "switchState.minimumSeconds",
        "if.checkedEvery",
        "say.seconds",
        "ScreenTextDefinition.shownWhen",
    )

    /**
     * Every class what is edited field by field is made of.
     */
    private val classes = LinkedHashMap<Pair<String, List<String>>, SerialDescriptor>().also { found ->
        fun visit(descriptor: SerialDescriptor) {
            // Classes of different kinds of values go by the same name in the files.
            if (found.putIfAbsent(descriptor.serialName.removeSuffix("?") to descriptor.elementNames.toList(), descriptor) == null) descriptor.elementDescriptors.forEach(::visit)
        }
        listOf(BlockDefinition.serializer(), PropertyDefinition.serializer(), ScreenTextDefinition.serializer()).forEach { visit(it.descriptor) }
    }.values.filter { it.kind == StructureKind.CLASS }

    @Test
    fun aFieldThatMayDependOnAnotherSaysSo() {
        val undeclared = classes.filter { it.elementsCount > 1 }.flatMap { type ->
            val names = type.elementNames.toList()
            val together = type.fieldsTogether.flatten().toSet()
            names.filterIndexed { index, name -> type.getElementDescriptor(index).isNullable || names.any { it != name && name.startsWith(it) } }
                .filter { it !in together }
                .map { "${type.serialName.substringAfterLast('.')}.$it" }
        }
        assertEquals(standingAlone, undeclared.toSet(), "Say with FieldsTogether which fields it belongs with, or here that it stands alone.")
    }

    @Test
    fun onlyFieldsThereAreAreDeclared() {
        assertTrue(classes.count { it.fieldsTogether.isNotEmpty() } > 10)
        classes.forEach { type -> assertEquals(emptyList(), type.fieldsTogether.flatten().filter { it !in type.elementNames }, type.serialName) }
    }

    @Test
    fun fieldsKnownByTheirNamesNeedNoSaying() {
        val call = classes.single { it.serialName == "callBlock" }
        assertEquals(listOf(listOf("manager", "block"), listOf("manager", "arguments"), listOf("arguments", "block")), call.fieldsTogether)
    }
}
