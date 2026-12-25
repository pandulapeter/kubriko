/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.code

/**
 * The language of a text file of the project, as far as the code editor tells them apart.
 *
 * @param lineComment What starts a comment that ends with its line, or null for a language without one.
 */
public enum class CodeLanguage(
    public val lineComment: String?,
) {
    KOTLIN("//"),
    GROOVY("//"),
    SWIFT("//"),
    SHADER("//"),
    JSON(null),
    XML(null),
    PROPERTIES("#"),
    TOML("#"),

    /**
     * Xcode's build settings, whose `#` starts a directive rather than a comment.
     */
    XCCONFIG("//"),
    PLAIN(null),
    ;

    public companion object {
        private val byExtension = mapOf(
            "kt" to KOTLIN,
            "kts" to KOTLIN,
            "gradle" to GROOVY,
            "groovy" to GROOVY,
            "swift" to SWIFT,
            "agsl" to SHADER,
            "sksl" to SHADER,
            "glsl" to SHADER,
            "vert" to SHADER,
            "frag" to SHADER,
            "json" to JSON,
            "xml" to XML,
            "svg" to XML,
            "html" to XML,
            "plist" to XML,
            "storyboard" to XML,
            "entitlements" to XML,
            "properties" to PROPERTIES,
            "xcconfig" to XCCONFIG,
            "editorconfig" to PROPERTIES,
            "gitignore" to PROPERTIES,
            "gitattributes" to PROPERTIES,
            "toml" to TOML,
            "yml" to PLAIN,
            "yaml" to PLAIN,
            "pro" to PLAIN,
            "txt" to PLAIN,
            "csv" to PLAIN,
            "css" to PLAIN,
            "js" to PLAIN,
            "mjs" to PLAIN,
            "java" to PLAIN,
            "sh" to PLAIN,
            "bat" to PLAIN,
        )

        /**
         * The language of the file at [path], told by its name, or null for one that isn't known to be text.
         */
        public fun of(path: String): CodeLanguage? = byExtension[path.substringAfterLast('/').substringAfterLast('.', "").lowercase()]
    }
}
