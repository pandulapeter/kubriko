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
import com.pandulapeter.kubrikoCreator.actors.BlockTypeDefinition
import com.pandulapeter.kubrikoCreator.actors.CustomEventDefinition
import com.pandulapeter.kubrikoCreator.actors.FontFiles
import com.pandulapeter.kubrikoCreator.actors.ManagerTypeDefinition
import com.pandulapeter.kubrikoCreator.actors.PropertyDefinition
import com.pandulapeter.kubrikoCreator.actors.SpriteFiles
import com.pandulapeter.kubrikoCreator.actors.customBlocks
import com.pandulapeter.kubrikoCreator.actors.fixedMusicPaths
import com.pandulapeter.kubrikoCreator.actors.fixedPath
import com.pandulapeter.kubrikoCreator.actors.fixedSoundPaths
import com.pandulapeter.kubrikoCreator.screenplay.PageLinks

/**
 * The usages of the sprite, font, sound, or music file [subject] in Kubriko Creator's model ([ProjectReferences.usagesOf]):
 * the Actor types drawn as it, the Manager types' texts drawn in it, the types whose sound or music Properties start as
 * it, the custom Events ([customEvents]) whose parameters do, the Blocks playing it, the Scenes
 * playing it as their music ([sceneMusic], by the Scene's name), and the Kotlin Blocks and Kotlin UI naming it, which are
 * left as they are.
 */
internal fun resourceUsagesOf(subject: RelationSubject.Resource, types: List<BlockTypeDefinition>, sceneMusic: Map<String, String>, customEvents: List<CustomEventDefinition> = emptyList()): List<Usage> = buildList {
    val isNaming = resourceNaming(subject)
    customEvents.filter { event -> event.parameters.any { (it as? PropertyDefinition.AudioFile)?.initialValue == subject.path } }.forEach { event ->
        add(Usage(UsagePlace.InModel(RelationPlace.CustomEvent(event.name)), RelationKind.STARTS_AS, subject, UsageEffect.STARTING_VALUE_CLEARED))
    }
    types.forEach { type ->
        if (type is ActorTypeDefinition && type.sprite == subject.path) {
            add(Usage(UsagePlace.InModel(RelationPlace.Type(type.name)), RelationKind.DRAWN_AS, subject, UsageEffect.SPRITE_CLEARED))
        }
        if ((type.properties + type.customBlocks.flatMap { it.parameters }).any { (it as? PropertyDefinition.AudioFile)?.initialValue == subject.path }) {
            add(Usage(UsagePlace.InModel(RelationPlace.Type(type.name)), RelationKind.STARTS_AS, subject, UsageEffect.STARTING_VALUE_CLEARED))
        }
        type.events.forEachIndexed { eventIndex, event ->
            event.blocks.forEachIndexed { blockIndex, block ->
                val place = UsagePlace.InModel(RelationPlace.Type(type.name, eventIndex, blockIndex))
                when {
                    block is BlockDefinition.PlaySound && block.sound.fixedPath == subject.path -> add(Usage(place, RelationKind.PLAYS, subject, UsageEffect.BLOCK_REMOVED))
                    block is BlockDefinition.PlayMusic && block.music.fixedPath == subject.path -> add(Usage(place, RelationKind.PLAYS, subject, UsageEffect.BLOCK_REMOVED))
                    block is BlockDefinition.Kotlin && isNaming(block.code) -> add(Usage(place, RelationKind.NAMES_IN_KOTLIN, subject, UsageEffect.KOTLIN_TO_CHANGE))
                    subject.path in block.fixedSoundPaths || subject.path in block.fixedMusicPaths ->
                        add(Usage(place, RelationKind.PLAYS, subject, UsageEffect.VALUE_TO_FIXED))
                }
            }
        }
        (type as? ManagerTypeDefinition)?.texts?.forEachIndexed { textIndex, text ->
            if (text.fontFile == subject.path) add(Usage(UsagePlace.InModel(RelationPlace.Text(type.name, textIndex)), RelationKind.WRITES_IN, subject, UsageEffect.FONT_CLEARED))
        }
        if ((type as? ManagerTypeDefinition)?.kotlinUi?.let(isNaming) == true) {
            add(Usage(UsagePlace.InModel(RelationPlace.KotlinUi(type.name)), RelationKind.NAMES_IN_KOTLIN, subject, UsageEffect.KOTLIN_TO_CHANGE))
        }
    }
    sceneMusic.keys.sorted().filter { sceneMusic[it] == subject.path }.forEach { scene ->
        add(Usage(UsagePlace.InModel(RelationPlace.Scene(scene)), RelationKind.PLAYS, subject, UsageEffect.MUSIC_CLEARED))
    }
}

/**
 * Whether Kotlin code names the sprite, font, sound, or music file [subject]: a sprite or a font by its resource accessor
 * (`Res.drawable.ball`, `Res.font.pixel`), a sound or music by its path in a string (`"files/sounds/hit.wav"`), as the
 * game's code reads them.
 */
internal fun resourceNaming(subject: RelationSubject.Resource): (String) -> Boolean {
    val spriteAccessor = SpriteFiles.accessorOf(subject.path)
    val fontAccessor = FontFiles.accessorOf(subject.path)
    return when {
        spriteAccessor != null -> Regex("\\bdrawable\\s*\\.\\s*" + Regex.escape(spriteAccessor) + "\\b")::containsMatchIn
        fontAccessor != null -> Regex("\\bfont\\s*\\.\\s*" + Regex.escape(fontAccessor) + "\\b")::containsMatchIn
        else ->
        "\"${subject.path}\"".let { quoted -> { text -> quoted in text } }
    }
}

/**
 * The pages among [markdown] (the text of each, by its path from the project's root) showing the image at [path] (from
 * the project's root), each once with how many images of it it has.
 */
internal fun imageUsagesOf(subject: RelationSubject.Resource, path: String, markdown: Map<String, String>): List<Usage> = markdown.keys.sorted().mapNotNull { file ->
    val count = PageLinks.linksOf(markdown.getValue(file)).count { it.isImage && PageLinks.resolve(file, it.destination) == path }
    if (count == 0) null else Usage(UsagePlace.Markdown(file), RelationKind.SHOWS, subject, UsageEffect.IMAGE_COPIED, count)
}
