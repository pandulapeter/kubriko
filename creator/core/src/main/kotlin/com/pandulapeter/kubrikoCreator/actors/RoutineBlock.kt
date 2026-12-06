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
 * A Block that starts or stops one of the type's routines ([EventType.ROUTINE]), which it names until it is renamed or
 * deleted; empty until one is chosen.
 */
@Serializable
public sealed interface RoutineBlock : BlockDefinition {
    public val routine: String

    @Serializable
    @SerialName("startRoutine")
    @Description("Starts one of the type's routines (routine Events), which runs from its first Block when the routines next run (each frame after the everyFrame Events): on this frame when an Event before them started it, and on the next when a routine did. One that is running goes on where it is unless restarts. Anywhere, routines too.")
    public data class StartRoutine(
        @Description("The routine, one of the type's (its family's too).")
        @SerialName("routine") override val routine: String = "",
        @Description("Whether a routine that is running starts again from its first Block.")
        @SerialName("restarts") val restarts: Boolean = false,
    ) : RoutineBlock

    @Serializable
    @SerialName("stopRoutine")
    @Description("Stops one of the type's routines (routine Events) if it is running: the Blocks up to its next one that takes time still run when it stops itself. Anywhere, routines too.")
    public data class StopRoutine(
        @Description("The routine, one of the type's (its family's too).")
        @SerialName("routine") override val routine: String = "",
    ) : RoutineBlock
}

/**
 * [this] Block naming [routine] instead.
 */
public fun RoutineBlock.withRoutine(routine: String): RoutineBlock = when (this) {
    is RoutineBlock.StartRoutine -> copy(routine = routine)
    is RoutineBlock.StopRoutine -> copy(routine = routine)
}
