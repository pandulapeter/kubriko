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
import com.pandulapeter.kubrikoCreator.actors.BlockNesting
import com.pandulapeter.kubrikoCreator.actors.BlockScope
import com.pandulapeter.kubrikoCreator.actors.BlockTypeDefinition
import com.pandulapeter.kubrikoCreator.actors.Comparison
import com.pandulapeter.kubrikoCreator.actors.ConditionDefinition
import com.pandulapeter.kubrikoCreator.actors.DefinitionKinds
import com.pandulapeter.kubrikoCreator.actors.EventDefinition
import com.pandulapeter.kubrikoCreator.actors.EventType
import com.pandulapeter.kubrikoCreator.actors.KeyChoice
import com.pandulapeter.kubrikoCreator.actors.ManagerTypeDefinition
import com.pandulapeter.kubrikoCreator.actors.NoteBlock
import com.pandulapeter.kubrikoCreator.actors.NumberValue
import com.pandulapeter.kubrikoCreator.actors.PlacementProblem
import com.pandulapeter.kubrikoCreator.actors.PropertyDefinition
import com.pandulapeter.kubrikoCreator.actors.RoutineBlock
import com.pandulapeter.kubrikoCreator.actors.TimeBlock
import com.pandulapeter.kubrikoCreator.actors.scopesOf
import com.pandulapeter.kubrikoCreator.actors.sentences.SentenceWriter
import com.pandulapeter.kubrikoCreator.commands.CommandProblem
import com.pandulapeter.kubrikoCreator.commands.Rejection
import com.pandulapeter.kubrikoCreator.commands.commandContext
import com.pandulapeter.kubrikoCreator.context.VillageFixture
import com.pandulapeter.kubrikoCreator.foundation.EditorMutation
import com.pandulapeter.kubrikoCreator.foundation.english
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals

class WrittenPageReaderTest {
    private val low = BlockDefinition.If(ConditionDefinition.Number("hp", Comparison.LESS, NumberValue.Fixed(3f)))
    private val five = BlockDefinition.SetNumber("hp", NumberValue.Fixed(5f))
    private val stop = BlockDefinition.Stop()
    private val frame = EventDefinition(EventType.EVERY_FRAME, blocks = listOf(stop))
    private val ball = ActorTypeDefinition("Ball", properties = listOf(PropertyDefinition.Number("hp")), states = listOf("idle"), events = listOf(frame))

    private fun read(text: String, type: BlockTypeDefinition = ball, into: EventDefinition? = frame, choices: Map<Int, Int> = emptyMap()) =
        WrittenPageReader(type, BlockScope.of(type, listOf(type)), KeyChoice::composeKeyName).read(text.trimIndent(), into, gap = 1, choices)

    @Test
    fun indentationEndsSections() {
        val page = read(
            """
            Every frame
                If hp is less than 3
                    Set hp to 5
                Otherwise
                    Stop
                Set hp to 5

            When Spacebar is pressed
                If hp is less than 3
                    Stop
            """,
        )
        assertEquals(
            listOf(
                EventDefinition(EventType.EVERY_FRAME, blocks = listOf(low, five, BlockDefinition.Else, stop, BlockDefinition.End, five)),
                EventDefinition(EventType.KEY_PRESSED, key = KeyChoice.SPACE, blocks = listOf(low, stop, BlockDefinition.End)),
            ),
            page.events,
        )
        assertEquals(listOf(0, 1, 0, 1, 0), page.parts.first().lines.map { it.depth })
        assertEquals(emptyList(), page.blocks)
    }

    @Test
    fun writtenEndsCountWhereNothingIsIndented() {
        val page = read("- If hp is less than 3\n- Set hp to 5\n- End\n1. Stop")
        assertEquals(listOf(low, five, BlockDefinition.End, stop), page.blocks)
        assertEquals(emptyList(), page.events)
        assertEquals(listOf(stop), read("End\nStop").blocks, "There is nothing to end.")
    }

