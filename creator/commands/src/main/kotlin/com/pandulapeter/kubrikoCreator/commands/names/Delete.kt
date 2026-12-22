/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.commands.names

import com.pandulapeter.kubrikoCreator.commands.CommandContext
import com.pandulapeter.kubrikoCreator.commands.Route
import com.pandulapeter.kubrikoCreator.commands.RoutingCommand
import com.pandulapeter.kubrikoCreator.commands.folders.FolderGroup
import com.pandulapeter.kubrikoCreator.schema.Description
import kotlinx.serialization.KSerializer
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

public object Delete : RoutingCommand<Delete.Input> {
    override val name: String = "delete"
    override val description: String = "Deletes something with what needs it: the Blocks, Events, checks, and Scene Actors naming it go or are cleaned up, a type's children get " +
        "what they inherit, and a folder goes with everything in it, all as one step. The result lists what else changed, and the hand-written Kotlin left to change."
    override val inputSerializer: KSerializer<Input> = Input.serializer()

    override fun route(context: CommandContext, input: Input): Route = input.subject.deleteRoute(context)

    @Serializable
    public data class Input(
        @Description(NamedSubject.KIND_DESCRIPTION)
        @SerialName("kind") val kind: NamedSubjectKind,
        @Description(NamedSubject.NAME_DESCRIPTION)
        @SerialName("name") val name: String,
        @Description(NamedSubject.OF_DESCRIPTION)
        @SerialName("of") val of: String? = null,
        @Description(NamedSubject.GROUP_DESCRIPTION)
        @SerialName("group") val group: FolderGroup? = null,
    ) {
        internal val subject get() = NamedSubject(kind, name, of, group)
    }
}
