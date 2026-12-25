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

import com.pandulapeter.kubrikoCreator.gradle.EntryPoint
import com.pandulapeter.kubrikoCreator.gradle.ProjectInspectionException
import com.pandulapeter.kubrikoCreator.project.EntryPointSettings
import com.pandulapeter.kubrikoCreator.project.LocalProjectStore
import com.pandulapeter.kubrikoCreator.project.OwnWrites
import com.pandulapeter.kubrikoCreator.project.ProjectProblem
import com.pandulapeter.kubrikoCreator.testing.testDirectory
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import java.io.File
import java.io.IOException
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
class EntryPointChoiceTest {
    private val directory = testDirectory()
    private val localFolder = File(directory, LocalProjectStore.FOLDER)
    private val file = File(localFolder, EntryPointChoice.FILE_NAME)
    private var paths = listOf(":app:desktop", ":editor:model", ":editor:region")
    private var chosenCount = 0

    private fun found(paths: List<String> = this.paths) = desktopEntryPoints(*paths.toTypedArray(), root = directory)

    private fun EntryPointChoice.choose(modulePath: String) = choose(entryPoints.value?.available?.firstOrNull { it.modulePath == modulePath } ?: entryPoint(EntryPoint.Kind.DESKTOP, modulePath, directory))

    private suspend fun EntryPointChoice.awaitPath() = awaitDesktop().modulePath

    private fun used(path: String) = found().let { available -> entryPointsOf(available, desktop = available.single { it.modulePath == path }).copy(defaults = mapOf(EntryPoint.Kind.DESKTOP to available.first())) }

    private fun TestScope.choice(findDesktopModulePaths: suspend () -> List<String> = { paths }): EntryPointChoice {
        val dispatcher = UnconfinedTestDispatcher(testScheduler)
        return EntryPointChoice(directory, CoroutineScope(backgroundScope.coroutineContext + SupervisorJob() + dispatcher), dispatcher, { found(findDesktopModulePaths()) }) { chosenCount++ }
    }

    @Test
    fun theFirstModuleInGradlesOrderIsTheGameUntilAnotherIsChosen() = runTest {
        val choice = choice()
        assertEquals(":app:desktop", choice.awaitPath())
        assertEquals(used(":app:desktop"), choice.entryPoints.value)
        choice.choose(":editor:model")
        assertEquals(":editor:model", choice.awaitPath())
        assertEquals(1, chosenCount)
        assertEquals("""{"chosen":["desktop:editor:model"]}""", file.readText().filterNot { it.isWhitespace() })
    }

    @Test
    fun theChoiceIsKeptForTheNextTime() = runTest {
        choice().choose(":editor:region")
        assertEquals(":editor:region", choice().awaitPath())
    }

    @Test
    fun theGameOfASingleModuleIsInTheRoot() = runTest {
        paths = listOf(":")
        val choice = choice()
        assertEquals(":", choice.awaitPath())
    }

    @Test
    fun choosingTheSameModuleOrOneThatIsntThereChangesNothing() = runTest {
        val choice = choice()
        choice.choose(":app:desktop")
        choice.choose(":tools")
        assertEquals(":app:desktop", choice.awaitPath())
        assertEquals(0, chosenCount)
        assertFalse(file.exists())
    }

    @Test
    fun nothingCanBeChosenBeforeGradleNamesTheModules() = runTest {
        val lookup = CompletableDeferred<List<String>>()
        val choice = choice { lookup.await() }
        choice.choose(":editor:model")
        assertNull(choice.entryPoints.value)
        lookup.complete(paths)
        assertEquals(":app:desktop", choice.awaitPath())
        assertEquals(0, chosenCount)
    }

    @Test
    fun aSavedModuleThatIsGoneMeansTheFirstUntilItIsBack() = runTest {
        choice().choose(":editor:model")
        paths = listOf(":app:desktop")
        assertEquals(":app:desktop", choice().awaitPath())
        paths = listOf(":app:desktop", ":editor:model")
        assertEquals(":editor:model", choice().awaitPath())
    }

    @Test
    fun anUnreadableSavedChoiceMeansTheFirstModule() = runTest {
        localFolder.mkdirs()
        file.writeText("{ not json")
        assertEquals(":app:desktop", choice().awaitPath())
    }

