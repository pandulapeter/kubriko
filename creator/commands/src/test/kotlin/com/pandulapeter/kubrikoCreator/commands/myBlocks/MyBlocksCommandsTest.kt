/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.commands.myBlocks

import com.pandulapeter.kubrikoCreator.actors.ActorTypeDefinition
import com.pandulapeter.kubrikoCreator.actors.ActorTypeValue
import com.pandulapeter.kubrikoCreator.actors.BlockArgument
import com.pandulapeter.kubrikoCreator.actors.BlockDefinition
import com.pandulapeter.kubrikoCreator.actors.CustomBlockResult
import com.pandulapeter.kubrikoCreator.actors.EventDefinition
import com.pandulapeter.kubrikoCreator.actors.EventType
import com.pandulapeter.kubrikoCreator.actors.ManagerTypeDefinition
import com.pandulapeter.kubrikoCreator.actors.MyBlockOrigin
import com.pandulapeter.kubrikoCreator.actors.NumberValue
import com.pandulapeter.kubrikoCreator.actors.PlacementProblem
import com.pandulapeter.kubrikoCreator.actors.ProjectCustomBlocks
import com.pandulapeter.kubrikoCreator.actors.PropertyDefinition
import com.pandulapeter.kubrikoCreator.actors.SoundValue
import com.pandulapeter.kubrikoCreator.actors.TimeBlock
import com.pandulapeter.kubrikoCreator.commands.CommandContext
import com.pandulapeter.kubrikoCreator.commands.CommandExecutor
import com.pandulapeter.kubrikoCreator.commands.CommandOutcome
import com.pandulapeter.kubrikoCreator.commands.CommandProblem
import com.pandulapeter.kubrikoCreator.commands.Invocation
import com.pandulapeter.kubrikoCreator.commands.Rejection
import com.pandulapeter.kubrikoCreator.commands.WriteCommand
import com.pandulapeter.kubrikoCreator.commands.actorTypes.AddEvent
import com.pandulapeter.kubrikoCreator.commands.actorTypes.EditBlock
import com.pandulapeter.kubrikoCreator.commands.actorTypes.InsertEvent
import com.pandulapeter.kubrikoCreator.commands.assertRoundTrip
import com.pandulapeter.kubrikoCreator.commands.commandContext
import com.pandulapeter.kubrikoCreator.commands.testScope
import com.pandulapeter.kubrikoCreator.context.DigestText
import com.pandulapeter.kubrikoCreator.context.projectDigest
import com.pandulapeter.kubrikoCreator.foundation.EditorMutation
import com.pandulapeter.kubrikoCreator.myBlocks.MyBlock
import com.pandulapeter.kubrikoCreator.myBlocks.MyBlocksLibrary
import com.pandulapeter.kubrikoCreator.testing.putProjectBlock
import com.pandulapeter.kubrikoCreator.testing.testDirectory
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import java.io.File
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertNull

@OptIn(EditorMutation::class)
class MyBlocksCommandsTest {
    private val folder = File(testDirectory(), "blocks")
    private val library = MyBlocksLibrary(folder)
    private val turn = block("turn", BlockDefinition.Log("Turning"))
    private val spin = block("spin", BlockDefinition.CallBlock("turn")).copy(parameters = listOf(PropertyDefinition.Number("turns", 2f)))

    private fun block(name: String, vararg blocks: BlockDefinition) = EventDefinition(EventType.CUSTOM_BLOCK, name = name, blocks = blocks.toList())

    private fun TestScope.context(vararg blocks: EventDefinition): CommandContext = commandContext(
        ActorTypeDefinition("Enemy", properties = listOf(PropertyDefinition.Number("health")), events = listOf(EventDefinition(EventType.EVERY_FRAME, blocks = listOf(BlockDefinition.Stop())))),
        ManagerTypeDefinition("Game", properties = listOf(PropertyDefinition.Number("score"))),
        myBlocks = library,
    ).also { context -> blocks.forEach { context.blockTypes!!.putProjectBlock(it) } }

    private fun keep(vararg blocks: EventDefinition) {
        val added = blocks.map { MyBlock.of(it) }
        library.refresh()
        val outcome = library.apply(MyBlocksLibrary.Change(put = added, expected = added.mapNotNull { library.state.value[it.name] }.associate { it.name to it.version }))
        assertNull(outcome.rejection)
    }

