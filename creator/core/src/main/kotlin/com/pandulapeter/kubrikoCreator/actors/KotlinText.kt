/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.actors

/**
 * Tells the code of a Kotlin file from its comments and strings ([KotlinScanner]).
 */
public object KotlinText {

    /**
     * [text] with its comments and strings blanked out, each other character being where it was.
     */
    public fun codeOf(text: String): String = codeOf(KotlinScanner(text))

    /**
     * [text] with only its comments blanked out, each other character being where it was.
     *
     * @param isGroovy Whether it is a Groovy file, such as a `build.gradle`.
     */
    public fun withoutComments(text: String, isGroovy: Boolean = false): String = withoutComments(KotlinScanner(text, isGroovy))

    internal fun codeOf(scanner: KotlinScanner): String = scanner.blanked { it != KotlinScanner.CODE && it != KotlinScanner.NAME }

    internal fun withoutComments(scanner: KotlinScanner): String = scanner.blanked { it == KotlinScanner.COMMENT }
}