    @Test
    fun aCallOfACustomBlockGivenAnotherActorIsReadOnlyWhereItIsOne() {
        val page = read("Custom Block hit, given an Actor of Ball\n    Remove the other Actor\nWhen it collides with Ball\n    Run hit\nEvery frame\n    Run hit")
        val given = EventDefinition(EventType.CUSTOM_BLOCK, name = "hit", otherActorType = "Ball", blocks = listOf(BlockDefinition.RemoveOther))
        val collision = EventDefinition(EventType.COLLISION, otherActorType = "Ball", blocks = listOf(BlockDefinition.CallBlock("hit")))
        assertEquals(listOf(given, collision, EventDefinition(EventType.EVERY_FRAME, blocks = listOf(NoteBlock("Run hit")))), page.events)
    }

    @Test
    fun aLineThatIsNoBlockThereBecomesANote() {
        val page = read("Greet the player\nWait 2 seconds\nRemove the other Actor\nOtherwise\nSet mana to 3\nStop.")
        val notes = listOf("Greet the player", "Wait 2 seconds", "Remove the other Actor", "Otherwise", "Set mana to 3")
        assertEquals(notes.map(::NoteBlock) + stop, page.blocks)
        assertEquals(notes, page.parts.single().lines.filter { it.isNote }.map { it.text })
        assertEquals(listOf(TimeBlock.Wait(NumberValue.Fixed(2f))), read("## Routine patrol\nWait 2 seconds").events.single().blocks)
    }

    @Test
    fun whatIsUnderAnUnknownHeadingIsLeftOut() {
        val indented = read("Every frame\n    Stop\n\nWhen it collides with Brick\n    Remove this Actor\nThe boss arrives\n    Stop\nWhen the state … starts:\n    Stop")
        val unknown = Rejection(CommandProblem.WRITTEN_HEADING_UNKNOWN, "Ball")
        assertEquals(listOf(frame), indented.events)
        assertEquals(listOf(null, unknown, unknown, Rejection(PlacementProblem.STATE_MISSING)), indented.parts.map { it.problem })
        assertEquals(listOf("Remove this Actor"), indented.parts[1].lines.map { it.text })
        val flush = read("Set hp to 5\nWhen it collides with Brick\nRemove this Actor\nEvery frame\nStop")
        assertEquals(listOf(five) to listOf(frame), flush.blocks to flush.events)
        val alone = read("When it collides with Brick\n    Remove this Actor")
        assertEquals(emptyList<Any>(), alone.blocks + alone.events)
        assertEquals(listOf(low, stop, BlockDefinition.End), read("When hp is less than 3\n    Stop").blocks.map { if (it is BlockDefinition.If) low else it }, "A Block may start as a heading does.")
    }

    @Test
    fun anUnknownHeadingIsToldWhateverIsAboveAndUnderIt() {
        val afterIndented = read("Every frame\nIf hp is less than 3\n    Stop\nWhen it collides with Brick\nRemove this Actor")
        assertEquals(listOf(listOf(low, stop, BlockDefinition.End)), afterIndented.events.map { it.blocks })
        val holdingEnds = read("Every frame\n    Stop\nWhen the boss arrives\n    Unless hp is low\n        Stop\n    End\n    Set hp to 5")
        assertEquals(listOf(frame), holdingEnds.events)
        listOf("While the player is running", "When the boss arrives, while Chasing", "Custom Block Take damage", "Routine Take apples", "Routine take apples:").forEach { heading ->
            assertEquals(listOf(frame), read("Every frame\nStop\n$heading\nSet hp to 5").events, heading)
        }
        assertEquals(listOf(frame), read("Every frame\nStop\nWhen the boss arrives\nWhen mana is less than 3\nStop\nEnd\nSet hp to 5").events)
    }

    @Test
    fun whatIsInASectionThatCantBeReadBecomesNotes() {
        val angry = NoteBlock("If the boss is angry")
        val written = read("If hp is less than 3\nIf the boss is angry\nStop\nRepeat 2 times\nStop\nEnd\nOtherwise\nStop\nEnd\nSet hp to 5\nEnd\nStop")
        val notes = listOf(angry) + listOf("Stop", "Repeat 2 times", "Stop", "Otherwise", "Stop").map(::NoteBlock)
        assertEquals(listOf(low) + notes + listOf(five, BlockDefinition.End, stop), written.blocks)
        assertEquals(listOf(0, 1, 2, 2, 3, 1, 2, 1, 0, 0), written.parts.single().lines.map { it.depth })
        val indented = read("If the boss is angry\n    Stop\n    If hp is less than 3\n        Stop\nElse\n    Stop\nSet hp to 5")
        assertEquals(listOf(angry) + listOf("Stop", "If hp is less than 3", "Stop", "Else", "Stop").map(::NoteBlock) + five, indented.blocks)
        val both = read("If hp is less than 3\n    Greet the player\n        Stop\n    Set hp to 5\nEnd\nStop")
        assertEquals(listOf(low, NoteBlock("Greet the player"), NoteBlock("Stop"), five, BlockDefinition.End, stop), both.blocks)
    }