    private fun EventDefinition.asCopyOf(original: EventDefinition) = copy(origin = MyBlock.of(original).origin)

    private fun CommandContext.projectBlock(name: String) = assertNotNull(blockTypes!!.projectBlocks.value.firstOrNull { it.name == name }, name)

    private suspend fun <I : Any> CommandContext.make(command: WriteCommand<I>, input: I) {
        assertNull(command.validate(this, input))
        assertNull(command.apply(this, input).failure)
    }

    private fun added(name: String, vararg replacing: Pair<String, String>) = AddToMyBlocks.Input(name, replacing.associate { (name, there) -> name to AddToMyBlocks.Replacement(there, here = MyBlock.of(turn).version) })

    @Test
    fun oneIsAddedWithThoseItCallsAndSaysWhichItIs() = runTest {
        val context = context(turn, spin)
        val names = context.assertRoundTrip(Invocation(AddToMyBlocks, added("spin"))) { library.refresh().blocks.map { it.name } to context.blockTypes!!.projectBlocks.value }.first
        assertEquals(listOf("spin", "turn"), names)
        assertEquals(MyBlock.of(spin).origin, context.projectBlock("spin").origin)
        assertEquals(MyBlock.of(turn).origin, context.projectBlock("turn").origin)
        assertEquals(true, AddToMyBlocks.preview(context, "spin").hasNothingToDo)
    }

    @Test
    fun oneThatNamesSomethingOfTheProjectIsRefused() = runTest {
        val namingIt = mapOf(
            "Enemy" to listOf(BlockDefinition.AddActor(ActorTypeValue.Fixed("Enemy"))),
            "Game" to listOf(BlockDefinition.ChangeNumber("score", manager = "Game", by = NumberValue.Fixed(1f))),
            "files/sounds/hit.wav" to listOf(BlockDefinition.PlaySound(SoundValue.Fixed("files/sounds/hit.wav"))),
            "cave" to listOf(BlockDefinition.GoToScene("cave")),
            "Res" to listOf(BlockDefinition.Kotlin("load(Res.drawable.ship)")),
        )
        (namingIt.toList() + ("Game" to listOf(BlockDefinition.Kotlin("gameManager.score += 1f")))).forEach { (named, blocks) ->
            val context = context(block("hit", *blocks.toTypedArray()), block("calls", BlockDefinition.CallBlock("hit")))
            assertEquals(Rejection(MyBlockProblem.NAMES_PROJECT, "hit", named), AddToMyBlocks.validate(context, added("hit")))
            assertEquals(Rejection(MyBlockProblem.NAMES_PROJECT, "hit", named), AddToMyBlocks.validate(context, added("calls")), "What it calls goes with it.")
        }
        assertEquals(Rejection(MyBlockProblem.NOT_SHARED, "missing"), AddToMyBlocks.validate(context(), added("missing")))
    }

    @Test
    fun itsOwnValuesAndWhatEveryProjectHasAreNoReason() = runTest {
        val own = block(
            "own",
            BlockDefinition.ChangeNumber("steps", by = NumberValue.Property("turns")),
            BlockDefinition.Kotlin("val enemy = 1\nbody.rotation = steps.rad"),
        ).copy(parameters = listOf(PropertyDefinition.Number("turns")), locals = listOf(PropertyDefinition.Number("steps")))
        assertNull(AddToMyBlocks.validate(context(own), added("own")))
    }

    @Test
    fun oneThatNoProjectCouldUseIsRefused() = runTest {
        assertEquals(Rejection(CommandProblem.PROJECT_BLOCK_TIMER), AddToMyBlocks.validate(context(block("ticking", BlockDefinition.StartTimer())), added("ticking")))
        assertEquals(Rejection(CommandProblem.PROJECT_BLOCK_KOTLIN_BODY), AddToMyBlocks.validate(context(block("written").copy(kotlinBody = true)), added("written")))
    }

