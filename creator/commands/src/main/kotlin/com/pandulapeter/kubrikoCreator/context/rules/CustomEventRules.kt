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

import com.pandulapeter.kubrikoCreator.actors.DefinitionKinds
import com.pandulapeter.kubrikoCreator.commands.actorTypes.validateParameters

/**
 * What the custom Events give whoever receives them. A parameter that would hide something of a type receiving it is said of
 * that type.
 */
internal object CustomEventRules : ProjectRule {
    override fun brokenIn(project: RuleProject): Sequence<Broken> = project.model.customEvents.asSequence().filter { it.parameters.isNotEmpty() }.mapNotNull { event ->
        validateParameters(event.parameters, project.scopeOfCustomEvent(event.name))?.let { Broken(DefinitionKinds.CUSTOM_EVENTS.locationOf(event), " parameters", it) }
    }
}
