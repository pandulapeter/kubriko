/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.context

import com.pandulapeter.kubrikoCreator.actors.ActorTypeDefinition
import com.pandulapeter.kubrikoCreator.actors.BlockDefinition
import com.pandulapeter.kubrikoCreator.actors.BlockKind
import com.pandulapeter.kubrikoCreator.actors.BlockTypeKind
import com.pandulapeter.kubrikoCreator.actors.DefinitionKinds
import com.pandulapeter.kubrikoCreator.actors.EventType
import com.pandulapeter.kubrikoCreator.actors.ManagerTypeDefinition
import com.pandulapeter.kubrikoCreator.commands.actorTypes.serialName
import com.pandulapeter.kubrikoCreator.commands.managerTypes.SetKotlinUi
import com.pandulapeter.kubrikoCreator.foundation.writeTextAtomically
import com.pandulapeter.kubrikoCreator.project.ProjectRoot
import com.pandulapeter.kubrikoCreator.schema.Description
import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.descriptors.PolymorphicKind
import kotlinx.serialization.descriptors.PrimitiveKind
import kotlinx.serialization.descriptors.SerialDescriptor
import kotlinx.serialization.descriptors.SerialKind
import kotlinx.serialization.descriptors.StructureKind
import kotlinx.serialization.descriptors.elementDescriptors
import java.io.File

/**
 * How the files in `.kubriko/` are written, for an agent that edits them: Markdown pages generated from the classes the
 * files are read into, so they can't drift from them, each read only when it is needed.
 */
@OptIn(ExperimentalSerializationApi::class)
public object FileGuide {
    /**
     * Where [write] puts the pages, relative to the project's folder.
     */
    public const val FOLDER: String = ".kubriko/local/guide"

    /**
     * The pages, by file name.
     */
    public val pages: Map<String, String> by lazy {
        mapOf("README.md" to FileGuideTexts.README, "types.md" to types(), "blocks.md" to blocks(), "values.md" to values(), "scenes.md" to FileGuideTexts.SCENES)
    }

    /**
     * Writes the pages that aren't in the project at [rootDirectory] as they are now. Blocks.
     *
     * @throws java.io.IOException If one can't be written, or the project's folder is gone.
     */
    public fun write(rootDirectory: File) {
        ProjectRoot.requirePresent(rootDirectory)
        val folder = File(rootDirectory, FOLDER)
        // The folder keeps itself out of the project's version control.
        (pages + (".gitignore" to "*\n")).forEach { (name, text) ->
            val file = File(folder, name)
            if (!file.isFile || file.readText() != text) file.writeTextAtomically(text)
        }
    }

    /**
     * Whether every page is in the project at [rootDirectory], whatever it holds. Blocks.
     */
    public fun isWritten(rootDirectory: File): Boolean = File(rootDirectory, FOLDER).let { folder -> pages.keys.all { File(folder, it).isFile } }

    private val blockDescriptor = BlockDefinition.serializer().descriptor

    /**
     * What each file holds, but for what the types hold too (a custom Block's file is an Event), which is a value.
     */
    private val definitions = listOf(ActorTypeDefinition.serializer(), ManagerTypeDefinition.serializer()).map { it.descriptor }.let { types ->
        val foundInTypes = LinkedHashMap<String, SerialDescriptor>()
        types.forEach { collect(it, foundInTypes) }
        types + DefinitionKinds.all.map { it.serializer.descriptor }.filter { it.baseName !in foundInTypes }
    }

    private fun types() = buildString {
        appendLine("# Type files").appendLine()
        appendLine("A field left out has its default. What isn't described here (like EventDefinition) is in values.md, and Blocks are in blocks.md.").appendLine()
        definitions.forEach { appendType(it) }
        appendLine("## kotlinUi").appendLine()
        appendLine(SetKotlinUi.SCOPE).appendLine()
        appendLine("## Event types").appendLine()
        val descriptor = EventType.serializer().descriptor
        EventType.entries.forEach { event -> appendLine("- `${descriptor.getElementName(event.ordinal)}`: ${descriptor.descriptionOf(event.ordinal).orEmpty()}") }
    }

