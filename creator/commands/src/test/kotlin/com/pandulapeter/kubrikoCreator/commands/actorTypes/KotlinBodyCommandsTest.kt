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
import com.pandulapeter.kubrikoCreator.actors.BlockDefinition
import com.pandulapeter.kubrikoCreator.actors.CustomBlockResult
import com.pandulapeter.kubrikoCreator.actors.EventDefinition
import com.pandulapeter.kubrikoCreator.actors.EventType
import com.pandulapeter.kubrikoCreator.actors.GeneratedCodeLocation
import com.pandulapeter.kubrikoCreator.actors.ManagerTypeDefinition
import com.pandulapeter.kubrikoCreator.actors.PropertyDefinition
import com.pandulapeter.kubrikoCreator.actors.codegen.KotlinBodies
import com.pandulapeter.kubrikoCreator.commands.CommandContext
import com.pandulapeter.kubrikoCreator.commands.CommandExecutor
import com.pandulapeter.kubrikoCreator.commands.CommandOutcome
import com.pandulapeter.kubrikoCreator.commands.CommandProblem
import com.pandulapeter.kubrikoCreator.commands.Invocation
import com.pandulapeter.kubrikoCreator.commands.Rejection
import com.pandulapeter.kubrikoCreator.commands.RestoreType
import com.pandulapeter.kubrikoCreator.commands.assertRoundTrip
import com.pandulapeter.kubrikoCreator.commands.blockTypesController
import com.pandulapeter.kubrikoCreator.commands.commandContext
import com.pandulapeter.kubrikoCreator.commands.managerTypes.DeleteManagerType
import com.pandulapeter.kubrikoCreator.commands.managerTypes.RenameManagerType
import com.pandulapeter.kubrikoCreator.commands.testScope
import com.pandulapeter.kubrikoCreator.testing.FakeBlockTypeRepository
import com.sun.nio.file.ExtendedOpenOption
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import java.io.File
import java.nio.channels.FileChannel
import java.nio.file.StandardOpenOption
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue

class KotlinBodyCommandsTest {
    private val location = GeneratedCodeLocation("src/commonMain/kotlin", "com.example.game")
    private val half = EventDefinition(EventType.CUSTOM_BLOCK, name = "half", parameters = listOf(PropertyDefinition.Number("of", 4f)), result = CustomBlockResult.NUMBER)
    private val game = ManagerTypeDefinition(name = "Game", events = listOf(half))
    private val enemy = ActorTypeDefinition(name = "Enemy", events = listOf(half))
    private val bat = ActorTypeDefinition(name = "Bat", parent = "Enemy")

    private fun TestScope.context(vararg types: com.pandulapeter.kubrikoCreator.actors.BlockTypeDefinition) =
        commandContext(blockTypes = blockTypesController(repository = FakeBlockTypeRepository(types.toList(), codeLocation = location)))

    private fun CommandContext.file(name: String = "half") = File(project.rootDirectory, KotlinBodies.pathOf(location, "Game", name))

    @Test
    fun writingACustomBlockInKotlinMakesItsFileOnceAndItsUndoRemovesIt() = runTest {
        val context = context(game)
        val made = context.assertRoundTrip(Invocation(SetCustomBlockKotlinBody, SetCustomBlockKotlinBody.Input("Game", "half", isKotlin = true))) {
            context.blockTypes!!["Game"]!!.events.single().kotlinBody to context.file().takeIf { it.isFile }?.readText()
        }
        assertEquals(true to KotlinBodies.textOf(location, "Game", "half", half.parameters, half.result, null), made)
        context.file().apply { parentFile.mkdirs() }.writeText("// Mine\n")
        SetCustomBlockKotlinBody.apply(context, SetCustomBlockKotlinBody.Input("Game", "half", isKotlin = true))
        assertEquals("// Mine\n", context.file().readText(), "A file that is there already is left as it is.")
        SetCustomBlockKotlinBody.apply(context, SetCustomBlockKotlinBody.Input("Game", "half", isKotlin = false))
        assertFalse(context.blockTypes!!["Game"]!!.events.single().kotlinBody)
        assertEquals("// Mine\n", context.file().readText(), "Writing it in Blocks again leaves its Kotlin.")
    }

