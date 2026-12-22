/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.commands

import com.pandulapeter.kubrikoCreator.actors.ActorTypeFamily
import com.pandulapeter.kubrikoCreator.commands.actorTypes.actorTypeReferenceProperties
import com.pandulapeter.kubrikoCreator.commands.customEvents.ReplaceCustomEvents
import com.pandulapeter.kubrikoCreator.commands.folders.contentDeletesOf
import com.pandulapeter.kubrikoCreator.commands.folders.folderUsagesOf
import com.pandulapeter.kubrikoCreator.commands.folders.usagesOutside
import com.pandulapeter.kubrikoCreator.commands.resources.scenesWithAudioReplaced
import com.pandulapeter.kubrikoCreator.commands.screenplay.KeepPageImages
import com.pandulapeter.kubrikoCreator.commands.screenplay.UnlinkMentions
import com.pandulapeter.kubrikoCreator.context.InheritanceAfterDeleting
import com.pandulapeter.kubrikoCreator.context.RelationPlace
import com.pandulapeter.kubrikoCreator.context.RelationSubject
import com.pandulapeter.kubrikoCreator.context.Usage
import com.pandulapeter.kubrikoCreator.context.UsageEffect
import com.pandulapeter.kubrikoCreator.context.UsagePlace
import com.pandulapeter.kubrikoCreator.context.projectReferences
import com.pandulapeter.kubrikoCreator.context.receivableEvents
import com.pandulapeter.kubrikoCreator.context.typesWithProject
import com.pandulapeter.kubrikoCreator.scenes.SceneDocument
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.add
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.putJsonArray
import java.io.File

/**
 * Deletes [subject] by applying [delete], which deletes only it (none for a Timer, which is only what refers to it; for a state, taking it out of the type declaring it),
 * after cleaning up what Kubriko Creator owns that refers
 * to it ([com.pandulapeter.kubrikoCreator.context.ProjectReferences]): the Actors of its type leave every Scene, Blocks and
 * Events that only mean something with it are removed, placeholders of its Properties become text, and so do the pages'
 * mentions of it; a sprite's Actor types are drawn as their shapes, a music's Scenes play none, and the pages showing
 * a sprite show a copy of it kept next to them. All of it is one step, undone together, and the AI hears every usage
 * and what happened to it, Kotlin left to change included.
 */
internal suspend fun CommandContext.deleteWithUsages(subject: RelationSubject, delete: Invocation<*>?): Applied {
    val references = projectReferences(subject)
    val usages = if (isStillInherited(subject)) emptyList() else references.usagesOfDeleting(subject)
    val mentioning = usages.filter { it.effect == UsageEffect.MENTION_TO_TEXT }.mapNotNull { (it.place as? UsagePlace.Markdown)?.path }.distinct()
    val showing = usages.filter { it.effect == UsageEffect.IMAGE_COPIED }.mapNotNull { (it.place as? UsagePlace.Markdown)?.path }.distinct()
    val shownImage = references.mentionedPath?.takeIf { showing.isNotEmpty() }?.let { path ->
        withContext(ioDispatcher) { File(project.rootDirectory, path).readBytes() }.let { KeepPageImages.Input(path, it, showing) }
    }
    val parts = buildList {
        scenesWithout(subject, usages).takeIf { it.isNotEmpty() }?.let { add(Invocation(ReplaceScenes, ReplaceScenes.Input(it))) }
        references.typesAfterDeleting(usages).takeIf { it.isNotEmpty() }?.let { add(Invocation(ReplaceTypes, ReplaceTypes.Input(it))) }
        references.customEventsAfterDeleting(usages).takeIf { it.isNotEmpty() }?.let { add(Invocation(ReplaceCustomEvents, ReplaceCustomEvents.Input(put = it))) }
        delete?.let(::add)
        references.mentionedPath?.takeIf { mentioning.isNotEmpty() }?.let { add(Invocation(UnlinkMentions, UnlinkMentions.Input(it, mentioning))) }
        shownImage?.let { add(Invocation(KeepPageImages, it)) }
    }
    val applied = parts.singleOrNull()?.apply(this) ?: CompositeCommand.apply(this, CompositeCommand.Input(parts))
    if (applied.failure != null) return applied
    val details = applied.details.orEmpty()
    // A file that stopped mentioning it since the usages were read was left as it is, so it isn't reported either.
    val unlinked = details[UnlinkMentions.UNLINKED]?.jsonArray?.map { it.jsonPrimitive.content }.orEmpty()
    val reported = references.usagesAfterDeleting(usages).filter { usage ->
        (usage.place as? UsagePlace.Markdown)?.path.let { it == null || usage.effect == UsageEffect.IMAGE_COPIED || it in unlinked }
    }
    val kept = details - UnlinkMentions.UNLINKED
    return applied.copy(details = if (reported.isEmpty()) kept.takeIf { it.isNotEmpty() }?.let(::JsonObject) else JsonObject(kept + usagesDetails(reported)))
}

