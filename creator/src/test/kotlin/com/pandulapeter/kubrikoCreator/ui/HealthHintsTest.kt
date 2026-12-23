/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.material3.Text
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.pandulapeter.kubrikoCreator.actors.ActorTypeDefinition
import com.pandulapeter.kubrikoCreator.actors.BlockDefinition
import com.pandulapeter.kubrikoCreator.actors.BlockScope
import com.pandulapeter.kubrikoCreator.actors.BlockTypeDefinition
import com.pandulapeter.kubrikoCreator.actors.EventDefinition
import com.pandulapeter.kubrikoCreator.actors.EventType
import com.pandulapeter.kubrikoCreator.actors.ManagerTypeDefinition
import com.pandulapeter.kubrikoCreator.commands.folders.FolderGroup
import com.pandulapeter.kubrikoCreator.context.HealthFinding
import com.pandulapeter.kubrikoCreator.context.RelationPlace
import com.pandulapeter.kubrikoCreator.context.RelationSubject
import com.pandulapeter.kubrikoCreator.testing.saveSnapshot
import com.pandulapeter.kubrikoCreator.testing.showing
import com.pandulapeter.kubrikoCreator.testing.uiTest
import com.pandulapeter.kubrikoCreator.ui.actorTypes.BlockTypeEditor
import com.pandulapeter.kubrikoCreator.ui.actorTypes.Inheritance
import com.pandulapeter.kubrikoCreator.ui.actorTypes.SpriteChoices
import com.pandulapeter.kubrikoCreator.ui.screenplay.PageEditor
import com.pandulapeter.kubrikoCreator.ui.screenplay.savingTo
import kotlinx.coroutines.flow.MutableStateFlow
import kubriko.creator.generated.resources.Res
import kubriko.creator.generated.resources.ic_actor_type
import kotlin.test.Test
import kotlin.test.assertEquals

@OptIn(ExperimentalTestApi::class)
class HealthHintsTest {
    private val busyBall = ActorTypeDefinition(name = "Ball", events = listOf(EventDefinition(EventType.ADDED_TO_SCENE, blocks = listOf(BlockDefinition.SetVelocity()))))
    private val unmentionedBall = HealthFinding(HealthFinding.Kind.UNMENTIONED, RelationSubject.Type("Ball"))

    @Test
    fun theScreenplaysHintsGoToTheRowsTheyAreAboutAndTheOthersDont() {
        val hints = healthHintsOf(
            findings = listOf(
                unmentionedBall,
                HealthFinding(HealthFinding.Kind.UNMENTIONED, RelationSubject.Type("Game")),
                HealthFinding(HealthFinding.Kind.UNMENTIONED, RelationSubject.Scene("main")),
                HealthFinding(HealthFinding.Kind.PAGE_WITHOUT_TITLE, RelationSubject.Page("hero")),
                HealthFinding(HealthFinding.Kind.UNREAD_PROPERTY, RelationSubject.Property("Ball", "speed")),
                HealthFinding(HealthFinding.Kind.UNUSED_ACTOR_TYPE, RelationSubject.Type("Ball")),
                HealthFinding(HealthFinding.Kind.UNUSED_PAGE_IMAGE, RelationSubject.Image("screenplay/a.png")),
            ),
            types = hintedTypesOf(listOf(ActorTypeDefinition(name = "Ball"), ManagerTypeDefinition(name = "Game"))),
        )
        assertEquals(listOf(unmentionedBall), hints.ofRow(FolderGroup.ACTOR_TYPES, "Ball"))
        assertEquals(1, hints.ofRow(FolderGroup.MANAGER_TYPES, "Game").size)
        assertEquals(1, hints.ofRow(FolderGroup.SCENES, "main").size)
        assertEquals(1, hints.ofRow(FolderGroup.PAGES, "hero").size)
        assertEquals(emptyList(), hints.ofRow(FolderGroup.ACTOR_TYPES, "Game"))
    }

