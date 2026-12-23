/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.testing

import com.pandulapeter.kubrikoCreator.actors.CustomEventDefinition
import com.pandulapeter.kubrikoCreator.actors.DefinitionKinds
import com.pandulapeter.kubrikoCreator.actors.store.BlockTypes
import com.pandulapeter.kubrikoCreator.foundation.EditorMutation

/**
 * Adds the custom Event [event], or replaces the one of its name.
 */
@EditorMutation
public fun BlockTypes.putCustomEvent(event: CustomEventDefinition): Unit = replaceDefinitions(DefinitionKinds.CUSTOM_EVENTS, put = listOf(event))
