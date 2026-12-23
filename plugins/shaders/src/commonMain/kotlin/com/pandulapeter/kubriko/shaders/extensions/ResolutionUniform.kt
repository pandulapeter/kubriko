/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubriko.shaders.extensions

import androidx.compose.ui.geometry.Size
import com.pandulapeter.kubriko.shaders.Shader

/**
 * Sets the [Shader.RESOLUTION] of one shader, which may leave it undeclared, on a [provider] that throws an
 * [IllegalArgumentException] for a uniform the shader doesn't have. That refusal is the compiled program's own answer, so
 * it holds however the declaration is spelled, and it is remembered, so the provider isn't asked again.
 */
internal class ResolutionUniform(private val provider: ShaderUniformProvider) {

    private var isDeclared = true

    fun update(size: Size) {
        if (!isDeclared) return
        try {
            provider.uniform(Shader.RESOLUTION, size.width, size.height)
        } catch (_: IllegalArgumentException) {
            isDeclared = false
        }
    }
}
