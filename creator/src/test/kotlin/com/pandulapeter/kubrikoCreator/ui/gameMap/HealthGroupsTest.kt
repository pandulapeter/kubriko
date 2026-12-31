/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.ui.gameMap

import com.pandulapeter.kubrikoCreator.actors.KotlinWord
import com.pandulapeter.kubrikoCreator.context.HealthFinding
import com.pandulapeter.kubrikoCreator.context.RelationSubject
import com.pandulapeter.kubrikoCreator.ui.HealthFindingPlace
import kotlin.test.Test
import kotlin.test.assertEquals

class HealthGroupsTest {

    @Test
    fun findingsAreGroupedByWhatTheyAreAboutTheGameFirstThenAsTheSidebarLists() {
        val idleTimer = HealthFinding(HealthFinding.Kind.TIMER_NEVER_STARTED, RelationSubject.Type("Wall"), "spawn")
        val unreadSpeed = HealthFinding(HealthFinding.Kind.UNREAD_PROPERTY, RelationSubject.Property("Wall", "speed"))
        val groups = healthGroupsOf(
            findings = listOf(
                HealthFinding(HealthFinding.Kind.UNUSED_PAGE_IMAGE, RelationSubject.Image("screenplay/a.png")),
                HealthFinding(HealthFinding.Kind.MUSIC_FORMAT, RelationSubject.Resource("files/music/theme.ogg")),
                HealthFinding(HealthFinding.Kind.SOUND_TOO_LONG, RelationSubject.Resource("files/sounds/rain.wav"), "8.0", "5.4"),
                HealthFinding(HealthFinding.Kind.UNSENT_CUSTOM_EVENT, RelationSubject.CustomEvent("Hit")),
                HealthFinding(HealthFinding.Kind.KOTLIN_SENTENCE_TAKEN, RelationSubject.CustomBlock(KotlinWord.OWNER, "shake"), "Words.kt", "wobble"),
                HealthFinding(HealthFinding.Kind.UNREACHED_SCENE, RelationSubject.Scene("bonus")),
                HealthFinding(HealthFinding.Kind.UNMENTIONED, RelationSubject.Type("Score")),
                idleTimer,
                HealthFinding(HealthFinding.Kind.UNUSED_ACTOR_TYPE, RelationSubject.Type("ball")),
                unreadSpeed,
                HealthFinding(HealthFinding.Kind.PAGE_WITHOUT_TITLE, RelationSubject.Page("hero")),
                HealthFinding(HealthFinding.Kind.FIRST_SCENE_MISSING, RelationSubject.Scene("intro")),
            ),
            managerTypes = setOf("Score"),
        )
        assertEquals(
            listOf(
                HealthOwnerKind.GAME to "",
                HealthOwnerKind.PAGE to "hero",
                HealthOwnerKind.ACTOR_TYPE to "ball",
                HealthOwnerKind.ACTOR_TYPE to "Wall",
                HealthOwnerKind.MANAGER_TYPE to "Score",
                HealthOwnerKind.SCENE to "bonus",
                HealthOwnerKind.CUSTOM_EVENT to "Hit",
                HealthOwnerKind.SOUND to "files/sounds/rain.wav",
                HealthOwnerKind.MUSIC to "files/music/theme.ogg",
                HealthOwnerKind.IMAGE to "screenplay/a.png",
                HealthOwnerKind.KOTLIN to "shake",
            ),
            groups.map { it.kind to it.name },
        )
        assertEquals(listOf(idleTimer, unreadSpeed), groups.single { it.name == "Wall" }.findings)
        assertEquals(HealthFindingPlace.GameSettings, groups.first().owner)
        assertEquals(null, groups.last().owner)
    }
}
