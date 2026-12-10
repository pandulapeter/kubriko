/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.template

/**
 * Template version 15: the desktop installers and the app were named after the game as it is, which jpackage can't do on
 * Windows or macOS once the name holds a character their file names refuse ("Space: The Return"), so the build names them
 * after it with those characters turned into spaces, the window title and the web page keeping the name as it is. A
 * build file that names them in another way counts as done, since that is the user's own.
 */
internal object InstallerNameUpgrade {
    private const val VERSION = 15
    private const val NAME_LINE = "    packageName = gameName.get()"

    /**
     * How the template's build file names the installers now.
     */
    const val SAFE_NAME_LINE = """    packageName = gameName.get().replace(Regex("[\\\\/:*?\"<>|]"), " ").replace(Regex(" +"), " ").trim().trimEnd('.', ' ').ifEmpty { rootProject.name }"""

    /**
     * This version's step of the game's build file.
     */
    object BuildFileStep : TemplateStep {
        override val version = VERSION

        override fun isDone(text: String, context: TemplateContext) = text.lines().none { it == NAME_LINE }

        override fun change(text: String, context: TemplateContext) = text.lines().takeIf { lines -> lines.count { it == NAME_LINE } == 1 }
            ?.joinToString("\n") { if (it == NAME_LINE) SAFE_NAME_LINE else it }
    }
}