    @Test
    fun onlyACustomBlockWithoutBlocksAndOfNoFamilyIsWrittenInKotlinAndThenTakesNoBlocks() = runTest {
        val context = context(enemy, bat, game.copy(events = listOf(half.copy(blocks = listOf(BlockDefinition.Log("x"))))))
        assertEquals(Rejection(CommandProblem.KOTLIN_BODY_IN_FAMILY, "Enemy"), SetCustomBlockKotlinBody.validate(context, SetCustomBlockKotlinBody.Input("Bat", "half", isKotlin = true)))
        assertEquals(Rejection(CommandProblem.KOTLIN_BODY_HAS_BLOCKS, "half"), SetCustomBlockKotlinBody.validate(context, SetCustomBlockKotlinBody.Input("Game", "half", isKotlin = true)))
        val written = context(game.copy(events = listOf(half.copy(kotlinBody = true))))
        assertEquals(Rejection(CommandProblem.BLOCK_IN_KOTLIN_BODY, "half"), AddBlock.validate(written, AddBlock.Input("Game", 0, BlockDefinition.Log("x"))))
    }

    @Test
    fun aRenameOrANewParameterRewritesTheSignatureInItsFileAndUndoPutsItBack() = runTest {
        val context = context(game.copy(events = listOf(half.copy(kotlinBody = true))))
        val original = KotlinBodies.textOf(location, "Game", "half", half.parameters, half.result, null).replace("return 0f", "return of / 2f")
        context.file().apply { parentFile.mkdirs() }.writeText(original)
        context.assertRoundTrip(Invocation(RenameCustomBlock, RenameCustomBlock.Input("Game", "half", "split"))) {
            context.file().takeIf { it.isFile }?.readText() to context.file("split").takeIf { it.isFile }?.readText()
        }
        RenameCustomBlock.apply(context, RenameCustomBlock.Input("Game", "half", "split"))
        assertFalse(context.file().exists())
        assertEquals(original.replace("fun Game.half(of: Float): Float", "fun Game.split(of: Float): Float"), context.file("split").readText())
        AddParameter.apply(context, AddParameter.Input("Game", "split", PropertyDefinition.Text("label")))
        assertEquals(original.replace("fun Game.half(of: Float): Float", "fun Game.split(of: Float, label: String): Float"), context.file("split").readText())
        context.file("split").writeText("// Rewritten by hand\n")
        assertNull(AddParameter.apply(context, AddParameter.Input("Game", "split", PropertyDefinition.Text("other"))).failure, "A file no longer declaring it is left to the user.")
        assertEquals("// Rewritten by hand\n", context.file("split").readText())
    }

    @Test
    fun aCustomBlockGoesBackToBlocksEvenWhereNoCodeIsFound() = runTest {
        val context = commandContext(blockTypes = blockTypesController(repository = FakeBlockTypeRepository(listOf(game.copy(events = listOf(half.copy(kotlinBody = true)))), codeLocation = null)))
        assertNull(SetCustomBlockKotlinBody.validate(context, SetCustomBlockKotlinBody.Input("Game", "half", isKotlin = false)))
    }

    @Test
    fun aRenamedParameterIsRenamedInItsBodyAndARenameOntoATakenFileIsRefused() = runTest {
        val context = context(game.copy(events = listOf(half.copy(kotlinBody = true))))
        val original = KotlinBodies.textOf(location, "Game", "half", half.parameters, half.result, null).replace("return 0f", "return of / 2f")
        context.file().apply { parentFile.mkdirs() }.writeText(original)
        EditParameter.apply(context, EditParameter.Input("Game", "half", "of", PropertyDefinition.Number("value", 4f)))
        assertEquals(original.replace("half(of: Float)", "half(value: Float)").replace("return of / 2f", "return value / 2f"), context.file().readText())
        context.file("split").writeText("// Mine\n")
        assertEquals(Rejection(CommandProblem.KOTLIN_BODY_FILE_TAKEN, KotlinBodies.pathOf(location, "Game", "split")), RenameCustomBlock.apply(context, RenameCustomBlock.Input("Game", "half", "split")).failure)
        assertEquals("half", context.blockTypes!!["Game"]!!.events.single().name)
        assertEquals("// Mine\n", context.file("split").readText())
    }

