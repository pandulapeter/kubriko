/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.context.rules

import com.pandulapeter.kubrikoCreator.actors.ManagerTypeDefinition
import com.pandulapeter.kubrikoCreator.commands.actorTypes.validateFontAmong
import com.pandulapeter.kubrikoCreator.commands.actorTypes.validateText

/**
 * The texts a Manager type draws on the screen.
 */
internal object TextRules : ProjectRule {
    override fun brokenIn(project: RuleProject): Sequence<Broken> = project.types.asSequence().filterIsInstance<ManagerTypeDefinition>().filter { it.texts.isNotEmpty() }.flatMap { type ->
        val scope = project.scopeOf(type)
        type.texts.mapIndexedNotNull { index, text ->
            project.broken(type, " texts[$index]", validateText(text, scope) ?: text.fontFile?.let { validateFontAmong(it, project.surroundings.fonts) })
        }
    }
}