    @Test
    fun aProblemOfAnyKindMarksItsRowAndEveryFolderItIsIn() {
        val missingSound = HealthFinding(HealthFinding.Kind.REFERENCE_MISSING, RelationSubject.Type("Bat"), "Bat#0.0", "files/flap.wav", RelationPlace.Type("Bat", 0, 0))
        val endlessBat = HealthFinding(HealthFinding.Kind.STATES_SWITCH_ENDLESSLY, RelationSubject.Type("Bat"), "resting, flying")
        val missingMusic = HealthFinding(HealthFinding.Kind.REFERENCE_MISSING, RelationSubject.Scene("caves/deep/lake"), usage = "files/drip.mp3", place = RelationPlace.Scene("caves/deep/lake"))
        val missingFirst = HealthFinding(HealthFinding.Kind.FIRST_SCENE_MISSING, RelationSubject.Scene("intro"))
        val hints = healthHintsOf(
            findings = listOf(missingSound, unmentionedBall, endlessBat, missingMusic, missingFirst, HealthFinding(HealthFinding.Kind.TIMER_NEVER_STARTED, RelationSubject.Type("Bat"), "flap")),
            types = hintedTypesOf(listOf(ActorTypeDefinition(name = "Bat", folder = "enemies/flying"), ActorTypeDefinition(name = "Ball", folder = "enemies"))),
        )
        assertEquals(listOf(missingSound, endlessBat), hints.ofRow(FolderGroup.ACTOR_TYPES, "Bat"))
        assertEquals(listOf(missingSound, endlessBat), hints.ofFolder(FolderGroup.ACTOR_TYPES, "enemies/flying"))
        assertEquals(setOf(missingSound, endlessBat, unmentionedBall), hints.ofFolder(FolderGroup.ACTOR_TYPES, "enemies").toSet())
        assertEquals(listOf(missingMusic), hints.ofFolder(FolderGroup.SCENES, "caves/deep"))
        assertEquals(listOf(missingMusic), hints.ofFolder(FolderGroup.SCENES, "caves"))
        assertEquals(emptyList(), hints.ofFolder(FolderGroup.MANAGER_TYPES, "enemies"))
        assertEquals(emptyList(), hints.ofFolder(FolderGroup.ACTOR_TYPES, ""), "The group's header isn't a folder.")
        assertEquals(emptyList(), hints.ofRow(FolderGroup.SCENES, "intro"), "A Scene that doesn't exist has no row.")
    }

    @Test
    fun aCustomEventsFindingIsShownInItsEditorAndNoTypes() {
        val unsent = HealthFinding(HealthFinding.Kind.UNSENT_CUSTOM_EVENT, RelationSubject.CustomEvent("Hit"))
        assertEquals(HealthFindingPlace.CustomEvent("Hit"), unsent.owner)
        val hints = healthHintsOf(findings = listOf(unsent), types = emptyMap())
        assertEquals(listOf(unsent), hints.ofPlace(HealthFindingPlace.CustomEvent("Hit")))
        assertEquals(emptyList(), hints.ofPlace(HealthFindingPlace.Type("Hit")))
    }

    @Test
    fun aRowWithAHintShowsAQuietMarkerAndOneWithAProblemARedOne() = uiTest(width = 360, height = 140) {
        val endlessBrick = HealthFinding(HealthFinding.Kind.STATES_SWITCH_ENDLESSLY, RelationSubject.Type("Brick"), "resting, falling")
        showing {
            Column {
                SidebarItem(icon = Res.drawable.ic_actor_type, text = "Ball", onClick = {}, hints = listOf(unmentionedBall))
                SidebarItem(icon = Res.drawable.ic_actor_type, text = "Brick", onClick = {}, hints = listOf(unmentionedBall, endlessBrick))
                SidebarFolderRow(name = "enemies", depth = 0, isExpanded = false, onToggle = {}, hints = listOf(unmentionedBall, endlessBrick, unmentionedBall))
            }
        }
        onNode(hasText("Ball") and hasText("1 hint")).assertExists()
        onNode(hasText("Brick") and hasText("1 problem, 1 hint")).assertExists()
        onNode(hasText("enemies") and hasText("Show") and hasText("1 problem, 2 hints")).assertExists()
        saveSnapshot("sidebar-hint")
    }

