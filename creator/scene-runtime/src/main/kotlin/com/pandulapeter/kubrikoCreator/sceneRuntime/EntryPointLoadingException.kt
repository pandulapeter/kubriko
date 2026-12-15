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
 * A project whose entry point couldn't be loaded, with a reason to show the user.
 *
 * @param cause What was thrown while loading it, the value of the [reason]'s placeholder if it has one.
 */
internal class EntryPointLoadingException(
    val reason: SceneProblem,
    cause: Throwable? = null,
) : Exception(cause)
