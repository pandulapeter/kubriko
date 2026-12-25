/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.ui.cast

import com.pandulapeter.kubrikoCreator.actors.ActorTypeFamily
import com.pandulapeter.kubrikoCreator.actors.CastMemberDefinition
import com.pandulapeter.kubrikoCreator.actors.PropertyDefinition

/**
 * A Property of a member of the cast's Actor type, with the value the member has, its own or the type's.
 */
internal data class MemberProperty(
    val property: PropertyDefinition,
    val isOwn: Boolean,
)

/**
 * The Properties [member] has by its type in [family], each with the member's own value where it has one of the kind the
 * Property is.
 */
internal fun memberProperties(member: CastMemberDefinition, family: ActorTypeFamily): List<MemberProperty> = family.propertiesOf(member.actorType)
    .filterNot { it is PropertyDefinition.Actor || it is PropertyDefinition.Place }
    .map { property ->
        val own = member.values.firstOrNull { it.name == property.name && it::class == property::class }
        MemberProperty(own ?: property, isOwn = own != null)
    }
