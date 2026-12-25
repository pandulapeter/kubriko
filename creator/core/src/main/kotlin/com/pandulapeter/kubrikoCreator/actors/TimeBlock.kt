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
 * A Block that takes time: the routine it is in ([EventType.isRoutine]) goes on with the Blocks after it only once it is
 * done, so it works only in one, and outside its With Actors sections, which go through their Actors in one frame.
 */
@Serializable
public sealed interface TimeBlock : BlockDefinition {

    @Serializable
    @SerialName("wait")
    @Description("Takes time: the routine goes on with the Blocks after it once the seconds passed, on that frame. Only in a routine (stateRoutine or routine) or a customBlock without a result, outside withActors sections.")
    public data class Wait(
        @Description("How long, in seconds, worked out as the Block starts waiting; 0 waits for the next frame. Not an edge.")
        @SerialName("seconds") val seconds: NumberValue = NumberValue.Fixed(1f),
    ) : TimeBlock

    @Serializable
    @SerialName("waitUntil")
    @Description("Takes time until its condition is true: checked as the routine reaches it, and on every frame after that until it is, when the routine goes on with the Blocks after it, on that frame. Only in a routine (stateRoutine or routine) or a customBlock without a result, outside withActors sections.")
    public data class WaitUntil(
        @Description("What it waits for.")
        @SerialName("condition") override val condition: ConditionDefinition = ConditionDefinition.Chance(),
    ) : TimeBlock, ConditionBlock

    @Serializable
    @SerialName("waitForEvent")
    @Description("Takes time until a custom Event is sent to the type, as one of its customEvent Events would receive it: only one sent after the routine reached the Block counts. Only in a routine (stateRoutine, routine, or beat) or a customBlock without a result, outside withActors sections.")
    public data class WaitForEvent(
        @Description("The custom Event's name.")
        @SerialName("event") val event: String = "",
    ) : TimeBlock

    @Serializable
    @SerialName("repeatForever")
    @Description("Runs the Blocks after it, up to the matching end Block, again and again until the routine ends, going round at most once a frame, so it never keeps a frame from ending. Only in a routine (stateRoutine or routine) or a customBlock without a result, outside withActors sections.")
    public data object RepeatForever : TimeBlock
}