/**
 * What deleting [subject] would do to each of its usages, as [deleteWithUsages] would make it, for the confirmation.
 */
internal suspend fun CommandContext.usagesOf(subject: RelationSubject): List<Usage> = when {
    subject is RelationSubject.Folder -> folderUsagesOf(subject, contentDeletesOf(subject))
    isStillInherited(subject) -> emptyList()
    else -> usagesOfDeleting(listOf(subject))
}

/**
 * What deleting [subjects] together does to each usage of them outside themselves, where it is now.
 */
internal suspend fun CommandContext.usagesOfDeleting(subjects: List<RelationSubject>): List<Usage> {
    val inheritance = inheritanceAfterDeleting(subjects)
    return inheritance.usages + projectReferences(subjects, inheritance.typesNow).usagesOutside(subjects).map(inheritance::whereItIsNow).distinct()
}

internal fun CommandContext.inheritanceAfterDeleting(subjects: List<RelationSubject>) =
    InheritanceAfterDeleting(typesWithProject(), subjects.filterIsInstance<RelationSubject.Type>().mapTo(HashSet()) { it.name }, receivableEvents())

/**
 * Whether [subject] is a Property its type only declares again, to start it as something else: once deleted, it is the
 * inherited one, which everything that refers to it then means.
 */
private fun CommandContext.isStillInherited(subject: RelationSubject): Boolean {
    val family = ActorTypeFamily(blockTypes?.actorTypes?.value.orEmpty())
    return subject is RelationSubject.Property && family.parentOf(subject.owner)?.let(family::propertiesOf).orEmpty().any { it.name == subject.name }
}

private suspend fun CommandContext.scenesWithout(subject: RelationSubject, usages: List<Usage>): Map<String, String> {
    fun scenesWith(effect: UsageEffect) = usages.filter { it.effect == effect }.mapNotNull { ((it.place as? UsagePlace.InModel)?.place as? RelationPlace.Scene)?.name }
    return when (subject) {
        is RelationSubject.Type -> withContext(ioDispatcher) {
            val references = actorTypeReferenceProperties(blockTypes?.types?.value.orEmpty())
            (scenesWith(UsageEffect.ACTORS_REMOVED) + scenesWith(UsageEffect.SCENE_VALUES_REMOVED) + scenesWith(UsageEffect.SAVED_REFERENCE_CLEARED)).distinct()
                .associateWith { scene ->
                    SceneDocument.format(
                        checkNotNull(scenes.actors(scene)).filter { it.typeId != subject.name }.map { actor ->
                            val names = references[actor.typeId] ?: return@map actor
                            SceneDocument.withReferencesReplaced(actor.state, names, subject.name, "")?.let { actor.copy(state = it) } ?: actor
                        },
                    )
                }
        }
        is RelationSubject.Resource -> withContext(ioDispatcher) {
            scenesWithAudioReplaced((scenesWith(UsageEffect.MUSIC_CLEARED) + scenesWith(UsageEffect.SAVED_REFERENCE_CLEARED)).distinct(), subject.path, "")
        }
        is RelationSubject.Scene, is RelationSubject.Property, is RelationSubject.Page, is RelationSubject.Image, is RelationSubject.Timer, is RelationSubject.Routine, is RelationSubject.State, is RelationSubject.CustomBlock, is RelationSubject.CustomEvent,
        is RelationSubject.Folder,
        -> emptyMap()
    }
}

/**
 * The key of the usages a delete reports to the AI in its details ([usagesDetails]).
 */
internal const val USAGES = "usages"

internal fun usagesDetails(usages: List<Usage>) = buildJsonObject {
    putJsonArray(USAGES) { usages.forEach { add(it.toString()) } }
}

/**
 * [this] with [usages] before those it reports already.
 */
internal fun Applied.withUsagesFirst(usages: List<Usage>): Applied {
    if (failure != null) return this
    val reported = details?.get(USAGES)?.jsonArray.orEmpty()
    return copy(details = JsonObject(details.orEmpty() + (USAGES to JsonArray(usagesDetails(usages).getValue(USAGES).jsonArray + reported))))
}
