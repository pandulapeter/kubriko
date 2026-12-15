/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.sceneRuntime

/**
 * Whether what the project's code threw comes from one of its classes not linking against those it runs next to: it was
 * compiled against a newer library than Creator's, or from older sources than the classes it uses. A class whose
 * initializer threw something else links, so it doesn't count.
 */
internal fun Throwable.isLinkFailure(): Boolean = generateSequence(this) { it.cause }
    .take(MAXIMUM_CAUSE_DEPTH)
    .any { it is LinkageError && it !is ExceptionInInitializerError }

/**
 * How many causes are looked through, as a chain of them can lead back to itself.
 */
private const val MAXIMUM_CAUSE_DEPTH = 20
