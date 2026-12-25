/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.actors

import com.pandulapeter.kubrikoCreator.schema.Description
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * A Block choosing what a storyline goes on with once the beat it is in is over ([EventType.BEAT]), which it ends at once.
 */
@Serializable
public sealed interface StoryBlock : BlockDefinition {

    @Serializable
    @SerialName("goToBeat")
    @Description("Ends the beat it is in and goes on with another beat of its storyline, rather than with the one after it, on the next frame. Put it in an if section to branch the story. Only in a beat, outside withActors sections.")
    public data class GoToBeat(
        @Description("The beat, by its name.")
        @SerialName("beat") val beat: String = "",
    ) : StoryBlock

    @Serializable
    @SerialName("endStory")
    @Description("Ends the beat it is in and its storyline with it: no beat after it starts. Only in a beat, outside withActors sections.")
    public data object EndStory : StoryBlock
}
