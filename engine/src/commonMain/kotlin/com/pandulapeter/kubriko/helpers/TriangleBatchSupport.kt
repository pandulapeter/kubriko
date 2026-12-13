/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubriko.helpers

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope

/**
 * Whether this device draws a [TriangleBatch] carrying both per-vertex colours and a tiling pattern the way
 * every other one does.
 *
 * The call is the same everywhere and almost every device answers it correctly, but some drivers quietly drop
 * the texture coordinates when the same draw also hands them colours, and sample the whole batch at one texel
 * instead. Nothing in the API reports that and it does not follow the OS version, so the only honest test is to
 * draw the smallest batch that would show the difference and read the result back.
 *
 * It is worth asking because a batch is the only way a pattern reaches this geometry: on a device that drops
 * the coordinates every patterned surface comes out flat whatever is done to it, so the pattern is better
 * turned off than paid for. [isRuntimeShaderSampledPerVertex] asks the same of a runtime shader set as
 * [TriangleBatch.shader].
 */
object TriangleBatchSupport {

    private val answer = SettledAnswer(::probeTextureSampling)

    /** The answer once [isTextureSampledPerVertex] has settled it, null before. */
    internal val knownResult get() = answer.known

    /**
     * Draws the probe and reports whether the pattern varied across it. The answer belongs to the device, so it
     * is settled once per process and every later caller is given that one. A probe that cannot be run at all
     * reads as supported: a device that refuses the question is far likelier to be one of the many that work
     * than one of the few that do not.
     */
    suspend fun isTextureSampledPerVertex() = answer.get()

    /** Settles the answer on [scope] unless it is known or being settled already, for callers that cannot wait. */
    internal fun probeInBackground(scope: CoroutineScope) = answer.settleInBackground(scope)

    private val runtimeShaderAnswer = SettledAnswer(::probeRuntimeShaderSampling)

    /**
     * Whether a runtime shader set as [TriangleBatch.shader] is drawn the way it is meant to be: evaluated at every
     * pixel's own interpolated texture coordinate, with its result multiplied by the vertex colors. Draws a small
     * batch through a trivial runtime shader and reads it back; a drawn answer is remembered for the process.
     *
     * Unlike [isTextureSampledPerVertex], a probe that cannot be drawn at all (it throws, or no frame comes back)
     * reads as unsupported, and that answer is not remembered, so a later call asks again. A platform without
     * runtime shaders (Android below 13) is answered false for good. A game asking is one with a fallback ready, and
     * drawing its images one batch each is always correct.
     *
     * On Android the probe goes through the display's own hardware pipeline, so it vouches for the GPU path the
     * scene takes. On desktop, iOS, and the web it rasterizes on the CPU, through the draw call a batch takes but into
     * a raster surface: it shows that this Skia build compiles and samples the shader correctly, and does not vouch
     * for a GPU backend, which Skia translates the shader for itself. On the web it also goes through the fast upload
     * path once that has finished loading (before then, through Skiko's public call), and needs Skiko itself loaded:
     * call it once the first viewport is showing, since a call before that reads as unsupported and asks again later.
     * Safe to call from any thread or dispatcher.
     */
    suspend fun isRuntimeShaderSampledPerVertex(): Boolean = try {
        runtimeShaderAnswer.get()
    } catch (exception: CancellationException) {
        throw exception
    } catch (_: Throwable) {
        false
    }
}

/**
 * The runtime shader [TriangleBatchSupport.isRuntimeShaderSampledPerVertex] draws, in the dialect Android's AGSL and
 * Skia's SkSL share: opaque white where its coordinate's x falls in the first half of every two units, opaque black
 * in the second half. Drawn across [RUNTIME_SHADER_PROBE_TEXTURE_COORDINATES] in red, a working device shows red on
 * the left and black on the right; a dropped coordinate shows one color across, and a missing modulation white.
 */
internal const val RUNTIME_SHADER_PROBE_SOURCE = """
    half4 main(float2 coordinate) {
        return fract(coordinate.x * 0.5) < 0.5 ? half4(1.0) : half4(0.0, 0.0, 0.0, 1.0);
    }
"""

/**
 * The probe is one quad of [RUNTIME_SHADER_PROBE_SIZE] pixels square; [RUNTIME_SHADER_PROBE_TEXTURE_COORDINATES] are
 * its corners' u, v pairs, top left, top right, bottom right, then bottom left. They sit well away from the origin, where a device short on varying precision stops telling
 * neighbouring units apart.
 */
internal const val RUNTIME_SHADER_PROBE_SIZE = 8
internal val RUNTIME_SHADER_PROBE_TEXTURE_COORDINATES = floatArrayOf(1024f, 0.5f, 1026f, 0.5f, 1026f, 0.5f, 1024f, 0.5f)
internal const val RUNTIME_SHADER_PROBE_COLOR = 0xFFFF0000.toInt()

/**
 * Whether two pixels of the probe, one from each half, read back as the red and black a working device draws.
 * @see RUNTIME_SHADER_PROBE_SOURCE
 */
internal fun isRuntimeShaderProbeResultCorrect(leftRed: Int, leftGreen: Int, rightRed: Int) =
    leftRed >= 192 && leftGreen <= 64 && rightRed <= 64

/** Pixel columns well inside each half of the probe, clear of the edge between them. */
internal const val RUNTIME_SHADER_PROBE_LEFT_COLUMN = 1
internal const val RUNTIME_SHADER_PROBE_RIGHT_COLUMN = RUNTIME_SHADER_PROBE_SIZE - 2

/**
 * Draws the runtime shader probe and reports whether it came back right, or false where the platform has no runtime
 * shaders; throws where it cannot be drawn, so that the failure is not remembered. Not called again once it has
 * answered, though concurrent first callers may each run it.
 * @see TriangleBatchSupport.isRuntimeShaderSampledPerVertex
 */
internal expect suspend fun probeRuntimeShaderSampling(): Boolean

/**
 * Draws a batch whose two halves name texels of different brightness and reports whether they came back
 * different. Called at most once per process.
 * @see TriangleBatchSupport
 */
internal expect suspend fun probeTextureSampling(): Boolean