    @Test
    fun whatHasNoEndOfItsOwnLeavesTheOthersTheirs() {
        fun notes(vararg texts: String) = texts.map(::NoteBlock)
        val prose = read("If hp is less than 3\nWith luck this is enough\nStop\nEnd\nSet hp to 5")
        assertEquals(listOf(low) + notes("With luck this is enough") + listOf(stop, BlockDefinition.End, five), prose.blocks)
        val tooFew = read("If hp is less than 3\nIf the boss is angry\nStop\nEnd\nSet hp to 5")
        assertEquals(listOf(low) + notes("If the boss is angry", "Stop") + listOf(BlockDefinition.End, five), tooFew.blocks)
        val holding = read("If hp is less than 3\nGreet the player\n    Stop\nEnd\nSet hp to 5")
        assertEquals(listOf(low) + notes("Greet the player", "Stop") + listOf(BlockDefinition.End, five), holding.blocks)
        val own = read("Unless the boss sleeps\n    Stop\nEnd\nSet hp to 5")
        assertEquals(notes("Unless the boss sleeps", "Stop") + five, own.blocks)
    }

    @Test
    fun endsArePairedInTheirOrder() {
        val elseIf = read("If hp is less than 3\nStop\nElse if hp is less than 5\nStop\nEnd\nSet hp to 5\nIf the boss is angry\nStop\nEnd")
        assertEquals(listOf(low, stop, NoteBlock("Else if hp is less than 5"), NoteBlock("Stop"), BlockDefinition.End, five, NoteBlock("If the boss is angry"), NoteBlock("Stop")), elseIf.blocks)
        val cut = read("If hp is less than 3\nIf the boss is angry\nStop\nEnd\nSet hp to 5\nEnd\nIf hp is less than 3\nStop")
        assertEquals(listOf(low, NoteBlock("If the boss is angry"), NoteBlock("Stop"), five, BlockDefinition.End, low, stop, BlockDefinition.End), cut.blocks)
    }

    @Test
    fun aConditionWithoutAnEndIsNeverLeftOut() {
        val angry = read("If the boss is angry\nStop\nIf hp is less than 3\nStop\nEnd")
        assertEquals(listOf("If the boss is angry", "Stop", "If hp is less than 3", "Stop").map(::NoteBlock), angry.blocks)
        val stray = read("If hp is less than 3\nStop\nEnd\nOtherwise\nSet hp to 5\nEnd\nStop")
        assertEquals(listOf(low, stop, BlockDefinition.End, NoteBlock("Otherwise"), NoteBlock("Set hp to 5"), stop), stray.blocks)
        val indented = read("If unsure, ask the designer\nSet hp to 5\nIf hp is less than 3\n    Stop\nEnd")
        assertEquals(listOf(NoteBlock("If unsure, ask the designer"), five, low, stop, BlockDefinition.End), indented.blocks)
        val outdented = read("If hp is less than 3\n    Stop\n    If hp is less than 3\nSet hp to 5\nIf hp is less than 3\nStop\nEnd")
        assertEquals(listOf(low, stop, low, BlockDefinition.End, BlockDefinition.End, five, low, stop, BlockDefinition.End), outdented.blocks)
    }

    @Test
    fun anElseTellsWhoseTheEndIs() {
        val page = read("If hp is less than 3\nRepeat 2 times\nStop\nOtherwise\nSet hp to 5\nEnd\nSet hp to 5")
        assertEquals(low to five, page.blocks.first() to page.blocks.last())
        assertEquals(2, page.blocks.count { it == BlockDefinition.End })
    }

    @Test
    fun anEndOfABlockWithoutASectionEndsNothingElse() {
        val page = read("If hp is less than 3\n    Stop\n        Set hp to 5\n    End\n    Set hp to 5\nEnd\nStop")
        assertEquals(listOf(low, stop, five, five, BlockDefinition.End, stop), page.blocks)
    }

