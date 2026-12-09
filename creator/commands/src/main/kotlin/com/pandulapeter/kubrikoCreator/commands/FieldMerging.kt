/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.commands

import kotlinx.serialization.KSerializer
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject

/**
 * The [Applied.mergePart] of changing [previous] to [changed], two values [serializer] writes as JSON objects: the names
 * of the fields that differ, so that typing into one field merges, and then changing another doesn't.
 */
internal fun <T> changedFieldsOf(serializer: KSerializer<T>, previous: T, changed: T): Set<String> {
    val before = Json.encodeToJsonElement(serializer, previous).jsonObject
    val after = Json.encodeToJsonElement(serializer, changed).jsonObject
    return (before.keys + after.keys).filterTo(HashSet()) { before[it] != after[it] }
}
