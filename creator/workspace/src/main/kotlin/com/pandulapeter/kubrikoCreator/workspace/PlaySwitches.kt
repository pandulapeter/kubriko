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

import com.pandulapeter.kubrikoCreator.actors.codegen.ManagerTypeCodeGenerator
import com.pandulapeter.kubrikoCreator.commands.PlayTarget
import com.pandulapeter.kubrikoCreator.gradle.EntryPoint
import com.pandulapeter.kubrikoCreator.project.ProjectTree
import com.pandulapeter.kubrikoCreator.template.GameTarget
import com.pandulapeter.kubrikoCreator.template.ProjectUpgrader
import java.io.File

/**
 * Tells which of the generated wiring's switches the game's code never sets, so that what Kubriko Creator plays the game with
 * (the Scene and beat it starts at, and the Log Blocks) doesn't reach it: the template's entry points set them, and one laid
 * out by hand does only if somebody wrote so.
 *
 * @param entryPoints What the project can start, or null before Gradle has named it, when the template's own files are looked at.
 */
internal class PlaySwitches(
    private val rootDirectory: File,
    private val entryPoints: () -> EntryPoints?,
) {
    private val upgrader = ProjectUpgrader(rootDirectory)

    /**
     * Those of [switches] nothing sets when the game is played on [kind] from [started], or from the one that is chosen, and what doesn't. Reads the disk: the template's
     * file where the game starts from that, and otherwise all of the project's own Kotlin, since any of it may set them.
     *
     * @throws java.io.IOException If a file can't be read.
     */
    fun unsetOn(kind: PlayTarget.Kind, switches: Set<String>, started: EntryPoint? = null): Unset {
        val templateFiles = upgrader.entryPointFiles()
        val entryPoint = started ?: entryPoints()?.chosen?.get(kind.entryPointKind)
        val templateFile = templateFiles[kind.gameTarget]?.takeIf { entryPoint == null || entryPoint.modulePath == TargetPlayers.templateModuleOf(kind.gameTarget) }
        if (templateFile != null) {
            val text = File(rootDirectory, templateFile).readText()
            return Unset(switches.filterTo(LinkedHashSet()) { !isSet(it, text) }, templateFile)
        }
        val unset = switches.toMutableSet()
        val others = templateFiles.values.mapTo(HashSet()) { File(rootDirectory, it) }
        ProjectTree.walk(rootDirectory, skipped = creatorDirectories)
            .filter { it.extension == "kt" && it.isFile && it !in others }
            .takeWhile { unset.isNotEmpty() }
            .forEach { file -> file.readText().let { text -> unset.removeAll { isSet(it, text) } } }
        return Unset(unset, entryPoint?.nameIn(rootDirectory) ?: rootDirectory.name)
    }

    /**
     * What the entry point the game starts from on [kind] goes by, as long as it is the same one.
     */
    fun entryPointOn(kind: PlayTarget.Kind): String = entryPoints()?.chosen?.get(kind.entryPointKind)?.id ?: kind.name

    /**
     * Whether [text] assigns [switch] of the wiring, by its full name, or by its own where the wiring is what names are looked up in.
     * A Kubriko instance has a parameter of the same name as one of them.
     */
    private fun isSet(switch: String, text: String) = Regex("""\b$WIRING\s*\.\s*$switch\s*=(?!=)""").containsMatchIn(text) ||
        (wiringScope.containsMatchIn(text) && Regex("""(^|[{;])\s*$switch\s*=(?!=)""", RegexOption.MULTILINE).containsMatchIn(text))

    /**
     * @param switches The switches that aren't set, by the names of the wiring's fields.
     * @param by What starts the game without setting them: a file's path, or a module.
     */
    data class Unset(val switches: Set<String>, val by: String)

    private companion object {
        const val WIRING = ManagerTypeCodeGenerator.WIRING_NAME
        val creatorDirectories = setOf(".kubriko", "generated")
        val wiringScope = Regex("""\bwith\s*\(\s*$WIRING\s*\)|\b$WIRING\s*\.\s*(apply|run)\b|\bimport\s+[\w.]+\.$WIRING\.""")
    }
}

private val PlayTarget.Kind.gameTarget
    get() = when (this) {
        PlayTarget.Kind.DESKTOP -> GameTarget.DESKTOP
        PlayTarget.Kind.WEB -> GameTarget.WEB
        PlayTarget.Kind.ANDROID -> GameTarget.ANDROID
        PlayTarget.Kind.IOS -> GameTarget.IOS
    }

/**
 * What is started on a place of this kind.
 */
internal val PlayTarget.Kind.entryPointKind
    get() = when (this) {
        PlayTarget.Kind.DESKTOP -> EntryPoint.Kind.DESKTOP
        PlayTarget.Kind.WEB -> EntryPoint.Kind.WEB
        PlayTarget.Kind.ANDROID -> EntryPoint.Kind.ANDROID
        PlayTarget.Kind.IOS -> EntryPoint.Kind.IOS
    }
