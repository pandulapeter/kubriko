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

import com.pandulapeter.kubrikoCreator.actors.ActorTypeDefinition
import com.pandulapeter.kubrikoCreator.actors.BlockDefinition
import com.pandulapeter.kubrikoCreator.actors.EventDefinition
import com.pandulapeter.kubrikoCreator.actors.EventType
import com.pandulapeter.kubrikoCreator.actors.store.BlockTypeFileProblem
import com.pandulapeter.kubrikoCreator.actors.store.OverwrittenDefinition
import com.pandulapeter.kubrikoCreator.actors.store.UnreadableBlockTypeFile
import com.pandulapeter.kubrikoCreator.console.ConsoleEntry
import com.pandulapeter.kubrikoCreator.project.KubrikoBuildFileChanges
import kotlin.test.Test
import kotlin.test.assertEquals

class BlockTypesReportTest {
    private val console = ConsoleLog()
    private val saved = mutableListOf<Boolean>()
    private var versionChanges = 0
    private val report = BlockTypesReport(console, onKubrikoVersionChanged = { versionChanges++ }) { saved += it }

    @Test
    fun syncedBuildFilesReportTheVersionAndLibrariesEachTimeButANewerVersionOnce() {
        val changes = KubrikoBuildFileChanges(
            addedArtifacts = listOf("plugin-collision"),
            removedArtifacts = listOf("plugin-physics"),
            previousVersion = "1.0.0",
            version = "2.0.0",
            isNewerThanCreator = true,
        )
        report.onBuildFilesSynced(changes.copy(previousVersion = null, addedArtifacts = emptyList(), removedArtifacts = emptyList(), isNewerThanCreator = false))
        assertEquals(0, versionChanges)
        report.onBuildFilesSynced(changes)
        report.onBuildFilesSynced(changes)
        assertEquals(2, versionChanges)
        val versionChanged = ConsoleEntry.Status(WorkspaceStatus.KUBRIKO_VERSION_CHANGED, arguments = listOf("2.0.0", "1.0.0"))
        val librariesAdded = ConsoleEntry.Status(WorkspaceStatus.KUBRIKO_LIBRARIES_ADDED, arguments = listOf("plugin-collision"))
        val librariesRemoved = ConsoleEntry.Status(WorkspaceStatus.KUBRIKO_LIBRARIES_REMOVED, arguments = listOf("plugin-physics"))
        assertEquals(
            listOf(
                versionChanged,
                ConsoleEntry.Status(WorkspaceStatus.KUBRIKO_VERSION_NEWER, arguments = listOf("2.0.0")),
                librariesAdded,
                librariesRemoved,
                versionChanged,
                librariesAdded,
                librariesRemoved,
            ),
            console.lines.value.entries,
        )
    }

    @Test
    fun librariesTheBuildFileHasNoPlaceForAreReportedOnceUntilTheyChange() {
        listOf(emptyList(), listOf("plugin-physics"), listOf("plugin-physics"), listOf("plugin-physics", "plugin-sprites"), emptyList(), listOf("plugin-physics"))
            .forEach { report.onBuildFilesSynced(KubrikoBuildFileChanges(version = "2.0.0", missingArtifacts = it)) }
        assertEquals(
            listOf("plugin-physics", "plugin-physics, plugin-sprites", "plugin-physics").map { ConsoleEntry.Status(WorkspaceStatus.KUBRIKO_LIBRARIES_MISSING, isError = true, arguments = listOf(it)) },
            console.lines.value.entries,
        )
    }

    @Test
    fun theFirstLoadNamesEachTypeWhoseKotlinBlocksRelyOnWhatTheEventFunctionsChangedOnce() {
        val kotlin = { code: String -> EventDefinition(EventType.EVERY_FRAME, blocks = listOf(BlockDefinition.Kotlin(code))) }
        report.onFirstLoaded(
            listOf(
                ActorTypeDefinition(name = "Ball", events = listOf(kotlin("return"), kotlin("if (score > 0f) return"))),
                ActorTypeDefinition(name = "Paddle", events = listOf(kotlin("velocity = SceneOffset.Zero"))),
            ),
        )
        assertEquals(
            listOf(ConsoleEntry.Status(WorkspaceStatus.KOTLIN_BLOCK_SCOPE_CHANGED, isError = true, arguments = listOf("Ball"))),
            console.lines.value.entries,
        )
    }

    @Test
    fun leftoversAreReportedWhenRemovedAndGeneratedFilesAsAnErrorWhenChangedByHand() {
        report.onLeftoversRemoved(listOf("a.kt", "b.kt"))
        report.onLeftoverChangedByHand("c.kt")
        report.onManagersNotCreated(setOf("b.Weather", "a.Squads"))
        report.onSupportFileChangedByHand("GeneratedScenes")
        assertEquals(
            listOf(
                ConsoleEntry.Status(WorkspaceStatus.GENERATED_LEFTOVERS_REMOVED, arguments = listOf("a.kt, b.kt")),
                ConsoleEntry.Status(WorkspaceStatus.GENERATED_LEFTOVER_CHANGED_BY_HAND, isError = true, arguments = listOf("c.kt")),
                ConsoleEntry.Status(WorkspaceStatus.MANAGERS_NOT_CREATED, isError = true, arguments = listOf("a.Squads, b.Weather")),
                ConsoleEntry.Status(WorkspaceStatus.SUPPORT_FILE_CHANGED_BY_HAND, isError = true, arguments = listOf("GeneratedScenes.kt")),
            ),
            console.lines.value.entries,
        )
    }

    @Test
    fun changesDroppedForAnUnreadableFileAreReportedAsAnError() {
        val file = UnreadableBlockTypeFile(".kubriko/actors/Ball.json", BlockTypeFileProblem.Unparsable("Broken."))
        report.onChangesDropped(file, listOf("1-Ball.json"))
        report.onChangesDropped(file, listOf("2-Ball.json", "2-Bat.json", "2-Box.json", "2-Wall.json"))
        assertEquals(
            listOf(
                ConsoleEntry.Status(WorkspaceStatus.TYPE_CHANGES_DROPPED, isError = true, arguments = listOf(".kubriko/actors/Ball.json", "1-Ball.json")),
                ConsoleEntry.Status(WorkspaceStatus.TYPE_CHANGES_DROPPED, isError = true, arguments = listOf(".kubriko/actors/Ball.json", "2-Ball.json, 2-Bat.json, 2-Box.json, …")),
            ),
            console.lines.value.entries,
        )
    }

    @Test
    fun aChangeMadeOutsideThatWasWrittenOverIsReportedWithWhereItIsKept() {
        report.onOverwritten(OverwrittenDefinition("Ball", ".kubriko/local/overwritten/1-Ball.json"))
        assertEquals(
            listOf(ConsoleEntry.Status(WorkspaceStatus.TYPE_CHANGED_OUTSIDE_OVERWRITTEN, isError = true, arguments = listOf("Ball", ".kubriko/local/overwritten/1-Ball.json"))),
            console.lines.value.entries,
        )
    }

    @Test
    fun aSavedBatchIsHandedOnWithoutWritingToTheConsole() {
        report.onSaved(true)
        assertEquals(listOf(true), saved)
        assertEquals(emptyList(), console.lines.value.entries)
    }
}
