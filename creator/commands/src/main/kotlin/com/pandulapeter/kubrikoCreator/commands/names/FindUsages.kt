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
import com.pandulapeter.kubrikoCreator.commands.CommandOutcome
import com.pandulapeter.kubrikoCreator.commands.LookupProblem
import com.pandulapeter.kubrikoCreator.commands.ReadCommand
import com.pandulapeter.kubrikoCreator.commands.Route
import com.pandulapeter.kubrikoCreator.commands.folders.FolderGroup
import com.pandulapeter.kubrikoCreator.commands.usagesOf
import com.pandulapeter.kubrikoCreator.context.RelationSubject
import com.pandulapeter.kubrikoCreator.context.findUsages
import com.pandulapeter.kubrikoCreator.schema.Description
import kotlinx.serialization.KSerializer
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonPrimitive

public object FindUsages : ReadCommand<FindUsages.Input> {
    override val name: String = "find_usages"
    override val description: String = "Lists every place that names something: Events, Blocks, checks, texts, Scenes, Kotlin, and pages."
    override val inputSerializer: KSerializer<Input> = Input.serializer()

    override suspend fun read(context: CommandContext, input: Input): CommandOutcome {
        val subject = input.subject.whereItIsDeclared(context)
        val invocation = when (val route = subject.deleteRoute(context)) {
            is Route.To -> route.invocation
            is Route.Refused -> return CommandOutcome.Rejected(route.rejection)
        }
        // Only whether it is there counts: what may not be deleted has usages too.
        invocation.validate(context)?.takeIf { it.reason is LookupProblem }?.let { return CommandOutcome.Rejected(it) }
        val named = invocation.deletedSubject ?: RelationSubject.Routine(subject.owner, subject.name)
        val usages = if (named is RelationSubject.Folder) context.usagesOf(named) else context.findUsages(named)
        return CommandOutcome.Success(JsonArray(usages.map { JsonPrimitive(it.reference) }))
    }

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
