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

import com.pandulapeter.kubrikoCreator.actors.DefinitionPaths
import com.pandulapeter.kubrikoCreator.actors.FolderPaths

/**
 * A [ProjectDigest] as the text the AI reads, kept under a budget: a large project loses its types' Properties and
 * Events first, then their descriptions, then what refers to what, and is cut short last, saying that the files have
 * the rest.
 */
internal object DigestText {

    /**
     * In characters: about 2,000 tokens.
     */
    const val BUDGET = 8_000

    private const val MY_BLOCKS_BUDGET = 1_000

    private enum class Level { FULL, DESCRIBED, NAMES, NAMES_WITHOUT_REFERENCES }

    fun of(digest: ProjectDigest, budget: Int = BUDGET): String {
        Level.entries.forEach { level -> format(digest, level).let { if (it.length <= budget) return it } }
        return cut(format(digest, Level.NAMES_WITHOUT_REFERENCES), budget)
    }

    private fun format(digest: ProjectDigest, level: Level) = buildString {
        append("Project ").append(digest.projectName).append(": ")
        append(count(digest.actorTypes.size, "Actor type")).append(", ")
        append(count(digest.managerTypes.size, "Manager type")).append(", and ")
        append(count(digest.scenes.size, "Scene")).append(".\n")
        types("Actor types", digest.actorTypes, level)
        types("Manager types", digest.managerTypes, level)
        if (digest.sharedCustomBlocks.isNotEmpty()) {
            append("\nShared custom Blocks, which every Actor type calls as its own (${DefinitionPaths.PROJECT_BLOCKS_DIRECTORY}):\n")
            if (level == Level.FULL) {
                digest.sharedCustomBlocks.forEach { append("- ").append(it.notation).append('\n') }
            } else {
                append("- ").append(digest.sharedCustomBlocks.joinToString(", ") { it.name }).append('\n')
            }
        }
        myBlocks(digest.myBlocks)
        if (digest.words.isNotEmpty()) {
            append("\nThe project's own Kotlin functions that Blocks call by these names, as they call custom Blocks:\n")
            if (level == Level.FULL) {
                digest.words.forEach { append("- ").append(it.notation).append('\n') }
            } else {
                append("- ").append(digest.words.joinToString(", ") { it.name }).append('\n')
            }
        }
        if (digest.kotlinParents.isNotEmpty()) append("\nThe project's own Kotlin classes that Actor types can have as their parent: ").append(digest.kotlinParents.joinToString()).append(".\n")
        if (digest.kotlinManagerParents.isNotEmpty()) append("\nThe project's own Kotlin Managers that Manager types can have as their parent: ").append(digest.kotlinManagerParents.joinToString()).append(".\n")
        if (digest.kotlinEvents.isNotEmpty()) {
            append("\nEvents of the project's own Kotlin classes, which customEvent Events of the types extending them name in full:\n")
            if (level == Level.FULL) {
                digest.kotlinEvents.forEach { append("- ").append(it.notation).append('\n') }
            } else {
                append("- ").append(digest.kotlinEvents.joinToString(", ") { it.name }).append('\n')
            }
        }
        if (digest.customEvents.isNotEmpty()) {
            append("\nCustom Events, which sendEvent Blocks send and customEvent Events receive:\n")
            if (level == Level.FULL) {
                digest.customEvents.forEach { append("- ").append(it.notation).append('\n') }
            } else {
                namesByFolder(digest.customEvents, folderOf = { it.folder }, nameOf = { it.name })
            }
        }
        if (digest.cast.isNotEmpty()) {
            append("\nThe cast, one particular Actor each, named like an Actor type (${DefinitionPaths.CAST_DIRECTORY}):\n")
            digest.cast.forEach { member ->
                append("- ").append(member.name).append(if (member.actorType.isEmpty()) ", of no Actor type yet" else ", a ${member.actorType}")
                if (level < Level.NAMES) member.description?.let { append(": ").append(it) }
                if (level == Level.FULL && member.values.isNotEmpty()) append(". Its own ").append(member.values.joinToString(", "))
                append('\n')
            }
        }
        if (digest.conversations.isNotEmpty()) {
            append("\nConversations, which startConversation Blocks start (${DefinitionPaths.CONVERSATIONS_DIRECTORY}):\n")
            digest.conversations.forEach { conversation ->
                append("- ").append(conversation.name)
                conversation.with?.let { append(", with an Actor of ").append(it) }
                if (level < Level.NAMES && conversation.speakers.isNotEmpty()) append(", said by ").append(conversation.speakers.joinToString(", "))
                if (level < Level.NAMES) conversation.description?.let { append(": ").append(it) }
                append('\n')
            }
        }
        // Asked for a Scene to start with other values, agents reached for an Actor setting them rather than look this up.
        if (level < Level.NAMES && digest.scenes.size > 1 && digest.managerTypes.any { it.properties.isNotEmpty() }) append(SCENE_VALUES_HINT)
        if (digest.scenes.isNotEmpty()) {
            append("\nScenes:\n")
            digest.scenes.forEach { scene ->
                append("- ").append(scene.name)
                if (level < Level.NAMES) scene.description?.let { append(": ").append(it) }
                if (scene.actorCounts.isNotEmpty()) {
                    append(". Places ")
                    append(scene.actorCounts.entries.joinToString(", ") { (type, count) -> if (count > 1) "$type ($count)" else type })
                }
                append(".\n")
            }
        }
        if (digest.relations.isNotEmpty() && level == Level.NAMES_WITHOUT_REFERENCES) {
            append(REFERENCES_LEFT_OUT)
        } else if (digest.relations.isNotEmpty()) {
            append("\nReferences:\n")
            digest.relations.groupBy { it.owner }.forEach { (owner, lines) ->
                append("- ").append(owner.toString()).append(' ')
                append(lines.joinToString("; ") { line -> line.kind.verb + " " + line.subjects.joinToString(", ") })
                append(".\n")
            }
        }
    }

