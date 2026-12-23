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

/**
 * Every rule about a project's content, in the order a command says them.
 */
internal object ProjectRules {
    private val all: List<ProjectRule> = listOf(TypeRules, PropertyRules, EventRules, FamilyRules, InteractorRules, TextRules, StateRules, CustomEventRules, SceneRules)

    /**
     * What [project] breaks, worked out as it is asked for.
     */
    fun brokenIn(project: RuleProject): Sequence<Broken> = all.asSequence().flatMap { it.brokenIn(project) }
}
