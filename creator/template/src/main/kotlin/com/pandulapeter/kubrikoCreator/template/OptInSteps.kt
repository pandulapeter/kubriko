/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.template

import com.pandulapeter.kubrikoCreator.project.LocalProjectStore
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import java.io.File
import java.io.IOException

/**
 * What opting the project in [rootDirectory] in left to the user, kept on this computer from when the changes are made until the
 * project is opened with its types, whose console tells of it: the workspace the changes were made in is gone by then. Every
 * call blocks.
 */
public class OptInSteps(rootDirectory: File) {
    private val store = LocalProjectStore(rootDirectory, FILE_NAME, Kept.serializer())

    /**
     * Keeps [steps], as [OptInChange.Proposed.byHand] has them. Those that can't be kept were shown before the changes were made.
     */
    internal fun keep(steps: List<Pair<OptInStep, String>>) {
        if (steps.isEmpty()) return
        try {
            store.write(Kept(steps.map { (step, path) -> KeptStep(step, path) }))
        } catch (_: IOException) {
            // The changes are made, which failing here must not deny.
        }
    }

    /**
     * The steps kept last, which are then no longer kept.
     */
    public fun take(): List<Pair<OptInStep, String>> = try {
        store.read()?.steps.orEmpty().also { if (it.isNotEmpty()) store.write(Kept()) }.map { it.step to it.path }
    } catch (_: IOException) {
        emptyList()
    }

    @Serializable
    private data class Kept(
        @SerialName("steps") val steps: List<KeptStep> = emptyList(),
    )

    @Serializable
    private data class KeptStep(
        @SerialName("step") val step: OptInStep,
        @SerialName("path") val path: String,
    )

    private companion object {
        const val FILE_NAME = "opt-in-steps.json"
    }
}
