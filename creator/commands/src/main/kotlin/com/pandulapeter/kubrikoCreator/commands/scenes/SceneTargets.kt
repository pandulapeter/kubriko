/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.commands.scenes

import com.pandulapeter.kubrikoCreator.commands.CommandTarget

/**
 * All there is of the Scenes called [names]: their files, and their descriptions, which are elsewhere.
 */
internal fun sceneTargets(vararg names: String): Set<CommandTarget> = names.flatMapTo(LinkedHashSet<CommandTarget>()) { listOf(CommandTarget.Scene(it), CommandTarget.SceneDescription(it)) }
