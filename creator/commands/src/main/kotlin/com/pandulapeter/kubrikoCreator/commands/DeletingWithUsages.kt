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

import com.pandulapeter.kubrikoCreator.actors.BlockTypeDefinition
import com.pandulapeter.kubrikoCreator.actors.DefinitionSets
import com.pandulapeter.kubrikoCreator.commands.actorTypes.actorTypeReferenceProperties
import com.pandulapeter.kubrikoCreator.commands.folders.folderUsagesOf
import com.pandulapeter.kubrikoCreator.commands.resources.scenesWithAudioReplaced
import com.pandulapeter.kubrikoCreator.commands.scenes.sceneTextOf
import com.pandulapeter.kubrikoCreator.commands.screenplay.KeepPageImages
import com.pandulapeter.kubrikoCreator.commands.screenplay.UnlinkMentions
import com.pandulapeter.kubrikoCreator.context.InheritanceAfterDeleting
import com.pandulapeter.kubrikoCreator.context.ProjectReferences
import com.pandulapeter.kubrikoCreator.context.RelationKind
import com.pandulapeter.kubrikoCreator.context.RelationPlace
import com.pandulapeter.kubrikoCreator.context.RelationSubject
import com.pandulapeter.kubrikoCreator.context.Usage
import com.pandulapeter.kubrikoCreator.context.UsageEffect
import com.pandulapeter.kubrikoCreator.context.UsagePlace
import com.pandulapeter.kubrikoCreator.context.projectReferences
import com.pandulapeter.kubrikoCreator.scenes.SceneDocument
import com.pandulapeter.kubrikoCreator.screenplay.PageNaming
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.add
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.putJsonArray
import java.io.File

/**
 * [deleteWithUsages] of [subject] alone, by applying [delete] (none for a Timer, which is only what refers to it; for a
 * state, taking it out of the types declaring it).
 */
internal suspend fun CommandContext.deleteWithUsages(subject: RelationSubject, delete: Invocation<*>?): Applied = deleteWithUsages(listOf(subject), listOfNotNull(delete))

/**
 * Deletes [subjects] together by applying [deletes], which delete only them, after cleaning up what Kubriko Creator owns
 * that refers to them from outside ([ProjectReferences]): the Actors of their types leave every Scene, Blocks and Events
 * that only mean something with them are removed, placeholders of their Properties become text, and so do the pages'
 * mentions of them; a sprite's Actor types are drawn as their shapes, a music's Scenes play none, the pages showing a
 * sprite show a copy of it kept next to them, and what inherits from a deleted Actor type is given what it inherited. Each
 * type, Scene, and page is changed once, however many of [subjects] it refers to, and saved games never take what they have
 * of [subjects] for something new of the same name ([DeleteInSavedGames]). All of it is one step, undone together,
 * and the AI hears every usage and what happened to it, Kotlin left to change included.
 */
internal suspend fun CommandContext.deleteWithUsages(subjects: List<RelationSubject>, deletes: List<Invocation<*>>): Applied {
    val inheritance = inheritanceAfterDeleting(subjects)
    val references = projectReferences(subjects, inheritance.projectAfter)
    val usages = usagesOutside(subjects, references)
    val mentionedPaths = subjects.indices.associate { subjects[it] to references[it].mentionedPath }
    fun pagesWith(effect: UsageEffect) = usages.filter { it.effect == effect }
        .groupBy({ (it.place as UsagePlace.Markdown).path }, { checkNotNull(mentionedPaths[it.subject]) })
    val savesGames = savesGames()
    val parts = buildList {
        scenesWithout(subjects, usages, inheritance.projectAfter.types).takeIf { it.isNotEmpty() }?.let { add(Invocation(ReplaceScenes, ReplaceScenes.Input(it))) }
        val cleanedUp = references.firstOrNull()?.typesAfterDeleting(usages).orEmpty().associateBy { it.name }
        val changedTypes = inheritance.heirsAfter.filter { it.name !in cleanedUp } + cleanedUp.values
        changedTypes.takeIf { it.isNotEmpty() }?.let { add(Invocation(ReplaceTypes, ReplaceTypes.Input(it))) }
        references.firstOrNull()?.definitionsAfterDeleting(usages)?.takeIf { it != DefinitionSets.EMPTY }?.let { add(Invocation(ReplaceDefinitions, ReplaceDefinitions.Input(put = it))) }
        addAll(deletes)
        pagesWith(UsageEffect.MENTION_TO_TEXT).takeIf { it.isNotEmpty() }?.let { add(Invocation(UnlinkMentions, UnlinkMentions.Input(it))) }
        pagesWith(UsageEffect.IMAGE_COPIED).takeIf { it.isNotEmpty() }?.let { showing ->
            val images = withContext(ioDispatcher) { showing.values.flatten().distinct().associateWith { File(project.rootDirectory, it).readBytes() } }
            add(Invocation(KeepPageImages, KeepPageImages.Input(images, showing)))
        }
        subjects.filterNot { isStillInherited(it) }.mapNotNull(DeleteInSavedGames.Thing::of).takeIf { it.isNotEmpty() && savesGames }?.let { add(Invocation(DeleteInSavedGames, DeleteInSavedGames.Input(it))) }
    }
    val applied = parts.singleOrNull()?.apply(this) ?: CompositeCommand.apply(this, CompositeCommand.Input(parts))
    if (applied.failure != null) return applied
    val details = applied.details.orEmpty()
    // A file that stopped mentioning one since the usages were read was left as it was for it, so it isn't reported either.
    val unlinked = details[UnlinkMentions.UNLINKED]?.jsonObject.orEmpty()
    fun isUnlinked(usage: Usage) = unlinked[(usage.place as UsagePlace.Markdown).path]?.jsonArray.orEmpty().any { it.jsonPrimitive.content == mentionedPaths[usage.subject] }
    val reported = inheritance.usages + references.firstOrNull()?.usagesAfterDeleting(usages).orEmpty().filter { it.effect != UsageEffect.MENTION_TO_TEXT || isUnlinked(it) }
    val kept = details - UnlinkMentions.UNLINKED
    return applied.copy(details = if (reported.isEmpty()) kept.takeIf { it.isNotEmpty() }?.let(::JsonObject) else JsonObject(kept + usagesDetails(reported)))
}

