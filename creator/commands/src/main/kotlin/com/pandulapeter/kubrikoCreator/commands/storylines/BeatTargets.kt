/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.commands.storylines

import com.pandulapeter.kubrikoCreator.actors.Storylines
import com.pandulapeter.kubrikoCreator.commands.CommandContext
import com.pandulapeter.kubrikoCreator.commands.CommandTarget

/**
 * The storyline [beat] is of, at the beat, or null if there is no such beat.
 */
internal fun CommandContext.targetOfBeat(beat: String): CommandTarget? = Storylines.storylineOf(beat, model.managerTypes)?.let { storyline ->
    CommandTarget.BlockType(storyline, eventIndex = model.managerTypes.first { it.name == storyline }.events.indexOfFirst { it.trigger.beat == beat })
}
