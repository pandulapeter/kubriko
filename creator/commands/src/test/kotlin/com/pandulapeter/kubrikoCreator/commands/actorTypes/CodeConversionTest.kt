/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.commands.actorTypes

import com.pandulapeter.kubrikoCreator.actors.ActorTypeDefinition
import com.pandulapeter.kubrikoCreator.actors.ActorTypeValue
import com.pandulapeter.kubrikoCreator.actors.BlockDefinition
import com.pandulapeter.kubrikoCreator.actors.EventDefinition
import com.pandulapeter.kubrikoCreator.actors.EventType
import com.pandulapeter.kubrikoCreator.actors.GeneratedCodeLocation
import com.pandulapeter.kubrikoCreator.actors.ManagerTypeDefinition
import com.pandulapeter.kubrikoCreator.actors.store.BlockTypeStore
import com.pandulapeter.kubrikoCreator.actors.store.BlockTypesController
import com.pandulapeter.kubrikoCreator.commands.CommandContext
import com.pandulapeter.kubrikoCreator.commands.CommandProblem
import com.pandulapeter.kubrikoCreator.commands.Rejection
import com.pandulapeter.kubrikoCreator.commands.assertWritesAreItsOwn
import com.pandulapeter.kubrikoCreator.commands.blockTypesController
import com.pandulapeter.kubrikoCreator.commands.commandContext
import com.pandulapeter.kubrikoCreator.console.ConsoleEntry
import com.pandulapeter.kubrikoCreator.foundation.EditorMutation
import com.pandulapeter.kubrikoCreator.project.OwnWrites
import com.pandulapeter.kubrikoCreator.template.GameSerializationFile
import com.pandulapeter.kubrikoCreator.testing.FakeBlockTypeRepository
import com.pandulapeter.kubrikoCreator.testing.testDirectory
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assume.assumeFalse
import java.io.File
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue

@OptIn(EditorMutation::class)
class CodeConversionTest {
    private val root = testDirectory()
    private val source = File(root, "src/commonMain/kotlin/com/example/game")
    private val serialization = File(source, "GameSerialization.kt")
    private val template = javaClass.getResource("/templates/starter/src/commonMain/kotlin/__PACKAGE__/GameSerialization.kt.template")!!.readText()
        .replace("__PACKAGE__", "com.example.game")
    private val spark = ActorTypeDefinition(name = "Spark", events = listOf(EventDefinition(EventType.EDGE_TOUCHED, blocks = listOf(BlockDefinition.BounceOffEdge))))
    private val wall = ActorTypeDefinition(name = "Wall")

    private suspend fun TestScope.project(vararg types: ActorTypeDefinition, serializationText: String? = template): Pair<CommandContext, BlockTypesController> {
        val ownWrites = OwnWrites()
        File(root, ".kubriko/project.json").apply {
            parentFile.mkdirs()
            writeText("""{ "packageName": "com.example.game" }""")
        }
        serializationText?.let { text -> serialization.apply { parentFile.mkdirs() }.writeText(text) }
        val controller = blockTypesController(repository = BlockTypeStore.open(root, ownWrites)!!)
        types.forEach(controller::put)
        controller.awaitWrites()
        return commandContext(ownWrites = ownWrites, blockTypes = controller, rootDirectory = root) to controller
    }

    private suspend fun CommandContext.shown(name: String) = assertIs<CodeConversion.Proposed>(codeConversionOf(name))

    private suspend fun CommandContext.refusalOf(name: String) = assertIs<CodeConversion.Refused>(codeConversionOf(name)).rejection