    @Test
    fun aProjectWithoutADesktopModuleIsRejectedWithAReason() = runTest {
        paths = emptyList()
        val exception = assertFailsWith<ProjectInspectionException> { choice().awaitPath() }
        assertEquals(ProjectProblem.NO_DESKTOP_MODULE, exception.reason)
    }

    @Test
    fun aMissingEntryPointIsAskedForAgainTheNextTimeItIsNeeded() = runTest {
        var askedCount = 0
        val choice = choice {
            askedCount++
            paths
        }
        assertNull(choice.await(EntryPoint.Kind.WEB).chosen[EntryPoint.Kind.WEB])
        assertEquals(1, askedCount)
        paths = emptyList()
        assertFailsWith<ProjectInspectionException> { choice.awaitDesktop() }
        paths = listOf(":game")
        assertEquals(":game", choice.awaitPath())
        assertEquals(3, askedCount)
        choice.awaitPath()
        assertEquals(3, askedCount)
    }

    @Test
    fun theModulesAreAskedForAgainAfterTheBuildFilesChangedOnlyOnceTheyAreNeeded() = runTest {
        var lookups = 0
        val choice = choice { lookups++; paths }
        choice.choose(":editor:region")
        choice.onBuildFilesChanged()
        assertEquals(1, lookups)
        paths = listOf(":app:desktop", ":editor:model")
        assertEquals(":app:desktop", choice.awaitPath(), "the chosen module is gone, and nothing else was saved")
        assertEquals(2, lookups)
        assertEquals(used(":app:desktop"), choice.entryPoints.value)
    }

    @Test
    fun theChosenModuleStaysChosenWhenTheModulesAreAskedForAgain() = runTest {
        val choice = choice()
        choice.choose(":editor:model")
        choice.onBuildFilesChanged()
        paths = paths + ":editor:sound"
        assertEquals(":editor:model", choice.awaitPath())
        assertEquals(used(":editor:model"), choice.entryPoints.value)
    }

    @Test
    fun aLookupReplacedWhileItRanIsNotShownAndTheNextOneWaitsForIt() = runTest {
        val first = CompletableDeferred<List<String>>()
        var lookups = 0
        val choice = choice { if (++lookups == 1) first.await() else paths }
        val shown = mutableListOf<EntryPoints?>()
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { choice.entryPoints.collect(shown::add) }
        repeat(2) { choice.onBuildFilesChanged() }
        val path = async(UnconfinedTestDispatcher(testScheduler)) { choice.awaitPath() }
        assertEquals(1, lookups, "Gradle is asked one thing at a time")
        first.complete(listOf(":old"))
        assertEquals(":app:desktop", path.await())
        assertEquals(2, lookups)
        assertEquals(listOf(null, used(":app:desktop")), shown)
    }

    @Test
    fun aLookupThatFailsAfterItWasReplacedLeavesTheNextOneToAnswer() = runTest {
        val first = CompletableDeferred<List<String>>()
        var lookups = 0
        val choice = choice { if (++lookups == 1) first.await() else paths }
        choice.onBuildFilesChanged()
        val path = async(UnconfinedTestDispatcher(testScheduler)) { choice.awaitPath() }
        first.completeExceptionally(IOException("The build file is half written."))
        assertEquals(":app:desktop", path.await())
    }

    @Test
    fun lookupsReplacedBeforeTheyStartedDontStayInTheWorkspacesScope() = runTest {
        val dispatcher = UnconfinedTestDispatcher(testScheduler)
        val job = Job()
        val choice = EntryPointChoice(directory, CoroutineScope(backgroundScope.coroutineContext + job + dispatcher), dispatcher, { found() }) {}
        choice.awaitPath()
        repeat(3) { choice.onBuildFilesChanged() }
        assertEquals(3, job.children.count(), "the loops saving the choice and following the settings, and the one lookup that would run next")
        assertEquals(":app:desktop", choice.awaitPath())
    }

