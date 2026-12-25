/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.context

import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class HealthFindingTest {

    private fun finding(kind: HealthFinding.Kind, usage: String? = null) = HealthFinding(kind, RelationSubject.Type("Ball"), usage = usage)

    @Test
    fun onlyWhatBreaksTheGameOrIsGoneIsAProblem() {
        val problems = HealthFinding.Kind.entries.filter { finding(it, usage = KotlinBlockScopeChecks.RETURN).isProblem }
        assertEquals(
            setOf("FIRST_SCENE_MISSING", "REFERENCE_MISSING", "MENTION_MISSING", "PAGE_IMAGE_MISSING", "STATES_SWITCH_ENDLESSLY", "CUSTOM_EVENT_LOOP", "KOTLIN_SENTENCE_TAKEN", "SECTION_MISSING"),
            problems.mapTo(HashSet()) { it.name },
        )
    }

    @Test
    fun aBeatNothingReachesIsNotSaidToFollowOneGoingElsewhereForSure() {
        assertContains(finding(HealthFinding.Kind.BEAT_NEVER_REACHED).toString(), "end it, go elsewhere, or are never reached themselves")
    }

    @Test
    fun aKotlinBlockIsAProblemForALocalThatIsGoneButNotForItsReturn() {
        assertTrue(finding(HealthFinding.Kind.KOTLIN_BLOCK_SCOPE_CHANGED, usage = "box").isProblem)
        assertFalse(finding(HealthFinding.Kind.KOTLIN_BLOCK_SCOPE_CHANGED, usage = "return").isProblem)
    }
}