    @Test
    fun anElseWithAConditionIsNoElse() {
        val elseIf = NoteBlock("Else if hp is less than 5")
        val noted = listOf(low, stop, elseIf, NoteBlock("Set hp to 5"), BlockDefinition.End, five)
        assertEquals(noted, read("If hp is less than 3\nStop\nElse if hp is less than 5\nSet hp to 5\nEnd\nSet hp to 5").blocks)
        assertEquals(noted, read("If hp is less than 3\n    Stop\nElse if hp is less than 5\n    Set hp to 5\nEnd\nSet hp to 5").blocks)
        val withElse = listOf(low, stop, elseIf) + listOf("Set hp to 5", "Else", "Stop").map(::NoteBlock)
        assertEquals(withElse + BlockDefinition.End + five, read("If hp is less than 3\nStop\nElse if hp is less than 5\nSet hp to 5\nElse\nStop\nEnd\nSet hp to 5").blocks)
        assertEquals(listOf(low, stop, BlockDefinition.End) + withElse.drop(2) + five, read("If hp is less than 3\n    Stop\nElse if hp is less than 5\n    Set hp to 5\nElse\n    Stop\nSet hp to 5").blocks)
    }

    @Test
    fun aLineIsNoHeadingWhereItOpensASectionOrOnlySaysSomething() {
        assertEquals(listOf(NoteBlock("When mana is less than 3"), NoteBlock("Stop"), five), read("When mana is less than 3\nStop\nEnd\nSet hp to 5").blocks)
        assertEquals(listOf(NoteBlock("While testing, keep this low"), five), read("While testing, keep this low\nSet hp to 5").blocks)
        assertEquals(emptyList(), read("While the game rests is held\nSet hp to 5").blocks)
        listOf("Routine checks go here", "Routine HP checks go here", "Custom Block calls go here").forEach { remark ->
            assertEquals(listOf(five, NoteBlock(remark), stop), read("Set hp to 5\n$remark\nStop").blocks)
        }
        val whileInside = read("When mana is less than 3\nWhile the player runs\nStop\nEnd\nSet hp to 5")
        assertEquals(listOf("When mana is less than 3", "While the player runs", "Stop").map(::NoteBlock) + five, whileInside.blocks)
        assertEquals(listOf(NoteBlock("Repeat as needed"), five, low, stop, BlockDefinition.End, stop), read("Repeat as needed\nSet hp to 5\nIf hp is less than 3\nStop\nEnd\nStop").blocks)
        val brick = ActorTypeDefinition("Brick")
        fun readBeside(text: String, into: EventDefinition, gap: Int) = WrittenPageReader(ball, BlockScope.of(ball, listOf(ball, brick)), KeyChoice::composeKeyName).read(text, into, gap)
        val near = "When the distance to the other Actor is less than 50\nRemove the other Actor\nEnd"
        val section = readBeside("With every Actor of Brick\n$near\nEnd\nStop", frame, gap = 1)
        val nearIf = near.replace("When", "If")
        assertEquals(1, readBeside("With every Actor of Brick\nWith luck this is enough\n$nearIf\nEnd", frame, gap = 1).parts.single().lines.count { it.isNote })
        // Nothing is watched for each of several Actors, so that is a note, and the rest stays.
        val notes = near.lines().take(2).map(::NoteBlock)
        assertEquals(listOf(BlockDefinition.WithActors("Brick")) + notes + listOf(BlockDefinition.End, stop), section.blocks)
        assertEquals(listOf(BlockDefinition.If(low.condition, whenBecomesTrue = true), stop, BlockDefinition.End), read("When hp is less than 3\nStop\nEnd").blocks)
        val inSection = frame.copy(blocks = listOf(BlockDefinition.WithActors("Brick"), BlockDefinition.End))
        assertEquals(notes, readBeside(near, inSection, gap = 1).blocks)
    }

    @Test
    fun anElseAndAColonAreReadHoweverTheyAreWritten() {
        val expected = listOf(low, five, BlockDefinition.Else, stop, BlockDefinition.End)
        listOf("Otherwise", "Otherwise:", "Else", "else:").forEach { word ->
            listOf("", ":").forEach { colon -> assertEquals(expected, read("If hp is less than 3$colon\n    Set hp to 5\n$word\n    Stop").blocks, word + colon) }
            assertEquals(expected, read("If hp is less than 3\nSet hp to 5\n$word\nStop\nEnd").blocks, word)
        }
    }

