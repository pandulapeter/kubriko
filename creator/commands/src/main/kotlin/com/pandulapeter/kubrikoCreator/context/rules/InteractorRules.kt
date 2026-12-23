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

import com.pandulapeter.kubrikoCreator.commands.actorTypes.validateInteractor

/**
 * Which Actor type interacts, and with which key.
 */
internal object InteractorRules : ProjectRule {
    override fun brokenIn(project: RuleProject): Sequence<Broken> =
        project.actorTypes.asSequence().mapNotNull { project.broken(it, " interacts", validateInteractor(it, project.model.actorTypes)) }
}
