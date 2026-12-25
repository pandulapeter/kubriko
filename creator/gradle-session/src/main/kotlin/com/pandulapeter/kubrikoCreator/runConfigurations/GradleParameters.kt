/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.runConfigurations

/**
 * What a Gradle run configuration of IntelliJ's passes to Gradle, as far as Kubriko Creator can pass it on.
 */
internal object GradleParameters {
    private val propertyFlags = setOf("-P", "-D")

    /**
     * What only changes what Gradle prints, which is Kubriko Creator's own business.
     */
    private val outputFlags = setOf("-q", "--quiet", "-w", "--warn", "-i", "--info", "-d", "--debug", "-s", "--stacktrace", "-S", "--full-stacktrace")
    private val outputOptions = listOf("--console=", "--warning-mode=")

    /**
     * The properties [parameters] sets, with the folder of the project at [projectPath] in place of what IntelliJ writes for it, or
     * null if it asks for anything else, which would start something else than its name says once left out.
     */
    fun propertiesIn(parameters: String, projectPath: String): List<String>? {
        val expanded = parameters.replace(PROJECT_FOLDER, projectPath)
        if (macro.containsMatchIn(expanded)) return null
        val words = wordsIn(expanded).iterator()
        val properties = mutableListOf<String>()
        while (words.hasNext()) {
            val word = words.next()
            when {
                word in propertyFlags -> properties += word + if (words.hasNext()) words.next() else return null
                propertyFlags.any(word::startsWith) -> properties += word
                word !in outputFlags && outputOptions.none(word::startsWith) -> return null
            }
        }
        return properties
    }

    /**
     * The words of [text], split at its spaces but for those between quotes, as IntelliJ does it.
     */
    private fun wordsIn(text: String): List<String> = buildList {
        val word = StringBuilder()
        var isStarted = false
        var isQuoted = false
        fun end() {
            if (isStarted) add(word.toString())
            word.clear()
            isStarted = false
        }
        var index = 0
        while (index < text.length) {
            val character = text[index++]
            when {
                character == '\\' && text.getOrNull(index) == '"' -> word.append(text[index++])
                character == '"' -> isQuoted = !isQuoted
                character.isWhitespace() && !isQuoted -> {
                    end()
                    continue
                }
                else -> word.append(character)
            }
            isStarted = true
        }
        end()
    }

    const val PROJECT_FOLDER = "\$PROJECT_DIR\$"

    /**
     * What IntelliJ puts a value of its own in place of (`$USER_HOME$`, `$Prompt$`).
     */
    private val macro = Regex("""\$\w+\$""")
}