    @Test
    fun aMarkerCountsWhatItStandsFor() = uiTest {
        val endlessBall = HealthFinding(HealthFinding.Kind.STATES_SWITCH_ENDLESSLY, RelationSubject.Type("Ball"), "resting, falling")
        showing {
            Column {
                Text(listOf(unmentionedBall).summary().countsText())
                Text(listOf(endlessBall).summary().countsText())
                Text(listOf(unmentionedBall, endlessBall, unmentionedBall).summary().countsText())
            }
        }
        listOf("1 hint", "1 problem", "1 problem, 2 hints").forEach { onNodeWithText(it).assertExists() }
    }

    @Test
    fun everyFindingGoesToTheEditorOfWhatItIsAboutAPropertysToItsType() {
        val unreadSpeed = HealthFinding(HealthFinding.Kind.UNREAD_PROPERTY, RelationSubject.Property("Ball", "speed"))
        val unusedBall = HealthFinding(HealthFinding.Kind.UNUSED_ACTOR_TYPE, RelationSubject.Type("Ball"))
        val unreachedBonus = HealthFinding(HealthFinding.Kind.UNREACHED_SCENE, RelationSubject.Scene("bonus"), "main")
        val untitledHero = HealthFinding(HealthFinding.Kind.PAGE_WITHOUT_TITLE, RelationSubject.Page("hero"))
        val hints = healthHintsOf(
            findings = listOf(unmentionedBall, unreadSpeed, unusedBall, unreachedBonus, untitledHero, HealthFinding(HealthFinding.Kind.UNUSED_PAGE_IMAGE, RelationSubject.Image("screenplay/a.png"))),
            types = hintedTypesOf(listOf(busyBall)),
        )
        assertEquals(listOf(unmentionedBall, unreadSpeed, unusedBall), hints.ofPlace(HealthFindingPlace.Type("Ball")))
        assertEquals(listOf(unreachedBonus), hints.ofPlace(HealthFindingPlace.Scene("bonus")))
        assertEquals(listOf(untitledHero), hints.ofPlace(HealthFindingPlace.Page("hero")))
        assertEquals(emptyList(), hints.ofPlace(HealthFindingPlace.Scene("main")))
        assertEquals(emptyList(), hints.ofRow(FolderGroup.SCENES, "bonus"), "Only problems and the screenplay's hints mark the sidebar's rows.")
    }

    @Test
    fun whatIsStillBeingBuiltIsLeftToTheMapUntilItHasEventsAndBlocks() {
        val unusedBall = HealthFinding(HealthFinding.Kind.UNUSED_ACTOR_TYPE, RelationSubject.Type("Ball"))
        val unreadSpeed = HealthFinding(HealthFinding.Kind.UNREAD_PROPERTY, RelationSubject.Property("Ball", "speed"))
        val idleTimer = HealthFinding(HealthFinding.Kind.TIMER_NEVER_STARTED, RelationSubject.Type("Ball"), "spawn")
        fun shownFor(ball: ActorTypeDefinition) = healthHintsOf(listOf(unusedBall, unreadSpeed, idleTimer), hintedTypesOf(listOf(ball))).ofPlace(HealthFindingPlace.Type("Ball"))
        assertEquals(listOf(idleTimer), shownFor(ActorTypeDefinition(name = "Ball")))
        assertEquals(listOf(unusedBall, idleTimer), shownFor(ActorTypeDefinition(name = "Ball", events = listOf(EventDefinition(EventType.ADDED_TO_SCENE)))))
        assertEquals(listOf(unusedBall, unreadSpeed, idleTimer), shownFor(busyBall))
    }

    @Test
    fun anEditThatChangesNoHintGivesNobodyNewOnes() = uiTest {
        val findings = MutableStateFlow<List<HealthFinding>?>(listOf(unmentionedBall))
        val types = MutableStateFlow<List<BlockTypeDefinition>>(listOf(busyBall))
        val given = mutableListOf<HealthHints>()
        showing {
            val hints = rememberHealthHints(findings, types)
            SideEffect { if (given.lastOrNull() !== hints) given += hints }
        }
        waitForIdle()
        types.value = listOf(busyBall.copy(description = "What the player hits."))
        waitForIdle()
        assertEquals(1, given.size)
        findings.value = emptyList()
        waitForIdle()
        assertEquals(2, given.size)
    }