    @Test
    fun whatTheProjectsOwnFilesDeclareIsFoundInItsKotlin() = runTest {
        val context = context(block("boom", BlockDefinition.Kotlin("explodeLoudly(3)")))
        File(context.project.rootDirectory, "src/commonMain/kotlin/com/example/Explosions.kt").apply { parentFile.mkdirs() }.writeText("package com.example\n\ninternal fun explodeLoudly(times: Int) = Unit\n")
        val applied = AddToMyBlocks.apply(context, added("boom"))
        assertEquals(Rejection(MyBlockProblem.NAMES_PROJECT, "boom", "explodeLoudly"), applied.failure)
        assertEquals(emptyList(), library.refresh().blocks)
        assertNull(context.projectBlock("boom").origin)
    }

    @Test
    fun anotherOfItsNameIsReplacedOnlyOnceTheUserSawIt() = runTest {
        val older = block("turn", BlockDefinition.Log("Before"))
        keep(older)
        val context = context(turn)
        context.refreshMyBlocks()
        assertEquals(Rejection(MyBlockProblem.DIFFERS, "turn"), AddToMyBlocks.validate(context, added("turn")))
        assertEquals(listOf(MyBlock.of(older)), AddToMyBlocks.preview(context, "turn").replaced)
        assertEquals(Rejection(MyBlockProblem.CHANGED_MEANWHILE, "turn"), AddToMyBlocks.validate(context, added("turn", "turn" to "0000")))
        context.make(AddToMyBlocks, added("turn", "turn" to MyBlock.of(older).version))
        assertEquals(listOf(MyBlock.of(turn)), library.refresh().blocks)
    }

    @Test
    fun anotherProgramsChangeSinceItWasShownRefusesIt() = runTest {
        val context = context(turn)
        MyBlocksLibrary(folder).apply(MyBlocksLibrary.Change(put = listOf(MyBlock.of(block("turn", BlockDefinition.Log("Before"))))))
        assertNull(AddToMyBlocks.validate(context, added("turn")), "It isn't known yet.")
        assertEquals(Rejection(MyBlockProblem.DIFFERS, "turn"), AddToMyBlocks.apply(context, added("turn")).failure)
        assertNull(context.projectBlock("turn").origin)
    }

    @Test
    fun whatOthersThereCallKeepsWhatItTakes() = runTest {
        keep(turn, spin)
        val context = context(turn.copy(parameters = listOf(PropertyDefinition.Number("speed"))))
        context.refreshMyBlocks()
        assertEquals(Rejection(MyBlockProblem.CALLED_DIFFERENTLY, "turn", "spin"), AddToMyBlocks.validate(context, added("turn", "turn" to MyBlock.of(turn).version)))
    }

    @Test
    fun namesDifferingInCaseAndFilesThatCantBeReadStopIt() = runTest {
        keep(block("turnaround"))
        val context = context(block("turnAround"), block("broken"), block("newer"))
        File(folder, "broken.json").writeText("{")
        File(folder, "newer.json").writeText("""{"formatVersion":99999}""")
        context.refreshMyBlocks()
        assertEquals(Rejection(MyBlockProblem.NAME_DIFFERS_ONLY_IN_CASE, "turnAround", "turnaround"), AddToMyBlocks.validate(context, added("turnAround")))
        assertEquals(Rejection(MyBlockProblem.UNREADABLE, "broken", File(folder, "broken.json").path), AddToMyBlocks.validate(context, added("broken")))
        assertEquals(Rejection(MyBlockProblem.NEWER, "newer"), AddToMyBlocks.validate(context, added("newer")))
    }

    @Test
    fun anOlderCopyOfWhatItCallsLeavesTheNewerOneThere() = runTest {
        val newer = block("turn", BlockDefinition.Log("Better"))
        keep(newer)
        val context = context(turn.asCopyOf(turn), spin)
        context.refreshMyBlocks()
        context.make(AddToMyBlocks, added("spin"))
        assertEquals(MyBlock.of(newer), library.refresh()["turn"])
        assertEquals(MyBlock.of(spin), library.state.value["spin"])
        assertEquals(Rejection(MyBlockProblem.OLDER_HERE, "turn"), AddToMyBlocks.validate(context, added("turn")))
    }

