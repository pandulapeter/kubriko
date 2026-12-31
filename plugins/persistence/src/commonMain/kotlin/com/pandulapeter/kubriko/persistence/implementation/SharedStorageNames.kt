/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubriko.persistence.implementation

private const val PREFIX = "kubriko/"

/**
 * The name [key] of [fileName] is stored under where every file shares one storage. The length tells where the file name ends, so no two
 * files share an entry, whatever characters their names and keys hold.
 */
internal fun sharedStorageName(fileName: String, key: String) = "$PREFIX${fileName.length}/$fileName/$key"

/** The name versions before 0.10.1 stored [key] of [fileName] under, which "game" and "level_score" share with "game_level" and "score". */
internal fun legacySharedStorageName(fileName: String, key: String) = "${fileName}_$key".unlessSharedStorageName()

/** Null for a name that can be one of [sharedStorageName]'s, so that no older name leads to another file's current entry. */
internal fun String.unlessSharedStorageName() = takeUnless { it.startsWith(PREFIX) }
