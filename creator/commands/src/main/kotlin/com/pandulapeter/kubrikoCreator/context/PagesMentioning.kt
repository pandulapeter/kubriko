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

import com.pandulapeter.kubrikoCreator.actors.Conversations
import com.pandulapeter.kubrikoCreator.actors.DefinitionKinds
import com.pandulapeter.kubrikoCreator.actors.DefinitionPaths
import com.pandulapeter.kubrikoCreator.actors.ProjectModel
import com.pandulapeter.kubrikoCreator.commands.CommandContext
import com.pandulapeter.kubrikoCreator.commands.CommandTarget
import com.pandulapeter.kubrikoCreator.commands.folders.contentsOf
import com.pandulapeter.kubrikoCreator.commands.resources.resourceFilesAt
import com.pandulapeter.kubrikoCreator.commands.screenplay.projectPathOf
import com.pandulapeter.kubrikoCreator.screenplay.PageNaming

/**
 * The paths from the project's root of the files of the types, conversations, members of the cast, and Scenes among
 * [targets] that exist now: what a change to them may leave a page saying about them. Reads the disk.
 */
internal fun CommandContext.mentionPathsOf(targets: Collection<CommandTarget>, model: ProjectModel = this.model): Set<String> = targets.mapNotNullTo(LinkedHashSet()) { target ->
    when (target) {
        is CommandTarget.BlockType -> if (target.name == Conversations.TYPE_NAME) {
            target.eventIndex?.let { model.conversations.getOrNull(it)?.name }?.let { DefinitionKinds.CONVERSATIONS.pathOf(it) }
        } else {
            model[target.name]?.let(DefinitionPaths::definitionPath)
        }
        is CommandTarget.CastMember -> model.castMember(target.name)?.let { DefinitionKinds.CAST.pathOf(it.name) }
        is CommandTarget.Scene -> scenePathOf(target.name)
        is CommandTarget.SceneDescription -> scenePathOf(target.name)
        else -> null
    }
}

private fun CommandContext.scenePathOf(name: String): String? = scenes.fileOf(name).takeIf { it.isFile }?.let(::projectPathOf)

/**
 * The file a page links to to mention [subject], a path from the project's root, if it exists and can be mentioned. Reads
 * the disk.
 */
internal fun CommandContext.mentionedPathOf(subject: RelationSubject, model: ProjectModel = this.model): String? = when (subject) {
    is RelationSubject.Type -> mentionPathsOf(listOf(CommandTarget.BlockType(subject.name)), model).firstOrNull()
    is RelationSubject.Scene -> mentionPathsOf(listOf(CommandTarget.Scene(subject.name))).firstOrNull()
    is RelationSubject.Page -> PageNaming.pathOf(subject.name)
    is RelationSubject.Resource -> resourceFilesAt(subject.path).minByOrNull { !it.startsWith(scenes.resourcesDirectory) }?.let(::projectPathOf)
    is RelationSubject.CastMember -> DefinitionKinds.CAST.pathOf(subject.name)
    is RelationSubject.Conversation -> DefinitionKinds.CONVERSATIONS.pathOf(subject.name)
    is RelationSubject.Property, is RelationSubject.Image, is RelationSubject.Timer, is RelationSubject.Routine, is RelationSubject.State, is RelationSubject.CustomBlock, is RelationSubject.CustomEvent, is RelationSubject.Beat, is RelationSubject.Folder -> null
}

/**
 * The paths from the project's root of the pages that mention what deleting [subject] deletes (everything in it, for
 * a folder), leaving out the pages it deletes too. Reads the disk.
 */
internal fun CommandContext.pagesMentioningDeleted(subject: RelationSubject): List<String> {
    val model = model
    val deleted = if (subject is RelationSubject.Folder) contentsOf(subject, model) else listOf(subject)
    val paths = deleted.mapNotNull { mentionedPathOf(it, model) }
    return pagesMentioning(paths) - paths.toSet()
}

/**
 * The paths from the project's root of the pages that mention any of [paths], so that the agent that changed what is
 * there knows which pages may need the same change. Reads the disk.
 */
internal fun CommandContext.pagesMentioning(paths: Collection<String>): List<String> {
    if (paths.isEmpty()) return emptyList()
    val index = mentionIndex()
    return paths.flatMap(index::pagesMentioning).distinct().map(PageNaming::pathOf)
}