    @Test
    fun theConversionShownIsTheOneMade() = runTest {
        val (context, controller) = project(spark, wall)
        val shown = context.shown("Spark")
        assertEquals(listOf("src/commonMain/kotlin/com/example/game/Spark.kt"), shown.changes.filter { it.isNew }.map { it.path })
        assertContains(shown.changes.single { !it.isNew && it.after != null }.after.orEmpty(), "        Spark.metadata,\n")
        assertEquals(
            listOf(".kubriko/actors/Spark.json", "src/commonMain/kotlin/com/example/game/generated/Spark.kt"),
            shown.changes.filter { it.after == null }.map { it.path },
        )
        assertEquals(emptyList(), shown.byHand)
        val applied = context.assertWritesAreItsOwn { ConvertToCode.apply(context, ConvertToCode.Input("Spark", shown.id)).also { context.blockTypes!!.awaitWrites() } }
        assertNull(applied.failure)
        assertNull(applied.inverse)
        assertTrue(applied.isRewritingFiles)
        assertTrue(File(source, "Spark.kt").readText().startsWith("package com.example.game\n"))
        assertContains(serialization.readText(), "        *GeneratedActorTypes.metadata.toTypedArray(),\n        Spark.metadata,\n")
        assertNull(controller["Spark"])
        assertEquals(listOf("Spark"), controller.convertedNames.value)
        assertFalse(File(source, "generated/Spark.kt").exists())
        assertContains(controller.takenNames, "Spark")
    }

    @Test
    fun aGameSerializationMixingLineBreaksKeepsThem() = runTest {
        val (context, _) = project(spark, serializationText = template.replaceFirst("\n", "\r\n"))
        val shown = context.shown("Spark")
        assertNull(ConvertToCode.apply(context, ConvertToCode.Input("Spark", shown.id)).failure)
        assertEquals(checkNotNull(GameSerializationFile.withMetadataOf(template, "Spark")).replaceFirst("\n", "\r\n"), serialization.readText())
    }

    @Test
    fun aConversionTheFilesChangedSinceIsRefusedAndChangesNothing() = runTest {
        val (context, controller) = project(spark)
        val changeId = context.shown("Spark").id
        controller.put(spark.copy(width = 12f))
        controller.awaitWrites()
        assertEquals(Rejection(CommandProblem.CONVERT_CHANGED_SINCE_SHOWN, "Spark"), ConvertToCode.apply(context, ConvertToCode.Input("Spark", changeId)).failure)
        assertEquals(12f, controller.actorType("Spark")?.width)
        assertFalse(File(source, "Spark.kt").exists())
    }

    @Test
    fun whatCantKeepWorkingAsCodeIsRefused() = runTest {
        val bat = ActorTypeDefinition(name = "Bat", parent = "Wall")
        val spawner = ActorTypeDefinition(
            name = "Spawner",
            events = listOf(EventDefinition(EventType.ADDED_TO_SCENE, blocks = listOf(BlockDefinition.AddActor(actorType = ActorTypeValue.Fixed("Spark"))))),
        )
        val (context, _) = project(spark, wall, bat, spawner)
        controllerOf(context).put(ManagerTypeDefinition(name = "Hud"))
        controllerOf(context).awaitWrites()
        assertEquals(Rejection(CommandProblem.CONVERT_MANAGER_TYPE, "Hud"), context.refusalOf("Hud"))
        assertEquals(Rejection(CommandProblem.CONVERT_IN_A_FAMILY, "Wall"), context.refusalOf("Wall"))
        assertEquals(Rejection(CommandProblem.CONVERT_IN_A_FAMILY, "Bat"), ConvertToCode.validate(context, ConvertToCode.Input("Bat")))
        assertEquals(CommandProblem.CONVERT_NAMED_ELSEWHERE, context.refusalOf("Spark").reason)
        assertContains(context.refusalOf("Spark").arguments[1], "Spawner")
        File(source, "Spawner.kt").writeText("class Spawner")
        assertEquals(Rejection(CommandProblem.CONVERT_CLASS_EXISTS, "src/commonMain/kotlin/com/example/game/Spawner.kt", "Spawner"), context.refusalOf("Spawner"))
    }