    @Test
    fun aCallBringsTheBlockAndWhatItCallsInOneStep() = runTest {
        keep(turn, spin)
        val context = context(block("turn", BlockDefinition.Stop()))
        context.refreshMyBlocks()
        context.assertRoundTrip(Invocation(CallMyBlock, CallMyBlock.Input("Enemy", 0, "spin", index = 0))) { context.blockTypes!!["Enemy"] to context.blockTypes.projectBlocks.value }
        assertEquals(listOf(BlockDefinition.CallBlock("spin"), BlockDefinition.Stop()), context.blockTypes!!["Enemy"]!!.events.single().blocks)
        val names = context.blockTypes.projectBlocks.value.map { it.name }
        assertEquals("turn", names.first())
        val brought = checkNotNull(names.single { it != "turn" && it != "spin" })
        assertEquals(listOf(BlockDefinition.CallBlock(brought)), context.projectBlock("spin").blocks, "The project's own turn is another one.")
        assertEquals(MyBlock.of(turn).origin, context.projectBlock(brought).origin)
        assertEquals(MyBlock.of(spin).origin, context.projectBlock("spin").origin)
    }

    @Test
    fun aSecondCallUsesTheCopyThereIs() = runTest {
        keep(turn, spin)
        val context = context()
        context.refreshMyBlocks()
        repeat(2) { context.make(CallMyBlock, CallMyBlock.Input("Enemy", 0, "spin")) }
        assertEquals(listOf("turn", "spin"), context.blockTypes!!.projectBlocks.value.map { it.name })
        assertEquals(2, context.blockTypes["Enemy"]!!.events.single().blocks.count { it == BlockDefinition.CallBlock("spin") })
    }

    @Test
    fun aSharedCustomBlockCallsOneButNotItself() = runTest {
        keep(turn, spin)
        val context = context(block("dance"))
        context.refreshMyBlocks()
        context.make(CallMyBlock, CallMyBlock.Input(ProjectCustomBlocks.TYPE_NAME, 0, "spin"))
        assertEquals(listOf(BlockDefinition.CallBlock("spin")), context.projectBlock("dance").blocks)
        val turnIndex = context.blockTypes!!.projectBlocks.value.indexOfFirst { it.name == "turn" }
        assertNotNull(CallMyBlock.validate(context, CallMyBlock.Input(ProjectCustomBlocks.TYPE_NAME, turnIndex, "spin")), "It would call itself.")
    }

    @Test
    fun aManagerTypeAndAnUnknownNameAreRefused() = runTest {
        keep(turn, block("wobble"))
        val context = context()
        context.refreshMyBlocks()
        assertEquals(Rejection(MyBlockProblem.UNKNOWN_SIMILAR, "wobbles", "wobble"), UseMyBlock.validate(context, UseMyBlock.Input("wobbles")))
        assertEquals(Rejection(MyBlockProblem.UNKNOWN, "somethingElse"), UseMyBlock.validate(context, UseMyBlock.Input("somethingElse")))
        assertNotNull(CallMyBlock.validate(context, CallMyBlock.Input("Game", 0, "turn")))
    }

    @Test
    fun oneCallingWhatIsGoneCantBeUsed() = runTest {
        keep(spin)
        val context = context()
        context.refreshMyBlocks()
        assertEquals(Rejection(MyBlockProblem.CALLED_MISSING, "spin"), UseMyBlock.validate(context, UseMyBlock.Input("spin")))
    }

    @Test
    fun anAgentCopiesOneAndIsToldWhatToCallItBy() = runTest {
        keep(turn)
        val context = context(block("turn", BlockDefinition.Stop()))
        assertContains(DigestText.of(context.projectDigest()), "use_my_block copied them in:\n- Custom Block turn")
        val applied = UseMyBlock.apply(context, UseMyBlock.Input("turn"))
        assertEquals("""{"callBlock":"turn2","file":".kubriko/blocks/turn2.json"}""", applied.result.toString())
        assertFalse("use_my_block" in DigestText.of(context.projectDigest()), "The project has them all.")
        assertEquals(Rejection(MyBlockProblem.ALREADY_HERE, "turn2"), UseMyBlock.validate(context, UseMyBlock.Input("turn")))
    }

    @Test
    fun aLargeLibraryIsOnlyNamedToAnAgent() = runTest {
        keep(*Array(60) { block("trick${('a' + it % 26)}$it").copy(description = "Does the trick number $it, which takes a while to describe.") })
        val text = DigestText.of(context().projectDigest())
        assertContains(text, "tricka0, ")
        assertFalse("takes a while" in text)
    }