    @Test
    fun aLookupStillRunningIsCancelledWithTheWorkspace() = runTest {
        val dispatcher = UnconfinedTestDispatcher(testScheduler)
        val scope = CoroutineScope(backgroundScope.coroutineContext + Job() + dispatcher)
        var isCancelled = false
        EntryPointChoice(directory, scope, dispatcher, {
            try {
                awaitCancellation()
            } finally {
                isCancelled = true
            }
        }) {}
        scope.cancel()
        assertTrue(isCancelled)
    }

    @Test
    fun theLocalFolderIgnoresItselfInGit() = runTest {
        choice().choose(":editor:model")
        assertEquals("*\n", File(localFolder, ".gitignore").readText())
    }

    @Test
    fun aChoiceMadeJustBeforeClosingIsKept() = runTest {
        val dispatcher = StandardTestDispatcher(testScheduler)
        val scope = CoroutineScope(backgroundScope.coroutineContext + Job() + dispatcher)
        val choice = EntryPointChoice(directory, scope, dispatcher, { found() }) {}
        choice.awaitPath()
        choice.choose(":editor:model")
        choice.flush()
        scope.cancel()
        assertEquals("""{"chosen":["desktop:editor:model"]}""", file.readText().filterNot { it.isWhitespace() })
    }

    @Test
    fun eachKindIsChosenOnItsOwnAndKeepsWhatWasChosenBeforeOfTheOthers() = runTest {
        val available = found() + listOf(":app:web", ":demo:web").map { entryPoint(EntryPoint.Kind.WEB, it, directory) }
        val dispatcher = UnconfinedTestDispatcher(testScheduler)
        fun open() = EntryPointChoice(directory, CoroutineScope(backgroundScope.coroutineContext + SupervisorJob() + dispatcher), dispatcher, { available }) { chosenCount++ }
        open().choose(available.last())
        assertEquals(0, chosenCount, "the classes of the Scene editor stay as they are")
        open().choose(":editor:model")
        assertEquals(mapOf(EntryPoint.Kind.DESKTOP to available[1], EntryPoint.Kind.WEB to available.last()), open().await().chosen)
    }

    @Test
    fun aToolIsNeverWhatIsStartedUntilItIsChosen() = runTest {
        val available = listOf(entryPoint(EntryPoint.Kind.DESKTOP, ":a:tool", directory, isTool = true), entryPoint(EntryPoint.Kind.DESKTOP, ":game", directory))
        val dispatcher = UnconfinedTestDispatcher(testScheduler)
        val choice = EntryPointChoice(directory, CoroutineScope(backgroundScope.coroutineContext + SupervisorJob() + dispatcher), dispatcher, { available }) {}
        assertEquals(":game", choice.awaitPath())
    }

    private fun writeSettings(settings: EntryPointSettings, ownWrites: OwnWrites? = null) {
        val settingsFile = File(directory, EntryPointSettings.FILE)
        settingsFile.parentFile.mkdirs()
        settingsFile.writeText(Json.encodeToString(EntryPointSettings.serializer(), settings))
        ownWrites?.record(settingsFile)
    }

    @Test
    fun theProjectsDefaultIsPlayedWhereNothingElseWasChosen() = runTest {
        writeSettings(EntryPointSettings(defaults = listOf("desktop:editor:region")))
        val choice = choice()
        assertEquals(":editor:region", choice.awaitPath())
        choice.choose(":app:desktop")
        assertEquals(":app:desktop", choice.awaitPath())
        assertEquals(":editor:region", choice.await().defaults[EntryPoint.Kind.DESKTOP]?.modulePath)
    }

    @Test
    fun aDefaultTheBuildTakesForAToolIsTheGameUntilTheProjectSaysItIsATool() = runTest {
        writeSettings(EntryPointSettings(defaults = listOf("desktop:editor:region")))
        val entryPoints = choice().await()
        assertFalse(entryPoints.isSuggestedAsTool(entryPoints.available[2]))
        assertTrue(entryPoints.isSuggestedAsTool(entryPoints.available[1]))
        writeSettings(EntryPointSettings(defaults = listOf("desktop:editor:region"), tools = mapOf("desktop:editor:region" to true)))
        assertEquals(":app:desktop", choice().awaitPath())
    }

    @Test
    fun aDefaultThatIsGoneMeansTheFirst() = runTest {
        writeSettings(EntryPointSettings(defaults = listOf("desktop:old")))
        assertEquals(":app:desktop", choice().awaitPath())
    }

