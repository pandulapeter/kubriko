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

import androidx.compose.ui.test.ExperimentalTestApi
import com.pandulapeter.kubrikoCreator.actors.NameProblem
import com.pandulapeter.kubrikoCreator.actors.PlacementProblem
import com.pandulapeter.kubrikoCreator.actors.sentences.BlockPhrase
import com.pandulapeter.kubrikoCreator.actors.sentences.ConditionPhrase
import com.pandulapeter.kubrikoCreator.actors.sentences.EventPhrase
import com.pandulapeter.kubrikoCreator.actors.sentences.ValuePhrase
import com.pandulapeter.kubrikoCreator.commands.CommandProblem
import com.pandulapeter.kubrikoCreator.commands.LookupProblem
import com.pandulapeter.kubrikoCreator.commands.Rejection
import com.pandulapeter.kubrikoCreator.commands.myBlocks.MyBlockProblem
import com.pandulapeter.kubrikoCreator.commands.resources.SpriteProblem
import com.pandulapeter.kubrikoCreator.foundation.DomainText
import com.pandulapeter.kubrikoCreator.foundation.englishWith
import com.pandulapeter.kubrikoCreator.git.GitStatus
import com.pandulapeter.kubrikoCreator.project.GameSettingsProblem
import com.pandulapeter.kubrikoCreator.project.IdentityProblem
import com.pandulapeter.kubrikoCreator.project.ProjectProblem
import com.pandulapeter.kubrikoCreator.sceneRuntime.SceneProblem
import com.pandulapeter.kubrikoCreator.sceneRuntime.SceneStatus
import com.pandulapeter.kubrikoCreator.screenplay.ScreenplayStyle
import com.pandulapeter.kubrikoCreator.sprites.SpriteSheetProblem
import com.pandulapeter.kubrikoCreator.template.CreationStep
import com.pandulapeter.kubrikoCreator.template.OptInProblem
import com.pandulapeter.kubrikoCreator.template.OptInStep
import com.pandulapeter.kubrikoCreator.template.TargetProblem
import com.pandulapeter.kubrikoCreator.template.TemplateProblem
import com.pandulapeter.kubrikoCreator.testing.creatorSourceRoots
import com.pandulapeter.kubrikoCreator.testing.showing
import com.pandulapeter.kubrikoCreator.testing.uiTest
import com.pandulapeter.kubrikoCreator.ui.components.FieldError
import com.pandulapeter.kubrikoCreator.workspace.WorkspaceStatus
import kubriko.creator.generated.resources.Res
import kubriko.creator.generated.resources.error_folder_exists
import org.jetbrains.compose.resources.stringResource
import java.io.File
import kotlin.reflect.KClass
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class DomainTextsTest {
    private val enums = listOf<Pair<KClass<*>, List<DomainText>>>(
        NameProblem::class to NameProblem.entries,
        BlockPhrase::class to BlockPhrase.entries,
        ConditionPhrase::class to ConditionPhrase.entries,
        EventPhrase::class to EventPhrase.entries,
        ValuePhrase::class to ValuePhrase.entries,
        IdentityProblem::class to IdentityProblem.entries,
        GameSettingsProblem::class to GameSettingsProblem.entries,
        ProjectProblem::class to ProjectProblem.entries,
        TemplateProblem::class to TemplateProblem.entries,
        CreationStep::class to CreationStep.entries,
        TargetProblem::class to TargetProblem.entries,
        OptInProblem::class to OptInProblem.entries,
        OptInStep::class to OptInStep.entries,
        SceneProblem::class to SceneProblem.entries,
        SceneStatus::class to SceneStatus.entries,
        GitStatus::class to GitStatus.entries,
        CommandProblem::class to CommandProblem.entries,
        LookupProblem::class to LookupProblem.entries,
        PlacementProblem::class to PlacementProblem.entries,
        SpriteSheetProblem::class to SpriteSheetProblem.entries,
        MyBlockProblem::class to MyBlockProblem.entries,
        SpriteProblem::class to SpriteProblem.entries,
        WorkspaceStatus::class to WorkspaceStatus.entries,
        ScreenplayStyle.Rule::class to ScreenplayStyle.Rule.entries,
    )
    private val entries = enums.flatMap { it.second }

    @Test
    fun everyDomainTextHasAString() {
        entries.forEach { it.resource }
    }

    @Test
    fun everyDomainTextEnumIsListed() {
        val declared = creatorSourceRoots().asSequence()
            .flatMap { it.walkTopDown() }
            .filter { it.isFile && it.extension == "kt" }
            .flatMap { file -> Regex("""enum class (\w+)\([^)]*\)\s*:\s*DomainText\b""").findAll(file.readText()).map { it.groupValues[1] } }
            .toSet()
        assertTrue(declared.isNotEmpty())
        assertEquals(declared, enums.map { it.first.simpleName }.toSet())
    }

    @Test
    fun englishHasTheStringsPlaceholders() {
        val strings = Regex("""<string name="([a-z0-9_]+)">(.*?)</string>""", RegexOption.DOT_MATCHES_ALL)
            .findAll(File("src/main/composeResources/values/strings.xml").readText())
            .associate { it.groupValues[1] to it.groupValues[2] }
        entries.forEach { entry ->
            val string = strings[entry.resource.key]
            assertTrue(string != null, "${entry::class.simpleName}.$entry has no string called ${entry.resource.key}")
            assertEquals(placeholdersOf(string), placeholdersOf(entry.english), "${entry::class.simpleName}.$entry")
        }
    }

    @Test
    @OptIn(ExperimentalTestApi::class)
    fun everyTextIsWordedWithAsManyArgumentsAsItsPlaceholdersForTheUserAndForTheAi() = uiTest {
        val unworded = mutableMapOf<DomainText, String>()
        val worded = mutableMapOf<DomainText, String>()
        fun argumentsOf(text: String) = List(placeholdersOf(text).size) { "<argument ${it + 1}>" }
        showing {
            entries.forEach { entry ->
                val text = stringResource(entry.resource)
                unworded[entry] = text
                worded[entry] = entry.text(argumentsOf(text))
            }
        }
        waitForIdle()
        assertEquals(entries.toSet(), worded.keys)
        entries.forEach { entry ->
            val case = "${entry::class.simpleName}.$entry"
            val arguments = argumentsOf(unworded.getValue(entry))
            assertEquals(arguments.indices.map { "%${it + 1}\$s" }.toSet(), placeholdersOf(unworded.getValue(entry)), case)
            listOf(worded.getValue(entry), entry.englishWith(arguments)).forEach { text ->
                assertTrue(text.isNotBlank() && '%' !in text, "$case: $text")
                arguments.forEach { assertTrue(it in text, "$case leaves $it out: $text") }
            }
        }
    }

    @Test
    fun aRejectionShownUnderAFieldKeepsItsArguments() {
        assertEquals(FieldError(Res.string.error_folder_exists, listOf("enemies")), Rejection(CommandProblem.FOLDER_EXISTS, "enemies").toFieldError())
    }

    private fun placeholdersOf(text: String) = Regex("""%\d+\$[a-z]""").findAll(text).map { it.value }.toSet()
}
