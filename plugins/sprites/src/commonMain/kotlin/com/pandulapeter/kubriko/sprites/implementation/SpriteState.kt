/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubriko.sprites.implementation

import androidx.compose.ui.graphics.ImageBitmap
import com.pandulapeter.kubriko.sprites.SpriteResource
import com.pandulapeter.kubriko.sprites.TextureMipChain

/** Where a sprite is between being asked for and being unloaded. Compared by identity, so that each load is told apart from the ones before it. */
internal sealed class SpriteState {

    /** Being read and decoded. */
    class Loading : SpriteState()

    /** Decoded, but not drawn yet, so its first visible use could still cause a hitch. */
    class WarmingUp(val resource: SpriteResource, val bitmap: ImageBitmap) : SpriteState()

    /** What the game gets. The [mipChain] is built when it is first asked for, and goes with the sprite when that is unloaded. */
    class Ready(val bitmap: ImageBitmap, createMipChain: (ImageBitmap) -> TextureMipChain) : SpriteState() {
        val mipChain by lazy { createMipChain(bitmap) }
    }
}