    @Test
    fun theStatusSaysWhichSideChanged() = runTest {
        val newer = block("turn", BlockDefinition.Log("Better"))
        fun CommandContext.changes() = assertNotNull(myBlockStatusOf("turn")).let { it.isChangedHere to it.isChangedThere }
        keep(turn)
        val copy = context(turn.asCopyOf(turn)).also { it.refreshMyBlocks() }
        assertEquals(false to false, copy.changes())
        copy.blockTypes!!.putProjectBlock(turn.asCopyOf(turn).copy(description = "Mine."))
        assertEquals(true to false, copy.changes())
        keep(newer)
        assertEquals(true to true, copy.changes())
        copy.blockTypes.putProjectBlock(turn.asCopyOf(turn))
        assertEquals(false to true, copy.changes())
        copy.blockTypes.putProjectBlock(newer.asCopyOf(turn))
        assertEquals(false to false, copy.changes(), "The same change made on both sides is none.")
        copy.blockTypes.putProjectBlock(turn.copy(origin = MyBlockOrigin("gone", "0000")))
        assertEquals(false to false, copy.changes())
        assertNull(copy.myBlockStatusOf("missing"))
    }

    @Test
    fun anUpdateKeepsTheNameAndTheArgumentsItStillTakes() = runTest {
        val newer = spin.copy(blocks = listOf(BlockDefinition.CallBlock("hop")), parameters = listOf(PropertyDefinition.Number("turns", 2f), PropertyDefinition.Text("word")))
        keep(block("hop"), newer)
        val old = spin.copy(parameters = spin.parameters + PropertyDefinition.Number("speed"))
        val context = context(turn, old.asCopyOf(old).copy(name = "whirl"))
        context.refreshMyBlocks()
        val given = BlockDefinition.CallBlock("whirl", arguments = listOf(BlockArgument.Number("turns", NumberValue.Fixed(3f)), BlockArgument.Number("speed", NumberValue.Fixed(4f))))
        context.make(EditBlock, EditBlock.Input("Enemy", 0, 0, given))
        val input = UpdateFromMyBlocks.Input("whirl", MyBlock.of(newer).version, MyBlock.of(old).version)
        context.assertRoundTrip(Invocation(UpdateFromMyBlocks, input)) { context.blockTypes!!["Enemy"] to context.blockTypes.projectBlocks.value }
        assertEquals(newer.copy(name = "whirl").asCopyOf(newer), context.projectBlock("whirl"))
        assertEquals(MyBlock.of(block("hop")).origin, context.projectBlock("hop").origin)
        assertEquals(given.copy(arguments = given.arguments.take(1)), context.blockTypes!!["Enemy"]!!.events.single().blocks.single())
    }

    @Test
    fun anUpdateIsOnlyToTheVersionShownAndNeverBreaksKotlin() = runTest {
        val newer = turn.copy(parameters = listOf(PropertyDefinition.Number("speed")))
        keep(newer)
        val context = context(turn.asCopyOf(turn), block("own"))
        context.refreshMyBlocks()
        assertEquals(Rejection(MyBlockProblem.CHANGED_MEANWHILE, "turn"), UpdateFromMyBlocks.validate(context, UpdateFromMyBlocks.Input("turn", "0000", MyBlock.of(turn).version)))
        assertEquals(Rejection(MyBlockProblem.CHANGED_HERE, "turn"), UpdateFromMyBlocks.validate(context, UpdateFromMyBlocks.Input("turn", MyBlock.of(newer).version, "0000")))
        assertEquals(Rejection(MyBlockProblem.NOT_A_COPY, "own"), UpdateFromMyBlocks.validate(context, UpdateFromMyBlocks.Input("own", "0000", "0000")))
        context.make(EditBlock, EditBlock.Input("Enemy", 0, 0, BlockDefinition.Kotlin("turn()")))
        assertEquals(Rejection(MyBlockProblem.CALLED_IN_KOTLIN, "Enemy", "turn"), UpdateFromMyBlocks.validate(context, UpdateFromMyBlocks.Input("turn", MyBlock.of(newer).version, MyBlock.of(turn).version)))
    }