    @Test
    fun theProjectTellsTheToolsFromTheGame() = runTest {
        writeSettings(EntryPointSettings(tools = mapOf("desktop:app:desktop" to true, "desktop:editor:model" to false, "desktop:gone" to true)))
        val entryPoints = choice().await()
        assertEquals(":editor:model", entryPoints.chosenDesktop?.modulePath)
        assertEquals(listOf(":app:desktop", ":editor:region"), entryPoints.tools.map { it.modulePath })
        assertEquals(listOf(":editor:model"), entryPoints.games.map { it.modulePath })
        assertFalse(entryPoints.isSuggestedAsTool(entryPoints.available.first()))
        assertTrue(entryPoints.isSuggestedAsTool(entryPoints.available[1]))
    }

    @Test
    fun aChangeToTheProjectsSettingsIsFollowedWithoutAskingGradleAgain() = runTest {
        var lookups = 0
        val dispatcher = UnconfinedTestDispatcher(testScheduler)
        val ownWrites = OwnWrites()
        val choice = EntryPointChoice(directory, CoroutineScope(backgroundScope.coroutineContext + SupervisorJob() + dispatcher), dispatcher, { lookups++; found() }, ownWrites) { chosenCount++ }
        writeSettings(EntryPointSettings(defaults = listOf("desktop:editor:model")), ownWrites)
        assertEquals(":editor:model", choice.entryPoints.value?.chosenDesktop?.modulePath)
        assertEquals(1, chosenCount, "Its classes are the project's now.")
        choice.choose(":editor:region")
        writeSettings(EntryPointSettings(tools = mapOf("desktop:editor:model" to true)))
        choice.onSettingsChanged()
        assertEquals(":editor:region", choice.entryPoints.value?.chosenDesktop?.modulePath, "What was chosen here stays.")
        assertEquals(listOf(":editor:model"), choice.entryPoints.value?.tools?.map { it.modulePath })
        assertEquals(2, chosenCount)
        assertEquals(1, lookups)
    }

    private fun writeCheats(parameters: String) = File(directory, ".run/With cheats.run.xml").apply { parentFile.mkdirs() }.writeText(
        """
            |<component name="ProjectRunConfigurationManager">
            |  <configuration default="false" name="With cheats" type="GradleRunConfiguration" factoryName="Gradle">
            |    <ExternalSystemSettings>
            |      <option name="externalProjectPath" value="${'$'}PROJECT_DIR${'$'}" />
            |      <option name="scriptParameters" value="$parameters" />
            |      <option name="taskNames">
            |        <list>
            |          <option value=":editor:model:run" />
            |        </list>
            |      </option>
            |    </ExternalSystemSettings>
            |  </configuration>
            |</component>
        """.trimMargin(),
    )

    @Test
    fun anotherWayToStartOneIsChosenKeptAndBuiltAgainOnceItsPropertiesChange() = runTest {
        writeCheats("-Pcheats=true")
        val choice = choice()
        choice.awaitPath()
        val cheats = checkNotNull(choice.entryPoints.value).available.last()
        assertEquals("desktop:editor:model@With cheats", cheats.id)
        assertEquals(":app:desktop", choice.awaitPath(), "It is offered, not chosen.")
        choice.choose(cheats)
        assertEquals(1, chosenCount)
        assertEquals(cheats.id, choice().awaitDesktop().id)
        choice.onSettingsChanged()
        assertEquals(1, chosenCount)
        writeCheats("-Pcheats=false")
        choice.onSettingsChanged()
        assertEquals(listOf("-Pcheats=false"), choice.awaitDesktop().setup?.gradleArguments)
        assertEquals(2, chosenCount, "Its classes are built with other properties now.")
        File(directory, ".run/With cheats.run.xml").delete()
        choice.onSettingsChanged()
        assertEquals(":app:desktop", choice.awaitPath())
    }