    @Test
    fun aFileThatCantBeWrittenLeavesTheCustomBlockAsItWas() = runTest {
        val context = context(game.copy(events = listOf(half.copy(kotlinBody = true))))
        context.file().apply { parentFile.mkdirs() }.writeText(KotlinBodies.textOf(location, "Game", "half", half.parameters, half.result, null))
        val directory = context.file().parentFile
        directory.setWritable(false)
        // A read-only folder keeps its files on Linux and macOS. Windows ignores it, and Java deletes read-only and open files there, but not one held open without sharing its deletion.
        val held = if (System.getProperty("os.name").startsWith("Windows")) FileChannel.open(context.file().toPath(), StandardOpenOption.READ, ExtendedOpenOption.NOSHARE_DELETE) else null
        try {
            assertEquals(CommandProblem.KOTLIN_BODY_NOT_WRITTEN, RenameCustomBlock.apply(context, RenameCustomBlock.Input("Game", "half", "split")).failure?.reason)
        } finally {
            held?.close()
            directory.setWritable(true)
        }
        assertEquals("half", context.blockTypes!!["Game"]!!.events.single().name)
    }

    @Test
    fun writingItInKotlinAgainBringsAnOlderFilesDeclarationUpToDate() = runTest {
        val context = context(game.copy(events = listOf(half.copy(parameters = half.parameters + PropertyDefinition.Text("label")))))
        context.file().apply { parentFile.mkdirs() }.writeText(KotlinBodies.textOf(location, "Game", "half", half.parameters, half.result, null).replace("return 0f", "return of"))
        context.assertRoundTrip(Invocation(SetCustomBlockKotlinBody, SetCustomBlockKotlinBody.Input("Game", "half", isKotlin = true))) { context.file().readText() }
        SetCustomBlockKotlinBody.apply(context, SetCustomBlockKotlinBody.Input("Game", "half", isKotlin = true))
        assertTrue("fun Game.half(of: Float, label: String): Float {\n    return of" in context.file().readText())
    }

    @Test
    fun aKotlinBodyMixingLineBreaksKeepsThemAndComesBackAsItWas() = runTest {
        val value = half.copy(parameters = listOf(PropertyDefinition.Number("value", 4f)))
        val text = KotlinBodies.textOf(location, "Game", "half", half.parameters, half.result, null).split("\n").withIndex().joinToString("") { (index, line) -> line + if (index % 2 == 0) "\r\n" else "\n" }
        val renamed = text.replace("half(of: Float)", "half(value: Float)")
        val writeInKotlin = Invocation(SetCustomBlockKotlinBody, SetCustomBlockKotlinBody.Input("Game", "half", isKotlin = true))
        listOf(
            Triple(half.copy(kotlinBody = true), Invocation(EditParameter, EditParameter.Input("Game", "half", "of", value.parameters.single())), renamed),
            Triple(value, writeInKotlin, renamed),
            Triple(half.copy(kotlinBody = true), Invocation(RenameManagerType, RenameManagerType.Input("Game", "World")), text.replace("generated.Game", "generated.World").replace("fun Game.", "fun World.")),
        ).forEach { (block, invocation, expected) ->
            val context = context(game.copy(events = listOf(block)))
            val folder = context.file().parentFile.apply { mkdirs() }
            context.file().writeText(text)
            assertEquals(listOf(expected), context.assertRoundTrip(invocation) { folder.listFiles().orEmpty().map { it.readText() } }, invocation.commandName)
        }
        val context = context(game)
        context.file().apply { parentFile.mkdirs() }.writeText(text)
        writeInKotlin.apply(context)
        assertEquals(text, context.file().readText(), "Its declaration is up to date.")
    }

    @Test
    fun aNewTypeCantStartWithACustomBlockWrittenInKotlin() = runTest {
        val context = context(game)
        val made = ManagerTypeDefinition(name = "Level", events = listOf(half.copy(kotlinBody = true)))
        assertEquals(Rejection(CommandProblem.KOTLIN_BODY_NOT_MADE, "half"), com.pandulapeter.kubrikoCreator.commands.managerTypes.CreateManagerType.validate(context, made))
        assertNull(RestoreType.validate(context, RestoreType.Input(made, wasNameTakenElsewhere = false)), "Undo brings one back as it was.")
    }