    @Test
    fun handWrittenKotlinImportingTheGeneratedClassIsListedToChangeByHandAndLeftAsItIs() = runTest {
        val (context, _) = project(spark, wall)
        val importer = File(source, "ui/SparkCounter.kt").apply {
            parentFile.mkdirs()
            writeText("package com.example.game.ui\n\nimport com.example.game.generated.Spark\n\nval sparkClass = Spark::class\n")
        }
        File(source, "ui/WallCounter.kt").writeText("package com.example.game.ui\n\nimport com.example.game.generated.*\n\nval wallClass = Wall::class\n")
        File(source, "ui/AnySpark.kt").writeText("package com.example.game.ui\n\nimport com.example.game.generated.*\n\nval sparks = listOf<Spark>()\n")
        File(source, "ui/Aliased.kt").writeText("package com.example.game.ui\n\nimport com.example.game.generated.Spark as Bright\n\nval bright = Bright::class\n")
        File(source, "ui/Qualified.kt").writeText("package com.example.game.ui\n\nval qualified = com.example.game.generated.Spark::class\n")
        File(source, "ui/Sparkle.kt").writeText("package com.example.game.ui\n\nimport com.example.game.generated.Sparkle\n\nval sparkle = Sparkle::class\n")
        val shown = context.shown("Spark")
        assertEquals(
            listOf("Aliased.kt", "AnySpark.kt", "Qualified.kt", "SparkCounter.kt").map { "src/commonMain/kotlin/com/example/game/ui/$it" },
            shown.importsToChange,
        )
        val text = importer.readText()
        assertNull(ConvertToCode.apply(context, ConvertToCode.Input("Spark", shown.id)).failure)
        assertEquals(text, importer.readText())
    }

    @Test
    fun aGameSerializationThatCantBeWrittenLeavesTheConversionMadeWithWhatIsLeftToTheUserReported() = runTest {
        serialization.apply { parentFile.mkdirs() }.writeText(template)
        val repository = FakeBlockTypeRepository(listOf(spark), codeLocation = GeneratedCodeLocation("src/commonMain/kotlin", "com.example.game"))
        repository.onConverted = { source.setWritable(false) }
        try {
            val reported = mutableListOf<ConsoleEntry>()
            val controller = blockTypesController(spark, repository = repository)
            val context = commandContext(blockTypes = controller, rootDirectory = root, report = { reported += it })
            val changeId = context.shown("Spark").id
            val applied = ConvertToCode.apply(context, ConvertToCode.Input("Spark", changeId))
            assumeFalse("This system lets a folder that isn't writable be written in.", File(source, "GameSerialization.kt").readText() != template)
            assertNull(applied.failure)
            assertTrue(applied.isRewritingFiles)
            assertContains(applied.result.jsonObject.getValue("byHand").jsonPrimitive.content, "add Spark.metadata to it by hand")
            assertEquals(CommandProblem.CONVERT_SERIALIZATION_BY_HAND, (reported.single() as ConsoleEntry.Status).text)
            assertNull(controller["Spark"])
        } finally {
            source.setWritable(true)
        }
    }

    @Test
    fun theClassShownIsTheOneOfTheChangesMadeJustBefore() = runTest {
        val (context, controller) = project(spark)
        controller.put(spark.copy(width = 64f))
        val shown = context.shown("Spark")
        assertNull(ConvertToCode.apply(context, ConvertToCode.Input("Spark", shown.id)).failure)
        assertContains(File(source, "Spark.kt").readText(), "64")
    }

    @Test
    fun aGameSerializationChangedTooMuchIsLeftToTheUser() = runTest {
        val (context, controller) = project(spark, serializationText = "object GameSerialization\n")
        val shown = context.shown("Spark")
        assertEquals(listOf("src/commonMain/kotlin/com/example/game/GameSerialization.kt"), shown.byHand)
        assertNull(ConvertToCode.apply(context, ConvertToCode.Input("Spark", shown.id)).failure)
        assertEquals("object GameSerialization\n", serialization.readText())
        assertNull(controller["Spark"])
    }

    private fun controllerOf(context: CommandContext) = context.blockTypes as BlockTypesController
}
