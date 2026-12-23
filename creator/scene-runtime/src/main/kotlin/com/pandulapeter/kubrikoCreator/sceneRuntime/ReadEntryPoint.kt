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
 * A project's classes, read but not run yet ([EntryPointLoader.read]).
 */
public class ReadEntryPoint(
    /**
     * Finds the project's entry point among the classes, or throws an [EntryPointLoadingException]. Called at most once,
     * after which there is nothing left to [close].
     */
    public val load: () -> LoadedEntryPoint,
    /**
     * Releases the classes instead of loading them.
     */
    public val close: () -> Unit,
)