    @Test
    fun aRenamedTypeTakesItsKotlinBodiesAlongAndADeletedOneTakesThemAway() = runTest {
        val context = context(game.copy(events = listOf(half.copy(kotlinBody = true))))
        val original = KotlinBodies.textOf(location, "Game", "half", half.parameters, half.result, null)
        context.file().apply { parentFile.mkdirs() }.writeText(original)
        val moved = File(context.project.rootDirectory, KotlinBodies.pathOf(location, "World", "half"))
        context.assertRoundTrip(Invocation(com.pandulapeter.kubrikoCreator.commands.managerTypes.RenameManagerType, com.pandulapeter.kubrikoCreator.commands.managerTypes.RenameManagerType.Input("Game", "World"))) {
            context.file().takeIf { it.isFile }?.readText() to moved.takeIf { it.isFile }?.readText()
        }
        val text = moved.readText()
        assertTrue("import com.example.game.generated.World\n" in text && "fun World.half(of: Float): Float" in text && "generated.Game\n" !in text, text)
        assertFalse(context.file().exists())
        val deleted = context.assertRoundTrip(Invocation(DeleteManagerType, DeleteManagerType.Input("World", keepsUsages = true))) {
            moved.takeIf { it.isFile }?.readText()
        }
        assertNull(deleted)
    }

    @Test
    fun aKotlinBodyWrittenSinceATypeCameBackIsNotDeletedByDeletingTheTypeAgain() = runTest {
        val context = context(game.copy(events = listOf(half.copy(kotlinBody = true))))
        val executor = CommandExecutor(context, testScope())
        assertIs<CommandOutcome.Success>(executor.execute(Invocation(DeleteManagerType, DeleteManagerType.Input("Game"))))
        assertIs<CommandOutcome.Success>(executor.step(isUndo = true))
        context.file().apply { parentFile.mkdirs() }.writeText("// Mine\n")
        assertEquals(CommandOutcome.Rejected(Rejection(CommandProblem.CHANGED_OUTSIDE, KotlinBodies.pathOf(location, "Game", "half"))), executor.step(isUndo = false))
        assertEquals("// Mine\n", context.file().readText())
    }

    @Test
    fun aCaseOnlyRenameMovesTheKotlinBodiesAndItsUndoMovesThemBack() = runTest {
        val context = context(game.copy(events = listOf(half.copy(kotlinBody = true))))
        context.file().apply { parentFile.mkdirs() }.writeText(KotlinBodies.textOf(location, "Game", "half", half.parameters, half.result, null))
        val folder = context.file().parentFile
        val before = folder.list().orEmpty().toList()
        val renamed = context.assertRoundTrip(Invocation(com.pandulapeter.kubrikoCreator.commands.managerTypes.RenameManagerType, com.pandulapeter.kubrikoCreator.commands.managerTypes.RenameManagerType.Input("Game", "GAME"))) {
            folder.list().orEmpty().sorted().associateWith { File(folder, it).readText().contains("fun GAME.half(") }
        }
        assertEquals(listOf("GameHalf.kt"), before)
        assertEquals(mapOf("GAMEHalf.kt" to true), renamed)
    }

    @Test
    fun aCustomBlockRenamedOnlyInCaseMovesItsKotlinBodyAndItsUndoMovesItBack() = runTest {
        val context = context(game.copy(events = listOf(half.copy(kotlinBody = true))))
        context.file().apply { parentFile.mkdirs() }.writeText(KotlinBodies.textOf(location, "Game", "half", half.parameters, half.result, null))
        val folder = context.file().parentFile
        val renamed = context.assertRoundTrip(Invocation(RenameCustomBlock, RenameCustomBlock.Input("Game", "half", "hAlf"))) {
            folder.list().orEmpty().sorted().associateWith { File(folder, it).readText().contains("fun Game.hAlf(") }
        }
        assertEquals(mapOf("GameHAlf.kt" to true), renamed)
    }

    @Test
    fun anActorTypeWithAKotlinBodyIsNotConvertedToCode() = runTest {
        val context = context(enemy.copy(events = listOf(half.copy(kotlinBody = true))))
        assertEquals(Rejection(CommandProblem.CONVERT_KOTLIN_BODY, "Enemy"), ConvertToCode.validate(context, ConvertToCode.Input("Enemy")))
    }
}