/**
 * What deleting [subject] would do to each of its usages, as [deleteWithUsages] would make it, for the confirmation.
 */
internal suspend fun CommandContext.usagesOf(subject: RelationSubject): List<Usage> = when {
    subject is RelationSubject.Folder -> folderUsagesOf(subject)
    else -> usagesOfDeleting(listOf(subject))
}

/**
 * What deleting [subjects] together does to each usage of them outside themselves, where it is now.
 */
internal suspend fun CommandContext.usagesOfDeleting(subjects: List<RelationSubject>): List<Usage> {
    val inheritance = inheritanceAfterDeleting(subjects)
    return inheritance.usages + usagesOutside(subjects, projectReferences(subjects, inheritance.projectNow)).map(inheritance::whereItIsNow).distinct()
}

internal fun CommandContext.inheritanceAfterDeleting(subjects: List<RelationSubject>) =
    InheritanceAfterDeleting(model, subjects.filterIsInstance<RelationSubject.Type>().mapTo(HashSet()) { it.name })

/**
 * The usages of [subjects], whose [references] these are, outside all of them. What inherits from them is for
 * [InheritanceAfterDeleting] to say, and a Property that is still there once it is deleted has none.
 */
private fun CommandContext.usagesOutside(subjects: List<RelationSubject>, references: List<ProjectReferences>): List<Usage> {
    val deleted = subjects.toSet()
    return subjects.indices
        .filterNot { isStillInherited(subjects[it]) }
        .flatMap { index -> references[index].usagesOfDeleting(subjects[index]) }
        .filterNot { usage -> usage.kind == RelationKind.INHERITS_FROM || usage.ownerOrNull() in deleted }
        .distinct()
}

private fun Usage.ownerOrNull(): RelationSubject? = when (val place = place) {
    is UsagePlace.InModel -> place.place.owner
    is UsagePlace.Markdown -> PageNaming.nameOf(place.path)?.let(RelationSubject::Page)
    is UsagePlace.KotlinFile, is UsagePlace.TextFile, is UsagePlace.ResourceFile, UsagePlace.GameSettings -> null
}

/**
 * Whether [subject] is a Property its type only declares again, to start it as something else: once deleted, it is the
 * inherited one, which everything that refers to it then means.
 */
private fun CommandContext.isStillInherited(subject: RelationSubject): Boolean {
    if (subject !is RelationSubject.Property) return false
    val family = model.family
    return family.parentOf(subject.owner)?.let(family::propertiesOf).orEmpty().any { it.name == subject.name }
}

/**
 * The Scenes [usages] say deleting [subjects] changes, as it leaves them.
 *
 * @param types The project's types, what inherits from the deleted ones given what it inherited.
 */
private suspend fun CommandContext.scenesWithout(subjects: List<RelationSubject>, usages: List<Usage>, types: List<BlockTypeDefinition>): Map<String, String> {
    val scenesChanged = usages.filter { it.effect in EFFECTS_ON_SCENES }.mapNotNull { ((it.place as? UsagePlace.InModel)?.place as? RelationPlace.Scene)?.name }.distinct()
    if (scenesChanged.isEmpty()) return emptyMap()
    val typeNames = subjects.mapNotNullTo(HashSet()) { (it as? RelationSubject.Type)?.name ?: (it as? RelationSubject.CastMember)?.name }
    return withContext(ioDispatcher) {
        if (typeNames.isEmpty()) return@withContext scenesWithAudioReplaced(scenesChanged, subjects.filterIsInstance<RelationSubject.Resource>().associate { it.path to "" })
        val references = actorTypeReferenceProperties(types)
        val cleared = typeNames.associateWith { "" }
        scenesChanged.associateWith { scene ->
            sceneTextOf(
                scene,
                checkNotNull(scenes.actors(scene)).filter { it.typeId !in typeNames && SceneDocument.castMemberOf(it.state) !in typeNames }.map { actor ->
                    val names = references[actor.typeId] ?: return@map actor
                    SceneDocument.withReferencesReplaced(actor.state, names, cleared)?.let { actor.copy(state = it) } ?: actor
                },
            )
        }
    }
}

private val EFFECTS_ON_SCENES = setOf(UsageEffect.ACTORS_REMOVED, UsageEffect.SCENE_VALUES_REMOVED, UsageEffect.SAVED_REFERENCE_CLEARED, UsageEffect.MUSIC_CLEARED)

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
    if (failure != null || usages.isEmpty()) return this
    val reported = details?.get(USAGES)?.jsonArray.orEmpty()
    return copy(details = JsonObject(details.orEmpty() + (USAGES to JsonArray(usagesDetails(usages).getValue(USAGES).jsonArray + reported))))
}
