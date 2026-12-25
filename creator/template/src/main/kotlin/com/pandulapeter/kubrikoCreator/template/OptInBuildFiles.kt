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

import com.pandulapeter.kubrikoCreator.actors.KotlinText
import com.pandulapeter.kubrikoCreator.project.BuildScript
import com.pandulapeter.kubrikoCreator.project.VersionCatalog

/**
 * The build files a project being opted in changes, as they are after the changes made so far: the version [catalog], the build
 * file of the module with the game's code ([moduleText]), and the root project's ([rootText], null if the module is the root).
 *
 * @param pluginCode The code of the project's own Gradle plugins, which may apply plugins and add libraries for its modules. It
 *   is only searched for their names, since what it does takes running it.
 */
internal class OptInBuildFiles(
    var catalog: String,
    var moduleText: String,
    var rootText: String?,
    private val pluginCode: String,
) {
    private val hasPluginsOfItsOwn get() = pluginCode.isNotEmpty() && pluginIdsIn(moduleText).any { it !in pluginIdsOfOthers }

    /**
     * Applies the Gradle plugin [id] in the module if nothing seems to.
     *
     * @param versionedLike The plugins released together with it, one of which the project has already.
     * @return Whether it is applied now, by the build file or a plugin of the project's own.
     */
    fun apply(id: String, alias: String, versionedLike: List<String>): Boolean {
        val shortName = id.removePrefix(KOTLIN_PLUGIN_PREFIX).takeIf { it != id }
        val known = VersionCatalog.aliasOfPlugin(catalog, id)
        fun isNamedIn(text: String) = "\"$id\"" in text || (shortName != null && "kotlin(\"$shortName\")" in text) || (known != null && BuildScript.refersTo(text, pluginAccessorOf(known)))
        if (isNamedIn(KotlinText.withoutComments(moduleText))) return true
        if (hasPluginsOfItsOwn && (isNamedIn(pluginCode) || (known != null && "\"$known\"" in pluginCode))) return true
        val version = versionedLike.firstNotNullOfOrNull { VersionCatalog.versionOfPlugin(catalog, it) }
        if (known == null && version != null && VersionCatalog.hasEntry(catalog, VersionCatalog.PLUGINS, alias)) return false
        if (known != null || version != null) {
            val line = "alias(${pluginAccessorOf(known ?: alias)})"
            val changedModule = withPlugin(moduleText, line) ?: return false
            if (known == null) catalog = VersionCatalog.withEntry(catalog, VersionCatalog.PLUGINS, alias, "{ id = \"$id\", $version }")
            moduleText = changedModule
            rootText?.let { root -> if (NOT_APPLIED in root && !isNamedIn(root)) rootText = withPlugin(root, line + NOT_APPLIED) ?: root }
            return true
        }
        return shortName != null && applyByVersion(shortName, versionedLike)
    }

    /**
     * Applies the Kotlin plugin [shortName] in a project that writes the version of its Kotlin plugins in its build files.
     */
    private fun applyByVersion(shortName: String, versionedLike: List<String>): Boolean {
        val line = "kotlin(\"$shortName\")"
        val versions = versionedLike.map { Regex("""kotlin\("${Regex.escape(it.removePrefix(KOTLIN_PLUGIN_PREFIX))}"\)( version "[^"]+")""") }
        fun versionIn(text: String) = versions.firstNotNullOfOrNull { it.find(text)?.groupValues?.get(1) }
        versionIn(moduleText)?.let { version ->
            moduleText = withPlugin(moduleText, line + version) ?: return false
            return true
        }
        val root = rootText ?: return false
        val version = versionIn(root) ?: return false
        val changedModule = withPlugin(moduleText, line) ?: return false
        if (line !in root) rootText = withPlugin(root, line + version + NOT_APPLIED) ?: return false
        moduleText = changedModule
        return true
    }

    /**
     * Has the code of [sourceSet] use the Compose resources library, if nothing seems to add it.
     *
     * @return Whether the build file had a place for it.
     */
    fun addResourcesLibrary(sourceSet: String): Boolean {
        val known = VersionCatalog.aliasOfLibrary(catalog, RESOURCES_GROUP, RESOURCES_LIBRARY)
        val names = listOfNotNull(COMPOSE_RESOURCES, known?.let(VersionCatalog::accessorOf))
        if (names.any { BuildScript.refersTo(moduleText, it) }) return true
        if (hasPluginsOfItsOwn && (names.any { BuildScript.refersTo(pluginCode, it) } || (known != null && "\"$known\"" in pluginCode))) return true
        val version = VersionCatalog.versionOfPlugin(catalog, COMPOSE_PLUGIN).takeUnless { VersionCatalog.hasEntry(catalog, VersionCatalog.LIBRARIES, RESOURCES_ALIAS) }
        val accessor = when {
            known != null -> VersionCatalog.accessorOf(known)
            version != null -> VersionCatalog.accessorOf(RESOURCES_ALIAS)
            else -> COMPOSE_RESOURCES
        }
        moduleText = BuildScript.withDependencies(moduleText, added = listOf(accessor), removed = emptyList(), sourceSet = sourceSet) ?: return false
        if (known == null && version != null) {
            catalog = VersionCatalog.withEntry(catalog, VersionCatalog.LIBRARIES, RESOURCES_ALIAS, "{ module = \"$RESOURCES_GROUP:$RESOURCES_LIBRARY\", $version }")
        }
        return true
    }

    /**
     * Puts the `Res` class of the module's resources into [packageName].
     */
    fun setResourcesPackage(packageName: String) {
        val line = "    packageOfResClass = \"$packageName\""
        val lines = moduleText.lines()
        val block = lines.indexOfFirst { it.trimEnd() == RESOURCES_BLOCK }
        moduleText = if (block < 0) BuildFileLines.withAppended(moduleText, "$RESOURCES_BLOCK\n$line\n}\n") else (lines.take(block + 1) + line + lines.drop(block + 1)).joinToString("\n")
    }

    companion object {
        const val COMPOSE_PLUGIN = "org.jetbrains.compose"
        const val COMPOSE_COMPILER_PLUGIN = "org.jetbrains.kotlin.plugin.compose"
        const val SERIALIZATION_PLUGIN = "org.jetbrains.kotlin.plugin.serialization"

        /**
         * The Kotlin plugins that others are released together with, one of which every Kubriko game has.
         */
        val KOTLIN_PLUGINS = listOf("org.jetbrains.kotlin.multiplatform", "org.jetbrains.kotlin.jvm")
        private const val KOTLIN_PLUGIN_PREFIX = "org.jetbrains.kotlin."
        private const val NOT_APPLIED = " apply false"
        private const val PLUGINS_BLOCK = "plugins {"
        private const val RESOURCES_BLOCK = "compose.resources {"
        private const val COMPOSE_RESOURCES = "compose.components.resources"
        private const val RESOURCES_ALIAS = "compose-resources"
        private const val RESOURCES_GROUP = "org.jetbrains.compose.components"
        private const val RESOURCES_LIBRARY = "components-resources"
        private val pluginId = Regex("""\bid\(\s*"([^"]+)"\s*\)""")
        private val pluginIdsOfOthers = KOTLIN_PLUGINS + listOf(COMPOSE_PLUGIN, COMPOSE_COMPILER_PLUGIN, SERIALIZATION_PLUGIN)

        private fun pluginIdsIn(text: String) = pluginId.findAll(KotlinText.withoutComments(text)).map { it.groupValues[1] }

        private fun pluginAccessorOf(alias: String) = VersionCatalog.accessorOf("plugins-$alias")

        /**
         * [text] (a build file) with [line] at the end of its `plugins` block, or null if it has none.
         */
        private fun withPlugin(text: String, line: String): String? {
            val lines = text.lines()
            val start = lines.indexOfFirst { it.trimEnd() == PLUGINS_BLOCK }.takeIf { it >= 0 } ?: return null
            val end = BuildScript.blockEnd(lines, start) ?: return null
            val last = (start + 1 until end).lastOrNull { lines[it].isNotBlank() }
            val indent = last?.let { lines[it].takeWhile(Char::isWhitespace) } ?: "    "
            val position = (last ?: start) + 1
            return (lines.take(position) + (indent + line) + lines.drop(position)).joinToString("\n")
        }
    }
}
