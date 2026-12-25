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
import kotlinx.serialization.EncodeDefault
import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.Transient

/**
 * One of the project's custom Events ([CustomEvents]): something a Send Block tells every type that reacts to it with a
 * customEvent Event, so the sender needn't know who listens.
 *
 * @param name Its name, a type name ([CustomEventNaming]), since it shares the generated package with the types.
 * @param description What it means in the game, in one line.
 * @param parameters The values every Send gives it, each with the value a Send leaving it out gives; the receiving Events'
 *   Blocks read them as they read the type's Properties. Left out of the file while empty.
 * @param hasSender Whether only an Actor sends it, which its receiving Events then reach as the other Actor. Left out of
 *   the file while false.
 * @param folder The folder it is in, as a path of folder names (`combat/bosses`), empty for none. Kept as where its file is,
 *   not in the file.
 */
@OptIn(ExperimentalSerializationApi::class)
@Serializable
@Description("A custom Event of the project: sent by sendEvent Blocks, received by every type with a customEvent Event naming it.")
public data class CustomEventDefinition(
    @Description("Its name, like an Actor type's: PlayerDied.")
    @SerialName("name") val name: String,
    @Description("What it means in the game, in one short line.")
    @SerialName("description") val description: String? = null,
    @Description("The values each send gives it (number, text, toggle, color, actorType, sound, music, scene, or key), read by the receiving Events' Blocks like Properties; a send leaving one out gives its initialValue.")
    @EncodeDefault(EncodeDefault.Mode.NEVER)
    @SerialName("parameters") val parameters: List<PropertyDefinition> = emptyList(),
    @Description("Whether only an Actor type sends it, whose Actor the receiving Events then reach as the other Actor.")
    @EncodeDefault(EncodeDefault.Mode.NEVER)
    @SerialName("hasSender") val hasSender: Boolean = false,
    @Transient val folder: String = "",
)
