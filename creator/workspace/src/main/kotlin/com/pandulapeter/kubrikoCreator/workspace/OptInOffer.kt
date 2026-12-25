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

import com.pandulapeter.kubrikoCreator.foundation.ConflatedRefresh
import com.pandulapeter.kubrikoCreator.template.KubrikoInstance
import com.pandulapeter.kubrikoCreator.template.OptInChange
import com.pandulapeter.kubrikoCreator.template.OptInProblem
import com.pandulapeter.kubrikoCreator.template.ProjectOptIn
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException

/**
 * The offer to let a project made without Kubriko Creator have types built from Blocks: where they can join its game, what that
 * takes, and whether it was done since the project was opened, by Kubriko Creator or outside it, which it has to be opened again
 * for.
 *
 * @param optIn What finds and makes the changes.
 */
public class OptInOffer internal constructor(
    rootDirectory: File,
    internal val optIn: ProjectOptIn,
    scope: CoroutineScope,
    private val ioDispatcher: CoroutineDispatcher,
) {
    private val _instances = MutableStateFlow<List<KubrikoInstance>?>(null)

    /**
     * The Kubriko instances of the project's code the types can join, or null until they are looked for.
     */
    public val instances: StateFlow<List<KubrikoInstance>?> = _instances.asStateFlow()
    private val _isTaken = MutableStateFlow(false)

    /**
     * Whether the project can have types now, once it is opened again.
     */
    public val isTaken: StateFlow<Boolean> = _isTaken.asStateFlow()
    private val dismissal = OfferAnswer(rootDirectory, FILE_NAME, scope, ioDispatcher)

    /**
     * Whether to point the offer out: the project has a game the types can join, and the user didn't turn it down on this
     * computer. Project settings has it either way.
     */
    public val isShown: StateFlow<Boolean> = combine(_instances, dismissal.isGiven) { instances, isDismissed -> !instances.isNullOrEmpty() && isDismissed == false }
        .stateIn(scope, SharingStarted.Eagerly, false)
    private val refresh = ConflatedRefresh(scope) {
        val (isTaken, instances) = withContext(ioDispatcher) { optIn.canOpenWithTypes to optIn.findInstances() }
        _instances.value = instances
        _isTaken.value = isTaken
    }

    /**
     * Looks at the project's files again.
     */
    internal fun refresh() = refresh.request()

    /**
     * Turns the offer down.
     */
    public fun dismiss(): Unit = dismissal.give()

    /**
     * What it takes for the types to join the game through [instance], as the files are now.
     */
    public suspend fun changeFor(instance: KubrikoInstance): OptInChange = withContext(ioDispatcher) {
        try {
            optIn.changeFor(instance)
        } catch (exception: IOException) {
            OptInChange.Refused(OptInProblem.NOT_READ, listOf(exception.message ?: exception.toString()))
        }
    }

    private companion object {
        const val FILE_NAME = "opt-in-offer.json"
    }
}
