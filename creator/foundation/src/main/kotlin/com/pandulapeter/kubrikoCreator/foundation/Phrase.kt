/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.foundation

/**
 * A text put together from others, as a condition's sentence is from what it compares: each [DomainText] in it is written in
 * the language of whoever reads it, its names as they are.
 */
public sealed interface Phrase {

    /**
     * A name, a number, or a text of the project's own, the same in every language.
     */
    public data class Name(val text: String) : Phrase

    /**
     * [text] with [arguments] put into its placeholders.
     */
    public data class Of(val text: DomainText, val arguments: List<Phrase>) : Phrase {
        public constructor(text: DomainText, vararg arguments: Phrase) : this(text, arguments.toList())
    }

    /**
     * [parts] one after another as they are, the words between them bringing their own spaces, as in a sentence the user wrote.
     */
    public data class Joined(val parts: List<Phrase>) : Phrase
}

/**
 * [this] phrase in English.
 */
public val Phrase.english: String
    get() = when (this) {
        is Phrase.Name -> text
        is Phrase.Of -> text.englishWith(arguments.map { it.english })
        is Phrase.Joined -> parts.joinToString("") { it.english }
    }