    @Test
    fun anotherWayToStartOneIsAToolAsThatOneIsUnlessTheProjectSays() = runTest {
        writeCheats("-Pcheats=true")
        val asSuggested = choice().await()
        val cheats = asSuggested.available.last()
        assertTrue(cheats.isTool && asSuggested.isSuggestedAsTool(cheats))
        writeSettings(EntryPointSettings(tools = mapOf(cheats.plainId to false)))
        val withTheGame = choice().await()
        assertFalse(withTheGame.available.last().isTool || withTheGame.isSuggestedAsTool(cheats))
        writeSettings(EntryPointSettings(tools = mapOf(cheats.plainId to false, cheats.id to true)))
        assertTrue(choice().await().available.last().isTool)
    }

    @Test
    fun entryPointsTakeTheNamesIntelliJHasForThemAsTheyChange() = runTest {
        val choice = choice()
        choice.awaitPath()
        assertEquals(listOf(null, null, null), choice.entryPoints.value?.available?.map { it.name })
        val configuration = File(directory, ".run/Model Editor.run.xml").apply { parentFile.mkdirs() }
        configuration.writeText(
            """
                |<component name="ProjectRunConfigurationManager">
                |  <configuration default="false" name="Model Editor" type="GradleRunConfiguration" factoryName="Gradle">
                |    <ExternalSystemSettings>
                |      <option name="externalProjectPath" value="${'$'}PROJECT_DIR${'$'}" />
                |      <option name="taskNames">
                |        <list>
                |          <option value=":editor:model:run" />
                |        </list>
                |      </option>
                |    </ExternalSystemSettings>
                |  </configuration>
                |</component>
            """.trimMargin(),
        )
        choice.onSettingsChanged()
        assertEquals(listOf(null, "Model Editor", null), choice.entryPoints.value?.available?.map { it.name })
        configuration.delete()
        choice.onSettingsChanged()
        assertEquals(listOf(null, null, null), choice.entryPoints.value?.available?.map { it.name })
        assertEquals(0, chosenCount)
    }

    @Test
    fun theModuleInUseStaysWhenTheBuildGainsAnEarlierOneAndADefaultThatCameAlongIsFollowed() = runTest {
        paths = listOf(":app:desktop")
        val dispatcher = UnconfinedTestDispatcher(testScheduler)
        val choice = EntryPointChoice(directory, CoroutineScope(backgroundScope.coroutineContext + SupervisorJob() + dispatcher), dispatcher, { found().map { it.copy(isTool = false) } }) { chosenCount++ }
        assertEquals(":app:desktop", choice.awaitPath())
        paths = listOf(":aaa", ":app:desktop")
        choice.onBuildFilesChanged()
        assertNull(choice.known)
        assertEquals(":app:desktop", choice.awaitPath())
        assertEquals(choice.entryPoints.value, choice.known)
        assertEquals(0, chosenCount)
        File(directory, EntryPointSettings.FILE).apply { parentFile.mkdirs() }.writeText("""{"defaults":["desktop:aaa"]}""")
        choice.onBuildFilesChanged()
        assertEquals(":aaa", choice.awaitPath())
        assertEquals(1, chosenCount)
    }

    @Test
    fun aDefaultWithASetupStaysTheGameWhenWhatItStartsIsMadeATool() {
        val (app, editor) = found()
        val cheats = editor.copy(name = "Cheats", setup = EntryPoint.Setup("Cheats", listOf("-Pcheats=true")))
        val other = editor.copy(name = "Other", setup = EntryPoint.Setup("Other", listOf("-Pcheats=false")))
        val points = EntryPoints.of(listOf(app, editor), chosenIds = emptyList(), EntryPointSettings(defaults = listOf(cheats.id), tools = mapOf(editor.id to true)), setups = listOf(cheats, other))
        assertEquals(cheats.id, points.chosenDesktop?.id)
        assertEquals(listOf(editor.id, other.id), points.tools.map { it.id })
    }

    @Test
    fun aDefaultThatIsMadeAToolIsNoLongerPlayed() {
        val (app, editor) = found()
        val points = EntryPoints.of(listOf(app, editor), chosenIds = emptyList(), EntryPointSettings(defaults = listOf(editor.id), tools = mapOf(editor.id to true)))
        assertEquals(app, points.chosenDesktop)
        assertEquals(app, points.defaults[EntryPoint.Kind.DESKTOP])
        assertEquals(listOf(editor.id), points.tools.map { it.id })
    }
}
