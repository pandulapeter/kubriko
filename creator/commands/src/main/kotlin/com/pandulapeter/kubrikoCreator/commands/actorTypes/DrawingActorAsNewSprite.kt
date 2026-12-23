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

import com.pandulapeter.kubrikoCreator.commands.Invocation
import com.pandulapeter.kubrikoCreator.commands.RescanFiles
import com.pandulapeter.kubrikoCreator.commands.asOneStep

/**
 * [making], which make sprites, and drawing [actorType] as the one of them at [sprite], as one step to undo.
 */
public fun drawingActorAsNewSprite(actorType: String, sprite: String, making: List<Invocation<*>>): Invocation<*> =
    asOneStep(making + Invocation(RescanFiles, Unit) + Invocation(SetAppearance, SetAppearance.Input(actorType, sprite = sprite)))