    @Test
    fun oneThatTakesTimeGoesOnlyWhereSomethingWaitsForIt() = runTest {
        val waiting = block("turn", TimeBlock.Wait())
        keep(waiting, spin)
        val context = context()
        context.refreshMyBlocks()
        assertEquals(Rejection(PlacementProblem.BLOCK_TAKES_TIME_OUTSIDE_ROUTINE), CallMyBlock.validate(context, CallMyBlock.Input("Enemy", 0, "spin")), "What it calls waits.")
        context.make(AddEvent, AddEvent.Input("Enemy", EventType.ROUTINE, routine = "patrol"))
        context.make(CallMyBlock, CallMyBlock.Input("Enemy", 1, "spin"))
        assertEquals(listOf("turn", "spin"), context.blockTypes!!.projectBlocks.value.map { it.name })
    }

    @Test
    fun anUpdateThatStartsTakingTimeNeedsItsCallsToWait() = runTest {
        val newer = block("turn", TimeBlock.Wait())
        keep(newer)
        val context = context(turn.asCopyOf(turn))
        context.refreshMyBlocks()
        val input = UpdateFromMyBlocks.Input("turn", MyBlock.of(newer).version, MyBlock.of(turn).version)
        assertNull(UpdateFromMyBlocks.validate(context, input))
        context.make(EditBlock, EditBlock.Input("Enemy", 0, 0, BlockDefinition.CallBlock("turn")))
        assertEquals(PlacementProblem.CUSTOM_BLOCK_CALLED_WHERE_NOTHING_WAITS, UpdateFromMyBlocks.validate(context, input)?.reason)
    }

    @Test
    fun oneIsRemovedUnlessAnotherCallsItAndCopiesStay() = runTest {
        keep(turn, spin)
        val context = context(turn.asCopyOf(turn))
        context.refreshMyBlocks()
        assertEquals(Rejection(MyBlockProblem.CALLED, "turn", "spin"), RemoveFromMyBlocks.validate(context, RemoveFromMyBlocks.Input("turn")))
        assertEquals(listOf("turn"), context.assertRoundTrip(Invocation(RemoveFromMyBlocks, RemoveFromMyBlocks.Input("spin"))) { library.refresh().blocks.map { it.name } })
        context.make(RemoveFromMyBlocks, RemoveFromMyBlocks.Input("turn"))
        assertEquals(MyBlock.of(turn).origin, context.projectBlock("turn").origin)
    }

    @Test
    fun undoingNeverTakesBackWhatAnotherChangedSince() = runTest {
        val context = context(turn)
        val undo = assertNotNull(AddToMyBlocks.apply(context, added("turn")).inverse).copy(isRestoring = true)
        keep(block("turn", BlockDefinition.Log("Better")))
        assertNotNull(undo.apply(context).failure)
        assertEquals(MyBlock.of(turn).origin, context.projectBlock("turn").origin, "All of it stays.")
        assertEquals(MyBlock.of(block("turn", BlockDefinition.Log("Better"))), library.refresh()["turn"])
    }

    @Test
    fun twoBlocksOfTheProjectNeverBecomeOne() = runTest {
        keep(turn)
        val own = block("turn", BlockDefinition.Log("Another"))
        val context = context(own, turn.asCopyOf(turn).copy(name = "turn2"), block("dance", BlockDefinition.CallBlock("turn"), BlockDefinition.CallBlock("turn2")))
        context.refreshMyBlocks()
        context.make(AddToMyBlocks, added("dance"))
        assertEquals(listOf("dance", "turn", "turn3"), library.refresh().blocks.map { it.name })
        assertEquals(listOf(BlockDefinition.CallBlock("turn3"), BlockDefinition.CallBlock("turn")), library.state.value["dance"]?.definition?.blocks)
        assertEquals(MyBlock.of(turn), library.state.value["turn"], "The library's own stays.")
        assertEquals(MyBlock.of(own.copy(name = "turn3")).origin, context.projectBlock("turn").origin)
    }

    @Test
    fun whatStartsTakingTimeIsntPutWhereNothingWaits() = runTest {
        val counting = block("count", BlockDefinition.CallBlock("turn")).copy(result = CustomBlockResult.NUMBER)
        keep(turn, counting)
        val waiting = turn.copy(blocks = listOf(TimeBlock.Wait()))
        val context = context(waiting)
        context.refreshMyBlocks()
        assertEquals(Rejection(MyBlockProblem.TAKES_TIME_NOW, "turn"), AddToMyBlocks.preview(context, "turn").rejection)
        keep(counting.copy(result = null))
        assertNull(AddToMyBlocks.preview(context, "turn").rejection)
    }

