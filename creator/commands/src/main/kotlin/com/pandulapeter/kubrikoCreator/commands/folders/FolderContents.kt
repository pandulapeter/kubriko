/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.commands.folders

import com.pandulapeter.kubrikoCreator.actors.FolderPaths
import com.pandulapeter.kubrikoCreator.actors.ProjectModel
import com.pandulapeter.kubrikoCreator.actors.ResourceKind
import com.pandulapeter.kubrikoCreator.commands.CommandContext
import com.pandulapeter.kubrikoCreator.commands.Invocation
import com.pandulapeter.kubrikoCreator.commands.ReplaceFiles
import com.pandulapeter.kubrikoCreator.commands.actorTypes.DeleteActorType
import com.pandulapeter.kubrikoCreator.commands.customEvents.customEventDelete
import com.pandulapeter.kubrikoCreator.commands.managerTypes.DeleteManagerType
import com.pandulapeter.kubrikoCreator.commands.resources.DeleteResource
import com.pandulapeter.kubrikoCreator.commands.scenes.DeleteScene
import com.pandulapeter.kubrikoCreator.commands.screenplay.DeletePage
import com.pandulapeter.kubrikoCreator.commands.screenplay.RemovePage
import com.pandulapeter.kubrikoCreator.commands.screenplay.markdownTexts
import com.pandulapeter.kubrikoCreator.commands.screenplay.projectPathOf
import com.pandulapeter.kubrikoCreator.commands.usagesOfDeleting
import com.pandulapeter.kubrikoCreator.context.RelationKind
import com.pandulapeter.kubrikoCreator.context.RelationPlace
import com.pandulapeter.kubrikoCreator.context.RelationSubject
import com.pandulapeter.kubrikoCreator.context.Usage
import com.pandulapeter.kubrikoCreator.context.UsageEffect
import com.pandulapeter.kubrikoCreator.context.UsagePlace
import com.pandulapeter.kubrikoCreator.screenplay.PageImages
import com.pandulapeter.kubrikoCreator.screenplay.PageNaming
import kotlinx.coroutines.withContext

/**
 * Everything in [folder] and the folders in it, but those: an Actor type's descendants before it, since a parent with
 * children can't be deleted. Scenes and pages are the ones their stores know, which is what each delete and the folder's
 * own last check go by; an audio folder holds both sounds and music, since they are in the same real folder.
 */
internal fun CommandContext.contentsOf(folder: RelationSubject.Folder, model: ProjectModel = this.model): List<RelationSubject> {
    fun isIn(itemFolder: String) = FolderPaths.isWithin(itemFolder, folder.path)
    return when (folder.group) {
        FolderGroup.SCENES -> scenes.names().filter { isIn(FolderPaths.parentOf(it)) }.map(RelationSubject::Scene)
        FolderGroup.PAGES -> screenplay.names().filter { isIn(PageNaming.folderOf(it)) }.map(RelationSubject::Page)
        FolderGroup.ACTOR_TYPES -> {
            val family = model.family
            model.actorTypes.filter { isIn(it.folder) }.sortedByDescending { family.ancestorsOf(it.name).size }.map { RelationSubject.Type(it.name) }
        }
        FolderGroup.MANAGER_TYPES -> model.managerTypes.filter { isIn(it.folder) }.map { RelationSubject.Type(it.name) }
        FolderGroup.CUSTOM_EVENTS -> model.customEvents.filter { isIn(it.folder) }.map { RelationSubject.CustomEvent(it.name) }
        FolderGroup.SPRITES, FolderGroup.FONTS -> itemsOf(folder.group).filter { (_, itemFolder) -> isIn(itemFolder) }.map { (path, _) -> RelationSubject.Resource(path) }
        FolderGroup.SOUNDS, FolderGroup.MUSIC -> knownAudioFilesWithin(folder.path).map(RelationSubject::Resource)
    }
}

/**
 * What deletes [contents] ([contentsOf]), all that is in [folder], leaving what refers to them. The pages' own images go
 * too, since their folder does.
 */
