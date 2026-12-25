/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.template

import com.pandulapeter.kubrikoCreator.actors.codegen.BlockCodeGenerator
import com.pandulapeter.kubrikoCreator.actors.codegen.ManagerTypeCodeGenerator
import com.pandulapeter.kubrikoCreator.actors.codegen.ScenesCodeGenerator
import com.pandulapeter.kubrikoCreator.actors.store.BlockTypeStore
import com.pandulapeter.kubrikoCreator.foundation.EditorMutation
import com.pandulapeter.kubrikoCreator.foundation.writeTextAtomically
import com.pandulapeter.kubrikoCreator.project.ProjectInspector
import com.pandulapeter.kubrikoCreator.project.withUnixLineBreaks
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import java.io.File
import java.io.IOException

/**
 * Brings the template files of an opted-in project (which belong to the user after creation) up to what this version of
 * Kubriko Creator needs, recorded as the `templateVersion` of `.kubriko/project.json`.
 *
 * Each version is a [TemplateStep] per file it changes ([TemplateSteps]). A file is only changed when it still looks like
 * the template's, as each step defines; a file that already has a step's change counts as done for it, whoever made it,
 * and a file one of whose steps can't be made is left to the user, with none of its steps made.
 */
public class ProjectUpgrader(
    private val rootDirectory: File,
) {
    private val settingsFile get() = File(rootDirectory, BlockTypeStore.SETTINGS_FILE)

    /**
     * Whether the project's files came from a template, whose shape they may still have.
     */
    internal val isFromTemplate: Boolean get() = recordedVersion() != null

    /**
     * What it takes to bring the project up to [CURRENT_VERSION], without changing anything.
     */
    public fun check(): TemplateUpgrade {
        val settings = readSettings() ?: return TemplateUpgrade.UpToDate
        if ((recordedVersion() ?: CURRENT_VERSION) >= CURRENT_VERSION) return TemplateUpgrade.UpToDate
        val context = contextOf(settings) ?: return TemplateUpgrade.UpToDate
        val changes = mutableListOf<ProposedFileChange>()
        val byHand = mutableListOf<String>()
        val doneOrProposedPaths = HashSet<String>()
        TemplateSteps.FILES.forEach { file ->
            val path = file.path(context)
            val existing = context.read(path)
            val text = existing ?: when (file.whenMissing) {
                UpgradedFile.WhenMissing.BY_HAND -> {
                    byHand += path
                    return@forEach
                }
                UpgradedFile.WhenMissing.SKIP -> return@forEach
                UpgradedFile.WhenMissing.CREATE_EMPTY -> ""
            }
            file.deletion?.takeIf { it.requiredPath(context) in doneOrProposedPaths && it.isTemplates(text, context) }?.let {
                changes += ProposedFileChange(path, text, after = null)
            }
            var upgraded: String? = text
            var isChanged = false
            for (step in file.steps) {
                val current = upgraded ?: break
                if (step.isPossible(context) && !step.isDone(current, context)) {
                    upgraded = step.change(current, context)
                    isChanged = true
                }
            }
            when {
                !isChanged -> doneOrProposedPaths += path
                upgraded == null -> byHand += path
                else -> {
                    changes += ProposedFileChange(path, text, upgraded, isNew = existing == null)
                    doneOrProposedPaths += path
                }
            }
        }
        return if (changes.isEmpty() && byHand.isEmpty()) TemplateUpgrade.UpToDate else TemplateUpgrade.Needed(changes, byHand)
    }

    /**
     * Makes exactly the changes of [confirmed], which an earlier [check] returned and the user saw, if every file is still
     * as they found it, and none of them otherwise; records the new template version once nothing is left to do by hand.
     *
     * @return Whether they were made.
     * @throws FileChangeException If a file couldn't be changed, with the ones changed before it put back.
     */
    @EditorMutation
    public fun apply(confirmed: TemplateUpgrade.Needed): Boolean {
        if (!applyAll(rootDirectory, confirmed.changes)) return false
        try {
            recordVersionIfUpToDate()
        } catch (_: IOException) {
            // The upgrade itself is made, and the next check records the version.
        }
        return true
    }

    /**
     * The files [apply] changes for [confirmed], by their paths from the project's root.
     */
    public fun pathsOf(confirmed: TemplateUpgrade.Needed): List<String> = confirmed.changes.map { it.path } + settingsFile.relativeTo(rootDirectory).invariantSeparatorsPath

    /**
     * Records the template version when the files need nothing more, as in a project upgraded by hand: the current one, or
     * the last one before a step the project can't have yet ([TemplateStep.isPossible]).
     */
    public fun recordVersionIfUpToDate() {
        val recorded = recordedVersion()?.takeIf { it < CURRENT_VERSION } ?: return
        val context = readSettings()?.let(::contextOf)
        val reachable = TemplateSteps.FILES.flatMap { it.steps }.filter { context != null && !it.isPossible(context) }.minOfOrNull { it.version - 1 } ?: CURRENT_VERSION
        if (recorded < reachable && check() == TemplateUpgrade.UpToDate) recordVersion(reachable)
    }

    /**
     * The path of the file the game starts from on [target] if that is there and doesn't set the beat the story starts at, or null.
     *
     * @throws IOException If a file can't be read.
     */
    public fun entryPointWithoutBeat(target: GameTarget): String? {
        val context = readSettings()?.let(::contextOf) ?: return null
        val path = when (target) {
            GameTarget.DESKTOP -> context.mainPath
            GameTarget.WEB -> context.webMainPath
            GameTarget.ANDROID -> context.androidActivityPath
            GameTarget.IOS -> context.iosViewControllerPath
        }
        return path.takeIf { context.read(it)?.let(FirstBeatOverrideUpgrade::setsBeat) == false }
    }

    /**
     * The package the project's template files are in, or null if it isn't opted in.
     */
    internal val packageName: String? get() = readSettings()?.get("packageName")?.jsonPrimitive?.content

    private fun contextOf(settings: JsonObject) = settings["packageName"]?.jsonPrimitive?.content?.let { packageName ->
        TemplateContext(packageName, sourceDirectory = settings["sourceDirectory"]?.jsonPrimitive?.content ?: "src/commonMain/kotlin", ::read) { ProjectInspector.nameOf(rootDirectory) }
    }

    private fun read(path: String) = File(rootDirectory, path).takeIf { it.isFile }?.readText()?.withUnixLineBreaks()

    /**
     * The version of the template files the project has, or null if it has none, since it isn't opted in or was made without a
     * template.
     */
    private fun recordedVersion() = readSettings()?.let { it["templateVersion"]?.jsonPrimitive?.intOrNull ?: 1 }?.takeIf { it > BlockTypeStore.NOT_FROM_TEMPLATE }

    private fun readSettings() = settingsFile.takeIf { it.isFile }?.let { runCatching { json.parseToJsonElement(it.readText()).jsonObject }.getOrNull() }

    private fun recordVersion(version: Int) {
        val settings = readSettings() ?: return
        settingsFile.writeTextAtomically(json.encodeToString(JsonObject.serializer(), JsonObject(settings + ("templateVersion" to JsonPrimitive(version)))) + "\n")
    }

    public companion object {
        /**
         * The template version the newest [TemplateStep] brings a project to, which new projects start at.
         */
        public val CURRENT_VERSION: Int = TemplateSteps.FILES.flatMap { it.steps }.maxOf { it.version }
        private val cacheProperties = listOf("org.gradle.configuration-cache", "org.gradle.caching")
        private const val APPLICATION_MAIN = "fun main() = application {"
        private const val LOGGING_SWITCH = "${ManagerTypeCodeGenerator.WIRING_NAME}.${ManagerTypeCodeGenerator.LOGGING_FLAG}"
        private const val FIRST_SCENE_SWITCH = "${ManagerTypeCodeGenerator.WIRING_NAME}.${ManagerTypeCodeGenerator.FIRST_SCENE_FLAG}"
        private const val SCENE_LOADER_TEMPLATE = "upgrades/SceneLoader-2.kt.template"
        private val json = Json { prettyPrint = true }
        private val scenePathPattern = Regex("\"${ScenesCodeGenerator.SCENE_DIRECTORY}/([^\"/]+)\\.json\"")
        private val pluginManagerImports = mapOf(
            "CollisionManager" to "import com.pandulapeter.kubriko.collision.CollisionManager",
            "KeyboardInputManager" to "import com.pandulapeter.kubriko.keyboardInput.KeyboardInputManager",
        )

        /**
         * [text] (a `Game.kt`) without the plugin Managers it creates (and their imports), which `KubrikoWiring` creates
         * when the game uses them, or null if it creates them in a way that doesn't look like the template's.
         */
        internal fun withoutPluginManagers(text: String): String? {
            val withoutManagers = text.lines().filterNot { line -> pluginManagerImports.keys.any { line.trim() == "$it.newInstance()," } }
            val withoutImports = withoutManagers.filterNot { line ->
                pluginManagerImports.any { (name, import) -> line.trim() == import && withoutManagers.none { name in it && !it.startsWith("import ") } }
            }
            return withoutImports.joinToString("\n").takeIf(::createsNoPluginManagers)
        }

        internal fun createsNoPluginManagers(text: String) = pluginManagerImports.keys.none { "$it.newInstance(" in text }

        /**
         * Whether [text] (a `Game.kt`) passes the generated Managers to Kubriko without a `SceneLoader` of its own.
         */
        internal fun loadsScenesThroughWiring(text: String) = ManagerTypeCodeGenerator.WIRING_NAME in text && text.lines().none { it.isSceneLoader }

        /**
         * [text] (a `Game.kt`) with its `SceneLoader` replaced by the generated Managers loading the same first Scene (and
         * any generated Managers it created already dropped, since they are created again there), or null if it doesn't
         * look like the template's.
         */
        internal fun withScenesLoadedByWiring(text: String, wiringImport: String): String? {
            val lines = text.lines()
            if (lines.count { "Kubriko.newInstance(" in it } != 1) return null
            val start = lines.indexOfFirst { "Kubriko.newInstance(" in it }
            val sceneLoaders = lines.indices.filter { it > start && lines[it].isSceneLoader }
            if (sceneLoaders.size != 1) return null
            val sceneLoader = sceneLoaders.single()
            if (!lines[sceneLoader].trimEnd().endsWith("),")) return null
            val firstScene = scenePathPattern.find(lines[sceneLoader])?.groupValues?.get(1) ?: return null
            val indent = lines[sceneLoader].takeWhile { it == ' ' }
            val wiring = "*${ManagerTypeCodeGenerator.WIRING_NAME}.createManagers("
            val changed = lines.mapIndexedNotNull { index, line ->
                when {
                    index == sceneLoader -> "$indent${wiring}firstScene = ${BlockCodeGenerator.stringLiteral(firstScene)}).toTypedArray(),"
                    index > start && line.trim() == "$wiring).toTypedArray()," -> null
                    else -> line
                }
            }
            return if (wiringImport in changed) changed.joinToString("\n") else withImport(changed, wiringImport)
        }

        /**
         * [text] (a `GameEntryPoint.kt`) handing the generated Managers to the Scene editor, or null if it doesn't look
         * like the template's.
         */
        internal fun withManagersHandedToTheSceneEditor(text: String, wiringImport: String): String? {
            val lines = text.lines()
            if ("createCustomManagers" in text) return null
            val serializationLines = lines.indices.filter { lines[it].trimStart().startsWith("override fun createSerializationManager()") && lines[it].trimEnd().endsWith(")") }
            if (serializationLines.size != 1) return null
            val line = serializationLines.single()
            val indent = lines[line].takeWhile { it == ' ' }
            val withOverride = lines.toMutableList().apply {
                addAll(line + 1, listOf("", "${indent}override fun createCustomManagers() = ${ManagerTypeCodeGenerator.WIRING_NAME}.createManagers(isInSceneEditor = true)"))
            }
            return withImport(withOverride, wiringImport)
        }

        internal fun setsCaches(text: String) = cacheProperties.none { text.lacksProperty(it) }

        /**
         * [text] (a `gradle.properties`) with the caches it doesn't set turned on.
         */
        internal fun withCaches(text: String) = (text.lines().dropLastWhile { it.isBlank() } + cacheProperties.filter { text.lacksProperty(it) }.map { "$it=true" })
            .joinToString("\n", postfix = "\n")

        private fun String.lacksProperty(key: String) = lines().none { line -> line.trimStart().startsWith(key) && line.trimStart().removePrefix(key).trimStart().let { it.startsWith("=") || it.startsWith(":") } }

        internal fun turnsLoggingOn(text: String) = LOGGING_SWITCH in text

        internal fun overridesFirstScene(text: String) = FIRST_SCENE_SWITCH in text

        /**
         * [text] (a desktop `Main.kt`) also setting the Scene the game starts with from the play session's system property,
         * right after it turns the Log Blocks on ([withLoggingTurnedOn], made first if it doesn't yet), or null if it can't be.
         */
        internal fun withFirstSceneOverride(text: String, wiringImport: String): String? {
            val withLogging = if (turnsLoggingOn(text)) text else withLoggingTurnedOn(text, wiringImport) ?: return null
            if (overridesFirstScene(withLogging)) return withLogging
            val lines = withLogging.lines().toMutableList()
            val logging = lines.indexOfFirst { LOGGING_SWITCH in it }.takeIf { lines.count { line -> LOGGING_SWITCH in line } == 1 } ?: return null
            val indent = lines[logging].takeWhile { it == ' ' }
            lines.add(logging + 1, "$indent$FIRST_SCENE_SWITCH = System.getProperty(\"${ManagerTypeCodeGenerator.FIRST_SCENE_PROPERTY}\")")
            return lines.joinToString("\n")
        }

        /**
         * [text] (a desktop `Main.kt`) turning the Log Blocks on from the play session's system property before the application
         * starts, or null if its `main` isn't the template's `application` expression at the end of the file.
         */
        internal fun withLoggingTurnedOn(text: String, wiringImport: String): String? {
            val lines = text.lines()
            val main = lines.indexOf(APPLICATION_MAIN).takeIf { it >= 0 && lines.count { line -> line == APPLICATION_MAIN } == 1 } ?: return null
            if (!isBodyEndingTheFile(lines, main)) return null
            val end = lines.indexOfLast { it.isNotBlank() }
            val body = lines.subList(main + 1, end + 1).map { if (it.isEmpty()) it else "    $it" }
            val changed = lines.subList(0, main) +
                listOf("fun main() {", "    $LOGGING_SWITCH = System.getProperty(\"${ManagerTypeCodeGenerator.LOGGING_PROPERTY}\").toBoolean()", "    application {") +
                body + "}" + lines.subList(end + 1, lines.size)
            return if (wiringImport in changed) changed.joinToString("\n") else withImport(changed, wiringImport)
        }

        /**
         * The `SceneLoader.kt` that templates before version 3 created in [packageName].
         */
        internal fun templateSceneLoader(packageName: String) = TemplateRenderer.renderContent(TemplateFiles.readResource(SCENE_LOADER_TEMPLATE), mapOf("PACKAGE" to packageName))

        private val String.isSceneLoader get() = trimStart().startsWith("SceneLoader(")

        /**
         * [lines] with [import] among their imports in the order ktlint keeps them (`java`, `javax`, and `kotlin` last), or
         * after the package line if they have none.
         */
        internal fun withImport(lines: List<String>, import: String): String {
            val nextImport = lines.indexOfFirst { it.startsWith("import ") && importOrderOf(it) > importOrderOf(import) }
            val lastImport = lines.indexOfLast { it.startsWith("import ") }
            val packageLine = lines.indexOfFirst { it.startsWith("package ") }
            val result = lines.toMutableList()
            when {
                nextImport >= 0 -> result.add(nextImport, import)
                lastImport >= 0 -> result.add(lastImport + 1, import)
                packageLine >= 0 -> result.addAll(packageLine + 1, listOf("", import))
                else -> result.addAll(0, listOf(import, ""))
            }
            return result.joinToString("\n")
        }

        private fun importOrderOf(import: String) = import.removePrefix("import ").let { name ->
            (if (lastImportPrefixes.any { name.startsWith(it) }) "1" else "0") + name
        }

        private val lastImportPrefixes = listOf("java.", "javax.", "kotlin.")

        /**
         * Whether the declaration on [line] of [lines] ends the file: every line after it until the file's last `}` is
         * blank or indented, so nothing else is declared after it.
         */
        internal fun isBodyEndingTheFile(lines: List<String>, line: Int): Boolean {
            val end = lines.indexOfLast { it.isNotBlank() }
            return end > line && lines[end] == "}" && (line + 1 until end).all { lines[it].isBlank() || lines[it].first().isWhitespace() }
        }
    }
}
