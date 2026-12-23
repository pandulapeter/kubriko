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

import com.pandulapeter.kubrikoCreator.commands.actorTypes.customBlockProblemsOf
import com.pandulapeter.kubrikoCreator.commands.actorTypes.hiddenPropertiesOf
import com.pandulapeter.kubrikoCreator.commands.actorTypes.stateProblemsOf

/**
 * What the types of a family have to agree on, said once for each family, at the type that breaks it.
 */
internal object FamilyRules : ProjectRule {
    override fun brokenIn(project: RuleProject): Sequence<Broken> = project.familyRoots.asSequence().flatMap { root ->
        customBlockProblemsOf(project.model.family, root).mapNotNull { (type, rejection) -> project.broken(type, "", rejection) } +
            hiddenPropertiesOf(project.model.family, root, project.model.receivableEvents).mapNotNull { project.broken(it.type, " properties[${it.index}]", it.rejection) } +
            stateProblemsOf(project.model.family, root).mapNotNull { (type, rejection) -> project.broken(type, " states", rejection) }
    }
}
