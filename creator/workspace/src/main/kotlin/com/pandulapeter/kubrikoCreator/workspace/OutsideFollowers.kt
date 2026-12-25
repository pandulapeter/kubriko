/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.workspace

/**
 * What follows only the changes the watcher finds, made outside Kubriko Creator ([ProjectChanges]).
 *
 * @param onModulesChanged Told that a build file changed, so the modules may have too.
 * @param onEntryPointSettingsChanged Told that what the project says about what it can start changed.
 * @param reportMissingReferences Told of every change, whichever part of the project it is in.
 * @param countChange Told of every change last, for what reads the project again after one.
 */
internal class OutsideFollowers(
    val refreshFormatStatus: () -> Unit,
    val reloadTypes: () -> Unit,
    val refreshProjectUpgrade: () -> Unit,
    val onModulesChanged: () -> Unit,
    val onEntryPointSettingsChanged: () -> Unit,
    val refreshScreenplay: () -> Unit,
    val onDocumentsChanged: () -> Unit,
    val reportMissingReferences: () -> Unit,
    val countChange: () -> Unit,
)
