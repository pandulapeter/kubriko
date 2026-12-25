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

import com.pandulapeter.kubrikoCreator.actors.ActorTypeFamily
import com.pandulapeter.kubrikoCreator.actors.AudioFiles
import com.pandulapeter.kubrikoCreator.actors.BlockTypeDefinition
import com.pandulapeter.kubrikoCreator.actors.Conversations
import com.pandulapeter.kubrikoCreator.actors.KotlinWord
import com.pandulapeter.kubrikoCreator.actors.NameRole
import com.pandulapeter.kubrikoCreator.actors.NamedKind
import com.pandulapeter.kubrikoCreator.actors.Storylines
import com.pandulapeter.kubrikoCreator.actors.customBlocks
import com.pandulapeter.kubrikoCreator.actors.routinesReachedBy
import com.pandulapeter.kubrikoCreator.screenplay.PageNaming

/**
 * Blocks, Events, placeholders, parents, and Scenes' music naming an Actor type, a Scene, a Property, a state, or an audio file
 * that doesn't exist: what is left of a thing deleted outside Kubriko Creator (a file deleted in a terminal, a git checkout), since
 * deleting it in Kubriko Creator cleans those up. Each finding is about the type holding the reference, at its place.
 */
internal object MissingReferenceChecks {

    /**
     * @param audioFiles The project's sounds and music, or null if they aren't known, which leaves the play Blocks and
     *   the Scenes' music out.
     * @param sceneMusic The music each Scene plays, by the Scene's name ([SceneCounts.music]).
     * @param sceneSavedAudio The sounds and music the Scenes save for sound and music Properties ([SceneCounts.savedAudio]),
     *   each checked against the files of its kind.
     * @param spriteAndFontPaths The sprites and fonts there are, by their paths from `composeResources`, or null if they aren't
     *   known, so they aren't checked.
     * @param pageNames The screenplay's pages, or null while they aren't known.
     */
    fun of(
        types: List<BlockTypeDefinition>,
        relations: ProjectRelations,
        sceneNames: Collection<String>,
        audioFiles: AudioFiles? = null,
        sceneMusic: Map<String, String> = emptyMap(),
        sceneSavedAudio: Map<String, SavedAudio> = emptyMap(),
        spriteAndFontPaths: Collection<String>? = null,
        pageNames: Collection<String>? = null,
    ): List<HealthFinding> {
        val typeNames = types.mapTo(HashSet()) { it.name }
        val declared = types.associate { type -> type.name to type.properties.mapTo(HashSet()) { it.name } }
        val customBlocks = types.associate { type -> type.name to type.customBlocks.mapNotNullTo(HashSet()) { it.name } }
        val conversations = types.filter { it.name == Conversations.TYPE_NAME }.flatMapTo(HashSet()) { type -> type.events.mapNotNull { it.name } }
        val beats = Storylines.beatNamesOf(types).toHashSet()
        val scenes = sceneNames.toHashSet()
        val routines = routinesReachedBy(types, relations.family)
        val missingRelations = relations.all.filter { relation ->
            when (val subject = relation.subject) {
                is RelationSubject.Type -> relation.kind != RelationKind.PLACES && relation.kind != RelationKind.NAMES_IN_KOTLIN && subject.name !in typeNames
                is RelationSubject.Scene -> subject.name !in scenes
                is RelationSubject.Property -> declared[subject.owner]?.contains(subject.name) != true
                is RelationSubject.CustomBlock -> if (subject.owner == KotlinWord.OWNER) !relations.canCallWord(relation.place, subject.name) else customBlocks[subject.owner]?.contains(subject.name) != true
                is RelationSubject.CustomEvent -> !relations.canReceive(relation.place, subject.name)
                is RelationSubject.Beat -> subject.name !in beats
                is RelationSubject.Conversation -> subject.name !in conversations
                is RelationSubject.CastMember, is RelationSubject.Page, is RelationSubject.Image, is RelationSubject.Resource, is RelationSubject.Timer, is RelationSubject.Routine, is RelationSubject.State, is RelationSubject.Folder -> false
            }
        }.map { finding(it.place, relations.missingNameOf(it.subject)) }
        val missingSceneMusic = audioFiles?.let { files ->
            sceneMusic.filterValues { it !in files.music }.map { (scene, music) -> finding(RelationPlace.Scene(scene), music) } +
                sceneSavedAudio.flatMap { (scene, saved) ->
                    (saved.sounds.filter { it !in files.sounds } + saved.music.filter { it !in files.music }).map { finding(RelationPlace.Scene(scene), it) }
                }
        }.orEmpty()
        return (missingRelations + relations.names.sortedWith(compareBy(relations.placeOrder, NamedPlace::place).thenBy { it.use.owner != null }).mapNotNull { named -> missingNameOf(named, relations.family, routines, audioFiles, spriteAndFontPaths, pageNames)?.let { finding(named.place, it) } } + missingSceneMusic).distinct()
    }

    /**
     * What [named] names of the kinds only the names themselves tell: a state the line of its Actor type, there itself, doesn't
     * have, the other Actor's with its type, a routine a Block of its type can't reach ([routines], by the type), a sound or music file that isn't among [audioFiles], a sprite or font that isn't among [spriteAndFontPaths], and a page that isn't among [pageNames]. Null when it is there.
     */
    private fun missingNameOf(named: NamedPlace, family: ActorTypeFamily, routines: Map<String, Set<String>>, audioFiles: AudioFiles?, spriteAndFontPaths: Collection<String>?, pageNames: Collection<String>?): String? = when (named.use.kind) {
        NamedKind.STATE -> {
            val owner = named.use.owner?.let { family.actorTypeOf(it) ?: it } ?: named.typeName
            if (family.definitionOf(owner) == null || named.use.name in family.statesOf(owner)) null else listOfNotNull(named.use.owner, named.use.name).joinToString(".")
        }
        NamedKind.ROUTINE -> named.use.name.takeIf { named.use.role == NameRole.CONTROLS && it !in routines[named.typeName].orEmpty() }
        NamedKind.SPRITE, NamedKind.FONT -> named.use.name.takeIf { spriteAndFontPaths != null && it !in spriteAndFontPaths }
        NamedKind.PAGE -> "${PageNaming.FOLDER}/${named.use.name}.${PageNaming.EXTENSION}".takeIf { pageNames != null && named.use.name !in pageNames }
        NamedKind.SOUND -> named.use.name.takeIf { audioFiles != null && it !in audioFiles.sounds }
        NamedKind.MUSIC -> named.use.name.takeIf { audioFiles != null && it !in audioFiles.music }
        else -> null
    }

    private fun finding(place: RelationPlace, missing: String) = HealthFinding(HealthFinding.Kind.REFERENCE_MISSING, place.owner, detail = place.toString(), usage = missing, place = place)
}