    @Test
    fun whatTheProjectChangedSinceItWasShownIsntAdded() = runTest {
        val older = block("turn", BlockDefinition.Log("Before"))
        keep(older)
        val context = context(turn)
        context.refreshMyBlocks()
        val agreed = AddToMyBlocks.Input("turn", AddToMyBlocks.preview(context, "turn").agreed)
        context.blockTypes!!.putProjectBlock(turn.copy(description = "Changed behind the dialog."))
        assertEquals(Rejection(MyBlockProblem.CHANGED_HERE, "turn"), AddToMyBlocks.apply(context, agreed).failure)
        assertEquals(MyBlock.of(older), library.refresh()["turn"])
    }

    @Test
    fun aCopyChangedIntoAnotherBlockIsAddedBesideTheOneItWas() = runTest {
        keep(turn, spin)
        val slower = turn.copy(name = "turnSlowly", parameters = listOf(PropertyDefinition.Number("speed"))).copy(origin = MyBlock.of(turn).origin)
        val context = context(slower)
        context.refreshMyBlocks()
        assertEquals(Rejection(MyBlockProblem.CALLED_DIFFERENTLY, "turn", "spin"), AddToMyBlocks.preview(context, "turnSlowly").rejection)
        context.make(AddToMyBlocks, AddToMyBlocks.Input("turnSlowly", isNew = true))
        assertEquals(listOf("spin", "turn", "turnSlowly"), library.refresh().blocks.map { it.name })
        assertEquals("turnSlowly", context.projectBlock("turnSlowly").origin?.name)
        assertEquals(Rejection(MyBlockProblem.DIFFERS, "turnSlowly"), AddToMyBlocks.validate(context, AddToMyBlocks.Input("turnSlowly", isNew = true)))
    }

    @Test
    fun aPastedCopyIsABlockOfItsOwnButOneBroughtBackIsnt() = runTest {
        keep(turn)
        val copy = turn.asCopyOf(turn)
        val context = context(copy)
        context.make(InsertEvent, InsertEvent.Input(ProjectCustomBlocks.TYPE_NAME, 1, copy))
        assertNull(context.projectBlock("turn2").origin)
        assertEquals(copy.origin, context.projectBlock("turn").origin)
        context.make(InsertEvent, InsertEvent.Input("Enemy", 1, copy))
        assertNull(context.blockTypes!!["Enemy"]!!.events.last().origin, "Only shared ones are copies.")
        val other = context()
        other.make(InsertEvent, InsertEvent.Input(ProjectCustomBlocks.TYPE_NAME, 0, copy))
        assertEquals(copy.origin, other.projectBlock("turn").origin, "In another project it is its copy too.")
    }

    @Test
    fun aRemovalThatCantBeUndoneNowCanBeLater() = runTest {
        keep(turn)
        val executor = CommandExecutor(context(), testScope())
        executor.execute(Invocation(RemoveFromMyBlocks, RemoveFromMyBlocks.Input("turn")))
        assertEquals(emptyList(), library.refresh().blocks)
        val inTheWay = File(folder, "turn.json").apply { mkdirs() }
        assertIs<CommandOutcome.Rejected>(executor.step(isUndo = true))
        assertEquals(1, executor.history.value.undoable.size)
        inTheWay.deleteRecursively()
        assertIs<CommandOutcome.Success>(executor.step(isUndo = true))
        assertEquals(listOf(MyBlock.of(turn)), library.refresh().blocks)
    }

    @Test
    fun oneThatTakesTimeBringsARoutineForIt() = runTest {
        val waiting = block("turn", TimeBlock.Wait())
        keep(waiting)
        val context = context()
        context.refreshMyBlocks()
        context.assertRoundTrip(Invocation(CallMyBlock, CallMyBlock.Input("Enemy", eventIndex = null, "turn"))) { context.blockTypes!!["Enemy"] to context.blockTypes.projectBlocks.value }
        val routine = context.blockTypes!!["Enemy"]!!.events.last()
        assertEquals(EventType.ROUTINE, routine.type)
        assertEquals(listOf<BlockDefinition>(BlockDefinition.CallBlock("turn")), routine.blocks)
        assertNotNull(CallMyBlock.validate(context, CallMyBlock.Input(ProjectCustomBlocks.TYPE_NAME, eventIndex = null, "turn")))
    }
}
