/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.project

import com.pandulapeter.kubrikoCreator.actors.store.BlockTypeStore
import com.pandulapeter.kubrikoCreator.actors.store.ProjectSettingsReader
import com.pandulapeter.kubrikoCreator.foundation.writeTextAtomically
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonPrimitive
import java.io.File

/**
 * The format version of a project's Kubriko Creator files: one number in `.kubriko/project.json` for all of them (the
 * type definitions and the Scenes), so that an older Kubriko Creator opens a project it would misread read-only.
 *
 * Until Kubriko Creator's first release the format changes freely, without raising the version: only [FIRST_VERSION]
 * exists, and projects from before it are read as if they had it. After that release, any change an older Kubriko Creator
 * would read and then handle wrongly raises it with a [FormatMigration] in [MIGRATIONS]. Next to it,
 * `minimumCreatorVersion` names the Kubriko Creator that raised it, which is the version to open the project in.
 *
 * @param creatorVersion This Kubriko Creator's version, recorded with the format version it raises a project to.
 * @param migrations The changes between format versions, the first one bringing [FIRST_VERSION] to the next.
 */
public class ProjectFormat(
    private val rootDirectory: File,
    private val creatorVersion: String,
    private val migrations: List<FormatMigration> = MIGRATIONS,
) {
    private val settingsFile get() = File(rootDirectory, BlockTypeStore.SETTINGS_FILE)

    /**
     * Brings an older project up to this Kubriko Creator's format version, recording the version after each migration, so
     * that one that fails halfway is carried on from where it stopped next time.
     *
     * @param onRecorded Told of every version recorded: how `.kubriko/project.json` was right before its migration, and how it
     *   is since.
     * @return Whether this Kubriko Creator may change the project. One that hasn't opted in (it has no
     *   `.kubriko/project.json`) counts as writable.
     * @throws java.io.IOException If a migration couldn't write a file, or an [UnreadableProjectFileException] if
     *   `.kubriko/project.json` can't be read or holds no JSON object.
     */
    public fun prepare(onRecorded: (before: FileStamp, after: FileStamp) -> Unit = { _, _ -> }): ProjectFormatStatus {
        val settings = readSettings() ?: return ProjectFormatStatus.Writable
        val version = (settings[FORMAT_VERSION_KEY]?.jsonPrimitive?.intOrNull ?: FIRST_VERSION).coerceAtLeast(FIRST_VERSION)
        if (version > FIRST_VERSION + migrations.size) {
            return ProjectFormatStatus.ReadOnly(version, settings[CREATOR_VERSION_KEY]?.jsonPrimitive?.contentOrNull)
        }
        migrations.drop(version - FIRST_VERSION).forEachIndexed { index, migration ->
            val before = FileStamp.of(settingsFile)
            migration.migrate(rootDirectory)
            recordVersion(version + index + 1)
            onRecorded(before, FileStamp.of(settingsFile))
        }
        return ProjectFormatStatus.Writable
    }

    private fun readSettings() = settingsFile.takeIf { it.isFile }?.let { file -> ProjectSettingsReader.parse(file, json) }

    private fun recordVersion(version: Int) {
        val settings = readSettings() ?: return
        val recorded = settings + mapOf(FORMAT_VERSION_KEY to JsonPrimitive(version), CREATOR_VERSION_KEY to JsonPrimitive(creatorVersion))
        settingsFile.writeTextAtomically(json.encodeToString(JsonObject.serializer(), JsonObject(recorded)) + "\n")
    }

    public companion object {
        private const val FORMAT_VERSION_KEY = "formatVersion"
        private const val CREATOR_VERSION_KEY = "minimumCreatorVersion"

        /**
         * The format version of Kubriko Creator's first release.
         */
        internal const val FIRST_VERSION = 40

        /**
         * Every change to the format since the first release, oldest first.
         */
        internal val MIGRATIONS = emptyList<FormatMigration>()

        /**
         * The format version this Kubriko Creator reads and writes.
         */
        public val CURRENT_VERSION: Int = FIRST_VERSION + MIGRATIONS.size

        private val json = Json { prettyPrint = true }
    }
}