    /**
     * In full only while few, since they are not the project's and would otherwise crowd out what is.
     */
    private fun StringBuilder.myBlocks(blocks: List<ProjectDigest.SharedCustomBlock>) {
        if (blocks.isEmpty()) return
        append("\nThe user's My Blocks, kept outside the project, which it can call once use_my_block copied them in:\n")
        val notations = blocks.joinToString("") { "- ${it.notation}\n" }
        append(if (notations.length <= MY_BLOCKS_BUDGET) notations else "- ${blocks.joinToString(", ") { it.name }}\n")
    }

    private fun StringBuilder.types(title: String, types: List<ProjectDigest.Type>, level: Level) {
        if (types.isEmpty()) return
        append('\n').append(title).append(":\n")
        if (level >= Level.NAMES) {
            namesByFolder(types, folderOf = { it.folder }, nameOf = { it.name })
            return
        }
        types.forEach { type ->
            append("- ").append(FolderPaths.child(type.folder, type.name))
            type.description?.let { append(": ").append(it) }
            type.parent?.let { append(". Parent ").append(it) }
            if (type.isSolid) append(". Solid")
            if (type.sleepsFarAway) append(". Sleeps far off screen")
            if (type.staysBetweenScenes) append(". Stays when the Scene changes")
            if (level == Level.FULL) {
                if (type.properties.isNotEmpty()) append(". Properties ").append(type.properties.joinToString(", "))
                if (type.events.isNotEmpty()) append(". Events: ").append(type.events.joinToString("; "))
            }
            append(".\n")
        }
    }

    /**
     * A line of names for each folder [items] are in.
     */
    private fun <T> StringBuilder.namesByFolder(items: List<T>, folderOf: (T) -> String, nameOf: (T) -> String) = items.groupBy(folderOf).forEach { (folder, inFolder) ->
        append("- ")
        if (folder.isNotEmpty()) append(folder).append("/: ")
        append(inFolder.joinToString(", ", transform = nameOf)).append('\n')
    }

    /**
     * [text] up to its last whole line under [budget], or up to the last whole name of the line that crosses it: the
     * types of one folder are one line, which would otherwise be lost whole.
     */
    private fun cut(text: String, budget: Int): String {
        val limit = (budget - CUT_NOTE_LENGTH).coerceAtLeast(0)
        val lineEnd = text.lastIndexOf('\n', limit).coerceAtLeast(0)
        val nameEnd = text.lastIndexOf(", ", limit)
        val isCutWithinLine = nameEnd > lineEnd
        val end = if (isCutWithinLine) nameEnd else lineEnd
        val left = text.substring(end).count { it == '\n' } - if (isCutWithinLine) 1 else 0
        return text.substring(0, end) + (if (isCutWithinLine) ", …" else "") + "\n(Cut short" + (if (left > 0) ", $left more lines" else "") + ": the files have the rest.)\n"
    }

    private fun count(count: Int, noun: String) = "$count $noun" + if (count == 1) "" else "s"

    private const val CUT_NOTE_LENGTH = 120

    private const val REFERENCES_LEFT_OUT = "\nWhat refers to what is left out: the files have it.\n"

    const val SCENE_VALUES_HINT = "A Scene can start these Properties at values of its own, in its file.\n"
}
