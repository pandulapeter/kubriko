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
 * A Block that moves the Actor towards a place ([PlaceValue]) at a speed, taking time as it goes, through the one movement
 * step every such Block shares. It moves the Actor through its velocity, which it sets on every frame it moves and clears once
 * it stops, or once its routine stopped running it.
 */
@Serializable
public sealed interface MovingBlock : TimeBlock {
    public val place: PlaceValue
    public val speed: NumberValue

    @Serializable
    @SerialName("walkTo")
    @Description("Takes time: moves the Actor straight towards a place at a speed until it is there, stopping it there, when the routine goes on with the Blocks after it on the next frame. A place that is an Actor is followed as it moves; once it is removed, or where there is none, the routine goes on at once. It sets the velocity on each frame it moves, and clears it once the routine no longer runs it. Only in a routine (stateRoutine or routine) or a customBlock without a result of an Actor type, outside withActors sections.")
    public data class WalkTo(
        @Description("Where it goes.")
        @SerialName("place") override val place: PlaceValue = PlaceValue.Point(),
        @Description("The speed, in scene units per second, worked out on each frame; with 0 or less it stands still until it rises. Not an edge.")
        @SerialName("speed") override val speed: NumberValue = NumberValue.Fixed(150f),
    ) : MovingBlock
}
