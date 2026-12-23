/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.schema

import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.SerialInfo
import kotlinx.serialization.descriptors.SerialDescriptor
import kotlinx.serialization.descriptors.elementNames

/**
 * Says which fields of a class mean something only with one another, so that one changed by the user and another changed
 * meanwhile by someone else are never put together: the names of each group with spaces between them, the groups with commas.
 * A field may be in several. Those that are so in every class need no saying ([fieldsTogether]).
 */
@OptIn(ExperimentalSerializationApi::class)
@SerialInfo
@Target(AnnotationTarget.CLASS)
public annotation class FieldsTogether(val groups: String)

/**
 * The groups of fields the class of [this] descriptor declares with [FieldsTogether], and those that go by their names: a
 * `manager` has what is named beside it, the `arguments` are for what is, and whether a position is relative is part of it.
 */
@OptIn(ExperimentalSerializationApi::class)
public val SerialDescriptor.fieldsTogether: List<List<String>>
    get() {
        val names = elementNames.toSet()
        return annotations.filterIsInstance<FieldsTogether>().flatMap { it.groups.split(", ") }.map { it.split(" ") } +
            TOGETHER_BY_NAME.flatMap { (field, others) -> if (field in names) others.filter { it in names }.map { listOf(field, it) } else emptyList() }
    }

private val TOGETHER_BY_NAME = mapOf(
    "manager" to listOf("property", "block", "arguments"),
    "arguments" to listOf("block", "event", "actorType"),
    "isRelative" to listOf("x", "y"),
)
