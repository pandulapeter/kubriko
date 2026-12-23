/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.commands.actorTypes

import com.pandulapeter.kubrikoCreator.actors.ActorTypeDefinition
import com.pandulapeter.kubrikoCreator.commands.CommandContext
import com.pandulapeter.kubrikoCreator.commands.Rejection
import com.pandulapeter.kubrikoCreator.context.rules.ProjectRules

/**
 * Why the family of the Actor type [typeName] can't have [changed], some of its types, as a change would leave them: its types
 * would no longer agree on their custom Blocks, Properties, or states. Only what the change brings counts, so a mistake that is
 * there already stops no other change.
 */
internal fun CommandContext.validateFamilyWith(changed: List<ActorTypeDefinition>, typeName: String): Rejection? = ProjectRules.brokenInFamilyBy(changed, typeName, this).firstOrNull()?.rejection
