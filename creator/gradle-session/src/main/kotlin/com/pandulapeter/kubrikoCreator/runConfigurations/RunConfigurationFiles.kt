/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.runConfigurations

import org.w3c.dom.Element
import org.xml.sax.InputSource
import org.xml.sax.SAXException
import org.xml.sax.helpers.DefaultHandler
import java.io.File
import java.io.IOException
import java.io.StringReader
import javax.xml.XMLConstants
import javax.xml.parsers.DocumentBuilderFactory

/**
 * Reads the run configurations IntelliJ keeps of the project in [rootDirectory]: those shared in `.run/` and
 * `.idea/runConfigurations/`, then this computer's in `.idea/workspace.xml`, which IntelliJ writes whenever it likes and which is
 * only ever read. A file that can't be read or isn't IntelliJ's has none.
 */
internal class RunConfigurationFiles(private val rootDirectory: File) {

    /**
     * Those that start one entry point, as the build has it or with properties of their own, the shared ones first, by their files'
     * names. One that asks for more (other tasks, options, or a JVM of Gradle's own) is left out, and so is one IntelliJ made by
     * itself for a click beside the code. Reads the disk.
     */
    fun read(): List<RunConfiguration> {
        val shared = SHARED_FOLDERS.flatMap { folder -> File(rootDirectory, folder).listFiles { file -> file.isFile && file.extension == "xml" }.orEmpty().sortedBy { it.name } }
        return (shared + File(rootDirectory, WORKSPACE_FILE)).flatMap(::configurationsIn)
    }

    private fun configurationsIn(file: File): List<RunConfiguration> {
        val root = try {
            file.takeIf { it.isFile }?.readText()?.let(::parse)
        } catch (_: IOException) {
            null
        } catch (_: SAXException) {
            null
        } ?: return emptyList()
        val holders = if (root.tagName == COMPONENT) listOf(root) else root.children(COMPONENT).filter { it.getAttribute("name") == "RunManager" }
        return holders.flatMap { it.children("configuration") }
            .filter { it.getAttribute("default") != "true" && it.getAttribute("temporary") != "true" && it.getAttribute("name").isNotBlank() }
            .mapNotNull(::configurationOf)
    }

    private fun configurationOf(element: Element): RunConfiguration? {
        val name = element.getAttribute("name")
        return when (element.getAttribute("type")) {
            "GradleRunConfiguration" -> element.children("ExternalSystemSettings").firstOrNull()?.let { gradleOf(name, it) }
            "AndroidRunConfigurationType" -> element.children("module").firstOrNull()?.getAttribute("name")?.ifEmpty { null }?.let { RunConfiguration.Android(name, it) }
            // The Kotlin Multiplatform plugin's, and the one of JetBrains' own Xcode support that replaced it.
            "KmmRunConfiguration" -> iosOf(name, project = element.getAttribute("XCODE_PROJECT").substringAfterLast('/').removeSuffix(".xcodeproj"), scheme = element.getAttribute("XCODE_SCHEME"))
            "AppleRunConfiguration" -> iosOf(name, project = element.getAttribute("PROJECT_NAME"), scheme = element.getAttribute("SCHEME_NAME"))
            else -> null
        }
    }

    private fun iosOf(name: String, project: String, scheme: String) = if (project.isEmpty() || scheme.isEmpty()) null else RunConfiguration.Ios(name, project, scheme)

    private fun gradleOf(name: String, settings: Element): RunConfiguration? {
        val options = settings.children("option").associateBy { it.getAttribute("name") }
        val arguments = GradleParameters.propertiesIn(options["scriptParameters"]?.getAttribute("value").orEmpty(), rootDirectory.absolutePath)
        val asksForMore = arguments == null || !options["vmOptions"]?.getAttribute("value").isNullOrBlank()
        val task = options["taskNames"]?.children("list")?.firstOrNull()?.children("option")?.map { it.getAttribute("value").trim() }?.singleOrNull()
        val module = modulePathOf(options["externalProjectPath"]?.getAttribute("value").orEmpty())
        if (asksForMore || task.isNullOrEmpty() || ' ' in task || module == null) return null
        // A task written without its module is looked for from the folder the configuration runs in.
        return RunConfiguration.Gradle(name, if (task.startsWith(':')) task else "$module:$task", arguments)
    }

    /**
     * The Gradle path a module in [folder] has where the project's modules are named after their folders, without the last colon of
     * the root's, or null for a folder outside the project.
     */
    private fun modulePathOf(folder: String): String? = when {
        folder == PROJECT_FOLDER -> ""
        folder.startsWith("$PROJECT_FOLDER/") -> folder.removePrefix(PROJECT_FOLDER).trimEnd('/').replace('/', ':')
        else -> null
    }

    private fun Element.children(tagName: String): List<Element> = (0 until childNodes.length).mapNotNull { childNodes.item(it) as? Element }.filter { it.tagName == tagName }

    /**
     * The root element of [text], which may come from anyone, so nothing it names is loaded.
     */
    private fun parse(text: String): Element {
        val factory = DocumentBuilderFactory.newInstance()
        factory.setFeature(XMLConstants.FEATURE_SECURE_PROCESSING, true)
        factory.setFeature("http://apache.org/xml/features/disallow-doctype-decl", true)
        val builder = factory.newDocumentBuilder()
        // The one it has without another prints what it finds.
        builder.setErrorHandler(DefaultHandler())
        return builder.parse(InputSource(StringReader(text))).documentElement
    }

    private companion object {
        const val WORKSPACE_FILE = ".idea/workspace.xml"
        val SHARED_FOLDERS = listOf(".run", ".idea/runConfigurations")
        const val COMPONENT = "component"
        const val PROJECT_FOLDER = GradleParameters.PROJECT_FOLDER
    }
}