internal suspend fun CommandContext.contentDeletesOf(folder: RelationSubject.Folder, contents: List<RelationSubject>): List<Invocation<*>> {
    val pageImages = pageImagesDeletedWith(contents)
    return contents.map { subject ->
        when (subject) {
            is RelationSubject.Type -> when (folder.group) {
                FolderGroup.MANAGER_TYPES -> Invocation(DeleteManagerType, DeleteManagerType.Input(subject.name, keepsUsages = true))
                else -> Invocation(DeleteActorType, DeleteActorType.Input(subject.name, keepsUsages = true))
            }
            is RelationSubject.Scene -> Invocation(DeleteScene, DeleteScene.Input(subject.name, keepsUsages = true))
            is RelationSubject.Page -> Invocation(RemovePage, DeletePage.Input(subject.name))
            is RelationSubject.CustomEvent -> customEventDelete(subject.name)
            is RelationSubject.Resource -> Invocation(DeleteResource, DeleteResource.Input(subject.path, keepsUsages = true))
            else -> inNoFolder(subject)
        }
    } + listOfNotNull(
        pageImages.takeIf { it.isNotEmpty() }?.let { images -> Invocation(ReplaceFiles, ReplaceFiles.Input(images.associateWith { null })) },
        if (folder.group == FolderGroup.SPRITES || folder.group == FolderGroup.FONTS) orphanEntriesDelete(folder.group, folder.path) else null,
    )
}

/**
 * The delete of the entries in the virtual folder at [path] of [group] (sprites' or fonts') and the folders in it that
 * are left for files no longer in the project (deleted or renamed outside Kubriko Creator), which would otherwise keep
 * the folder, or null if there are none. Reads nothing.
 */
internal fun CommandContext.orphanEntriesDelete(group: FolderGroup, path: String): Invocation<*>? {
    val names = itemsOf(group).mapTo(HashSet()) { (item, _) -> ResourceKind.nameOf(item) }
    val store = virtualFoldersOf(group)
    val files = store.state.value.folderOf
        .filter { (name, folder) -> name !in names && FolderPaths.isWithin(folder, path) }
        .keys.flatMap { store.filesOf(it) }
        .map(::projectPathOf)
    return if (files.isEmpty()) null else Invocation(ReplaceFiles, ReplaceFiles.Input(files.associateWith { null }))
}

/**
 * What deleting [folder] deletes and changes: a row for each thing in it ([contentUsagesOf]), then every usage of those
 * things outside the folder, where it is now. A usage inside the folder goes with it, so it isn't listed.
 */
internal suspend fun CommandContext.folderUsagesOf(folder: RelationSubject.Folder): List<Usage> {
    val contents = contentsOf(folder)
    return if (contents.isEmpty()) emptyList() else contentUsagesOf(folder, contents) + usagesOfDeleting(contents)
}

/**
 * That each of [contents] ([contentsOf]), and each image going with a page among them, is deleted with [folder].
 */
internal suspend fun CommandContext.contentUsagesOf(folder: RelationSubject.Folder, contents: List<RelationSubject>): List<Usage> =
    (contents.map(::placeOf) + pageImagesDeletedWith(contents).map(UsagePlace::Markdown))
        .map { place -> Usage(place, RelationKind.IS_IN, folder, UsageEffect.DELETED_WITH_FOLDER) }

/**
 * The images the pages among [subjects] take with them (each page's own, which no page or document outside them
 * shows), by their paths from the project's root.
 */
private suspend fun CommandContext.pageImagesDeletedWith(subjects: List<RelationSubject>): List<String> {
    val pages = subjects.filterIsInstance<RelationSubject.Page>().map { it.name }
    if (pages.isEmpty()) return emptyList()
    return withContext(ioDispatcher) {
        val deletedPaths = pages.mapTo(HashSet(), PageNaming::pathOf)
        val otherFiles = markdownTexts().filterKeys { it !in deletedPaths }
        pages.flatMap { PageImages.unusedImagesOf(project.rootDirectory, it, otherFiles) }.distinct()
    }
}

private fun placeOf(subject: RelationSubject): UsagePlace = when (subject) {
    is RelationSubject.Type -> UsagePlace.InModel(RelationPlace.Type(subject.name))
    is RelationSubject.Scene -> UsagePlace.InModel(RelationPlace.Scene(subject.name))
    is RelationSubject.Page -> UsagePlace.Markdown(PageNaming.pathOf(subject.name))
    is RelationSubject.Resource -> UsagePlace.ResourceFile(subject.path)
    is RelationSubject.CustomEvent -> UsagePlace.InModel(RelationPlace.CustomEvent(subject.name))
    is RelationSubject.Property, is RelationSubject.Timer, is RelationSubject.Routine, is RelationSubject.State, is RelationSubject.CustomBlock, is RelationSubject.CastMember, is RelationSubject.Conversation, is RelationSubject.Beat, is RelationSubject.Image, is RelationSubject.Folder ->
        inNoFolder(subject)
}

internal fun inNoFolder(subject: RelationSubject): Nothing = error("A folder holds no ${subject::class.simpleName}.")
