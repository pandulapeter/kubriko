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

import com.pandulapeter.kubrikoCreator.actors.FontFiles
import com.pandulapeter.kubrikoCreator.actors.SpriteFiles
import com.pandulapeter.kubrikoCreator.screenplay.PageLinks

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