    @Test
    fun aMissingFirstSceneGoesToTheGameSettingsAndAnUnreachedSceneThatMayBeTheFirstNowhere() {
        val missing = HealthFinding(HealthFinding.Kind.FIRST_SCENE_MISSING, RelationSubject.Scene("intro"))
        val hints = healthHintsOf(listOf(missing, HealthFinding(HealthFinding.Kind.UNREACHED_SCENE, RelationSubject.Scene("main"))), emptyMap())
        assertEquals(listOf(missing), hints.ofPlace(HealthFindingPlace.GameSettings))
        assertEquals(emptyList(), hints.ofPlace(HealthFindingPlace.Scene("intro")))
        assertEquals(emptyList(), hints.ofPlace(HealthFindingPlace.Scene("main")), "Without a known first Scene, main may well be it.")
    }

    @Test
    fun aMissingFirstSceneIsANoticeOpeningTheGameSettings() = uiTest(width = 900, height = 80) {
        var opened = 0
        showing { GameSettingsNotice(findings = listOf(HealthFinding(HealthFinding.Kind.FIRST_SCENE_MISSING, RelationSubject.Scene("intro"))), onOpenSettings = { opened++ }) }
        onNodeWithText("The game starts with intro, which doesn't exist. Choose another in Project settings.").assertExists()
        onNodeWithText("Project settings").performClick()
        assertEquals(1, opened)
        saveSnapshot("game-settings-notice")
    }

    @Test
    fun theTypeEditorShowsWhatAboutTheTypeAndItsPropertiesIsWorthALook() = uiTest(width = 1200, height = 500) {
        val ball = busyBall
        val findings = listOf(
            HealthFinding(HealthFinding.Kind.UNUSED_ACTOR_TYPE, RelationSubject.Type("Ball")),
            HealthFinding(HealthFinding.Kind.UNREAD_PROPERTY, RelationSubject.Property("Ball", "speed")),
            HealthFinding(HealthFinding.Kind.UNUSED_ACTOR_TYPE, RelationSubject.Type("Brick")),
        )
        showing {
            CompositionLocalProvider(LocalHealthHints provides healthHintsOf(findings, hintedTypesOf(listOf(ball)))) {
                BlockTypeEditor(
                    definition = ball,
                    scope = BlockScope.of(ball, listOf(ball)),
                    sprites = SpriteChoices(),
                    inheritance = Inheritance(),
                    isChangedByHand = false,
                    onCommand = { _, _ -> },
                    currentDefinition = { ball },
                    onCommandIfValid = { null },
                    onTypeSelected = {},
                )
            }
        }
        saveSnapshot("type-editor-health-hints")
        onNodeWithText("2 hints").performClick()
        onNodeWithText("No Scene places it, and no Block adds it.").assertExists()
        onNodeWithText("Nothing reads the Property speed.").assertExists()
    }

    @Test
    fun aPageShowsWhatAboutItIsWorthALookButADocumentDoesnt() = uiTest(width = 900, height = 400) {
        val hints = healthHintsOf(listOf(HealthFinding(HealthFinding.Kind.PAGE_WITHOUT_SUMMARY, RelationSubject.Page("hero"))), emptyMap())
        var showsWritingHints by mutableStateOf(true)
        showing {
            CompositionLocalProvider(LocalHealthHints provides hints) {
                PageEditor(name = "hero", text = "# Hero\n\n## Looks\n\nTall.\n", onSave = savingTo(), showsWritingHints = showsWritingHints)
            }
        }
        onNodeWithText("1 hint").assertExists()
        saveSnapshot("page-editor-health-hints")
        showsWritingHints = false
        onNodeWithText("1 hint").assertDoesNotExist()
    }
}
