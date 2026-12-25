/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.project

/**
 * [checkpoint] with nothing but what the files at [paths] held, to use and release in its place from now on: what it held of
 * the others is released here.
 */
public fun FileCheckpoints.keepOnly(checkpoint: FileCheckpoint, paths: Set<String>): FileCheckpoint {
    val (kept, others) = checkpoint.hashes.entries.partition { it.key in paths }
    release(FileCheckpoint(others.associate { it.toPair() }, checkpoint.order, checkpoint.ownWritesGeneration, checkpoint.isForComparing))
    return FileCheckpoint(kept.associate { it.toPair() }, checkpoint.order, checkpoint.ownWritesGeneration, checkpoint.isForComparing, checkpoint.unread, checkpoint.runConfigurations)
}
