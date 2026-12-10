/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.actors.store

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * What [BlockTypesController]'s last regeneration found, so that each finding is told to the [listener] once until it
 * changes.
 */
internal class RegenerationFindings(
    private val listener: BlockTypesListener,
) {
    private val _changedByHand = MutableStateFlow(emptySet<String>())
    val changedByHand: StateFlow<Set<String>> = _changedByHand.asStateFlow()
    private val _supportFilesChangedByHand = MutableStateFlow(emptySet<String>())
    val supportFilesChangedByHand: StateFlow<Set<String>> = _supportFilesChangedByHand.asStateFlow()

    /**
     * The generated files of types that no longer exist that the last regeneration kept, since they were changed by hand.
     */
    private var leftoversChangedByHand = emptySet<String>()
    private var managersNotCreated = emptySet<String>()

    /**
     * What a batch that can't regenerate stands in for its regeneration with: the last findings, so it neither clears
     * them nor gets them reported again later.
     */
    fun unchanged(): RegeneratedCode = RegeneratedCode(
        changedByHand = _changedByHand.value,
        leftoversChangedByHand = leftoversChangedByHand,
        managersNotCreated = managersNotCreated,
        supportFilesChangedByHand = _supportFilesChangedByHand.value,
    )

    fun update(regenerated: RegeneratedCode) {
        _changedByHand.value = regenerated.changedByHand
        if (regenerated.removedLeftovers.isNotEmpty()) listener.onLeftoversRemoved(regenerated.removedLeftovers)
        regenerated.leftoversChangedByHand.filter { it !in leftoversChangedByHand }.sorted().forEach(listener::onLeftoverChangedByHand)
        leftoversChangedByHand = regenerated.leftoversChangedByHand
        if (regenerated.managersNotCreated.any { it !in managersNotCreated }) listener.onManagersNotCreated(regenerated.managersNotCreated)
        managersNotCreated = regenerated.managersNotCreated
        regenerated.supportFilesChangedByHand.filter { it !in _supportFilesChangedByHand.value }.sorted().forEach(listener::onSupportFileChangedByHand)
        _supportFilesChangedByHand.value = regenerated.supportFilesChangedByHand
    }
}