    @Test
    fun whatThePageAddsCanBeNamedOnIt() {
        val (first, custom, routine) = read("Every frame:\n  Run greet\n  Start the routine patrol\nCustom Block greet\n  Stop\nRoutine patrol").events
        assertEquals(listOf(BlockDefinition.CallBlock("greet"), RoutineBlock.StartRoutine("patrol")), first.blocks)
        assertEquals(EventDefinition(EventType.CUSTOM_BLOCK, name = "greet", blocks = listOf(stop)), custom)
        assertEquals(EventDefinition(EventType.ROUTINE, routine = "patrol"), routine)
    }

    @Test
    fun anEventTheTypeCantHaveIsLeftOutWithItsLines() {
        val page = read("When the game starts\n  Stop\nWhile in the state idle, as a routine\nWhile in the state idle, as a routine")
        assertEquals(listOf(Rejection(PlacementProblem.EVENT_GAME_STARTED_IN_ACTOR_TYPE), null, Rejection(CommandProblem.ROUTINE_TAKEN, "idle", "Ball")), page.parts.map { it.problem })
        assertEquals(listOf(EventDefinition(EventType.STATE_ROUTINE, state = "idle")), page.events)
    }

    @Test
    fun oneOfSeveralReadingsIsChosen() {
        val type = ball.copy(events = listOf(frame) + listOf("first", "second").map { EventDefinition(EventType.CUSTOM_BLOCK, name = it, sentence = "Greet the player") })
        val line = read("Greet the player", type).parts.single().lines.single()
        assertEquals(listOf<BlockDefinition>(BlockDefinition.CallBlock("first"), BlockDefinition.CallBlock("second")), line.choices)
        assertEquals(line.choices.first(), line.block)
        assertEquals(listOf(line.choices.last()), read("Greet the player", type, choices = mapOf(0 to 1)).blocks)
    }

    @Test
    fun aTextIsReadUpToALength() {
        val page = read("Stop\n".repeat(WrittenPageReader.MAXIMUM_LINES + 1))
        assertEquals(WrittenPageReader.MAXIMUM_LINES to true, page.blocks.size to page.isCut)
        assertEquals(false, read("Stop\n".repeat(WrittenPageReader.MAXIMUM_LINES)).isCut)
    }

    @OptIn(EditorMutation::class)
    @Test
    fun aRealGamesPagesAreReadBackAndCanBeAdded() = runTest {
        val types = VillageFixture.types
        fun context(types: List<BlockTypeDefinition>) = commandContext(*types.toTypedArray()).also {
            listOf(VillageFixture.SCENE, VillageFixture.BARN).forEach { scene -> it.scenes.write(scene, "[]") }
            it.blockTypes!!.replaceDefinitions(DefinitionKinds.CAST, put = listOf(VillageFixture.baker))
            it.blockTypes.replaceDefinitions(DefinitionKinds.CONVERSATIONS, put = listOf(VillageFixture.bread))
        }
        val context = context(types)
        types.filter { it.events.isNotEmpty() }.forEach { type ->
            val scope = context.scopeOf(type)
            val text = type.events.joinToString("\n") { event -> event.asText(scope) }
            // Without its own Events, so that no name in the text is taken.
            val empty = if (type is ActorTypeDefinition) type.copy(events = emptyList()) else (type as ManagerTypeDefinition).copy(events = emptyList())
            val page = WrittenPageReader(empty, scope, KeyChoice::composeKeyName).read(text, into = null, gap = 0)
            assertEquals(type.events.map { it.type to it.blocks }, page.events.map { it.type to it.blocks }, type.name)
            assertEquals(null, InsertWritten.validate(context(types.map { if (it == type) empty else it }), InsertWritten.Input(type.name, events = page.events)), type.name)
        }
    }

    private fun EventDefinition.asText(typeScope: BlockScope): String {
        val scopes = typeScope.forEvent(this).scopesOf(blocks)
        val nesting = BlockNesting.of(blocks).first
        return (listOf(SentenceWriter(typeScope.forEvent(this)).headingOf(this).english) + blocks.indices.map { "    ".repeat(nesting[it].depth + 1) + SentenceWriter(scopes[it]).sentenceOf(blocks[it]).english }).joinToString("\n")
    }
}