    private fun blocks() = buildString {
        appendLine("# Blocks").appendLine()
        appendLine("Each is an object with its name as `type`. \"Actor\" Blocks need an Actor type, or `onOther` in a Manager type.").appendLine()
        val descriptors = blockDescriptor.subclasses.associateBy { it.serialName }
        val events = EventType.serializer().descriptor
        BlockKind.entries.forEach { kind ->
            val allowedIn = EventType.entries.filter { kind.isAvailableIn(it, BlockTypeKind.ACTOR, hasOther = true) }
            val notes = listOfNotNull(
                "Actor".takeIf { kind.needsActor },
                "needs another Actor".takeIf { kind.needsOther },
                "only in ${allowedIn.joinToString { events.getElementName(it.ordinal) }}".takeIf { allowedIn.size < EventType.entries.size },
            )
            appendFields(descriptors.getValue(kind.serialName), kind.serialName, notes)
        }
    }

    private fun values() = buildString {
        appendLine("# Values").appendLine()
        val found = LinkedHashMap<String, SerialDescriptor>()
        (definitions + blockDescriptor).forEach { collect(it, found) }
        found.values.filter { it.baseName != blockDescriptor.baseName && definitions.none { definition -> definition.baseName == it.baseName } }.sortedBy { it.title }.forEach { appendType(it) }
    }

    private fun collect(descriptor: SerialDescriptor, found: MutableMap<String, SerialDescriptor>) {
        when (descriptor.kind) {
            StructureKind.LIST -> collect(descriptor.getElementDescriptor(0), found)
            PolymorphicKind.SEALED -> if (found.put(descriptor.baseName, descriptor) == null) descriptor.subclasses.forEach { subclass -> subclass.elementDescriptors.forEach { collect(it, found) } }
            StructureKind.CLASS -> if (found.put(descriptor.baseName, descriptor) == null) descriptor.elementDescriptors.forEach { collect(it, found) }
            else -> Unit
        }
    }

    private fun StringBuilder.appendType(descriptor: SerialDescriptor) {
        if (descriptor.kind != PolymorphicKind.SEALED) return appendFields(descriptor, descriptor.title)
        appendLine("## ${descriptor.title}").appendLine()
        descriptor.description?.let { appendLine(it).appendLine() }
        descriptor.subclasses.forEach { subclass ->
            if (subclass.kind is PrimitiveKind) {
                appendLine("- a bare ${nameOf(subclass)}")
            } else {
                appendLine("- `\"type\": \"${subclass.serialName}\"`" + subclass.description?.let { ": $it" }.orEmpty())
                appendElements(subclass, indent = "  ")
            }
        }
        appendLine()
    }

    private fun StringBuilder.appendFields(descriptor: SerialDescriptor, title: String, notes: List<String> = emptyList()) {
        appendLine("## $title" + if (notes.isEmpty()) "" else " (${notes.joinToString("; ")})").appendLine()
        descriptor.description?.let { appendLine(it).appendLine() }
        appendElements(descriptor, indent = "")
        if (descriptor.elementsCount > 0) appendLine()
    }

    private fun StringBuilder.appendElements(descriptor: SerialDescriptor, indent: String) = (0 until descriptor.elementsCount).forEach { index ->
        val required = if (descriptor.isElementOptional(index)) "" else ", required"
        appendLine("$indent- `${descriptor.getElementName(index)}` (${nameOf(descriptor.getElementDescriptor(index))}$required)" + descriptor.descriptionOf(index)?.let { ": $it" }.orEmpty())
    }

    private fun nameOf(descriptor: SerialDescriptor): String = when (descriptor.kind) {
        PrimitiveKind.STRING -> "text"
        PrimitiveKind.BOOLEAN -> "true or false"
        is PrimitiveKind -> "number"
        SerialKind.ENUM -> (0 until descriptor.elementsCount).joinToString(" | ") { descriptor.getElementName(it) }
        StructureKind.LIST -> "list of ${nameOf(descriptor.getElementDescriptor(0))}"
        else -> if (descriptor.baseName == blockDescriptor.baseName) "Block" else descriptor.title
    }

    private val SerialDescriptor.subclasses get() = getElementDescriptor(1).elementDescriptors

    private val SerialDescriptor.baseName get() = serialName.removeSuffix("?")

    private val SerialDescriptor.title get() = baseName.substringAfterLast('.')

    private val SerialDescriptor.description get() = annotations.filterIsInstance<Description>().firstOrNull()?.text

    private fun SerialDescriptor.descriptionOf(index: Int) = getElementAnnotations(index).filterIsInstance<Description>().firstOrNull()?.text
}
