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

import kotlin.test.Test
import kotlin.test.assertEquals

class CopyNamingTest {

    private fun typeCopy(name: String, vararg taken: String) = freeCopyName(name, "Copy", "") { it in taken }

    private fun sceneCopy(name: String, vararg taken: String) = freeCopyName(name, "-copy", "-") { it in taken }

    @Test
    fun copiesAreNumberedFromTheSecond() {
        assertEquals("BallCopy", typeCopy("Ball"))
        assertEquals("BallCopy2", typeCopy("Ball", "BallCopy"))
        assertEquals("BallCopy4", typeCopy("Ball", "BallCopy", "BallCopy2", "BallCopy3"))
        assertEquals("levels/game-over-copy", sceneCopy("levels/game-over"))
        assertEquals("levels/game-over-copy-2", sceneCopy("levels/game-over", "levels/game-over-copy"))
    }

    @Test
    fun theCopyOfACopyCountsOn() {
        assertEquals("BallCopy2", typeCopy("BallCopy", "Ball", "BallCopy"))
        assertEquals("BallCopy3", typeCopy("BallCopy2", "BallCopy", "BallCopy2"))
        assertEquals("cave-copy-3", sceneCopy("cave-copy-2", "cave", "cave-copy", "cave-copy-2"))
    }

    @Test
    fun aNameThatIsOnlyTheEndingIsCopiedAsAnyOther() {
        assertEquals("CopyCopy", typeCopy("Copy", "Copy"))
        assertEquals("Level2Copy", typeCopy("Level2"))
    }
}
