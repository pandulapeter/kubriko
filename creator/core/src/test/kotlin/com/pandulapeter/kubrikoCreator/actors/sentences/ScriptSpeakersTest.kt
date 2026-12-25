/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.actors.sentences

import com.pandulapeter.kubrikoCreator.actors.ActorTypeDefinition
import com.pandulapeter.kubrikoCreator.actors.ActorTypeFamily
import com.pandulapeter.kubrikoCreator.actors.BlockDefinition
import com.pandulapeter.kubrikoCreator.actors.BlockTypeKind
import com.pandulapeter.kubrikoCreator.actors.CastCheck
import com.pandulapeter.kubrikoCreator.actors.CastMemberDefinition
import com.pandulapeter.kubrikoCreator.actors.CastMemberNaming
import com.pandulapeter.kubrikoCreator.actors.ConditionDefinition
import com.pandulapeter.kubrikoCreator.actors.ConversationBlock
import com.pandulapeter.kubrikoCreator.actors.Conversations
import com.pandulapeter.kubrikoCreator.actors.NameProblem
import com.pandulapeter.kubrikoCreator.actors.Speaker
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

/**
 * Who speaks in a script written elsewhere, and what its lines without quotes, or with only the first of them, say.
 */
class ScriptSpeakersTest {
    private val cast = listOf(CastMemberDefinition("Smith", "Villager", title = "The old smith"))
    private val scope = WordedBlocks.scope.copy(typeName = Conversations.TYPE_NAME, kind = BlockTypeKind.MANAGER, family = ActorTypeFamily(listOf(ActorTypeDefinition("Villager")), cast = cast))
    private val reader = SentenceReader(scope)
    private val smith = Speaker.Member("Smith")

    @Test
    fun aCueSaysWhoSpeaksHowAndWhat() {
        assertEquals(ScriptSpeakers.Cue("Smith", listOf("(quietly)"), "Go."), ScriptSpeakers.cueIn("Smith (quietly): Go.", scope))
        assertEquals(ScriptSpeakers.Cue("THE OLD SMITH", emptyList(), ""), ScriptSpeakers.cueIn("THE OLD SMITH (CONT'D)", scope))
        listOf("Smithy: Go.", "Smith walks in", "Marta: Go.").forEach { assertNull(ScriptSpeakers.cueIn(it, scope), it) }
    }

    @Test
    fun onlyWhatLooksLikeANameIsTakenForSomeoneNotInTheCast() {
        listOf("MARTA" to "MARTA", "Marta: Hello." to "Marta", "MARTA (V.O.)" to "MARTA", "Dr. Kovács: Next!" to "Dr. Kovács", "Guard 2: Halt!" to "Guard 2", "Lady of the Lake: Come." to "Lady of the Lake")
            .forEach { (line, speaker) -> assertEquals(speaker, ScriptSpeakers.unknownCueIn(line, scope)?.speaker, line) }
        listOf(
            "INT. HOUSE", "INT. HOUSE - NIGHT", "SCENE 2", "FADE OUT", "CUT TO:", "THE END", "Note: they are lying", "TODO: more", "Marta", "What he said: nothing", "GO AWAY!", "3: wait", "Smith: Go.", "MARTA AND ANNA",
        ).forEach { assertNull(ScriptSpeakers.unknownCueIn(it, scope), it) }
    }

    @Test
    fun aSpeakerJoinsTheCastByANameTheirCuesAreReadAs() {
        assertEquals(CastMemberDefinition("Marta", "Villager"), SpeakerNames.memberCalled("MARTA", "Villager", emptyList()))
        assertEquals(CastMemberDefinition("Marta2", "Villager", title = "Marta"), SpeakerNames.memberCalled("Marta", "Villager", listOf("marta")))
        assertEquals(CastMemberDefinition("LadyOfTheLake", "Villager", title = "Lady of the Lake"), SpeakerNames.memberCalled("LADY OF THE LAKE", "Villager", emptyList()))
        assertEquals(CastMemberDefinition("DrKovacs", "Villager", title = "Dr. Kovács"), SpeakerNames.memberCalled("Dr. Kovács", "Villager", emptyList()))
        assertEquals(CastMemberDefinition(CastMemberNaming.DEFAULT_NAME, "Villager", title = "Иван"), SpeakerNames.memberCalled("Иван", "Villager", emptyList()))
    }

    @Test
    fun nobodyIsCalledWhatANoteReadsAs() {
        assertEquals(NameProblem.CAST_MEMBER_READS_AS_NOTE, CastMemberNaming.validate("Note", emptyList()))
        assertNull(CastMemberNaming.validate("Notes", emptyList()))
    }

    @Test
    fun aSectionsNameHasNoPeriodButWhatIsSaidKeepsIts() = listOf(
        "Section: Again." to ConversationBlock.Section("Again"),
        "Go to section Again." to ConversationBlock.GoToSection("Again"),
        "Smith: Again." to ConversationBlock.Say(smith, "Again."),
    ).forEach { (line, block) -> assertEquals(listOf<BlockDefinition>(block), reader.read(line), line) }

    @Test
    fun quotesThatAreNotClosedAreNoPartOfWhatIsSaid() =
        listOf("Smith: “Come in.", "Smith: \"Come in.").forEach { assertEquals(listOf<BlockDefinition>(ConversationBlock.Say(smith, "Come in.")), reader.read(it), it) }

    @Test
    fun theCastIsAskedAboutOnlyWhereThereIsOneAndWhereItCanBe() {
        fun checksOffered(reader: SentenceReader) = listOf("if Smith is here", "if Smith is gone", "if this Actor is", "if the other Actor is").flatMap(reader::matching)
            .mapNotNull { ((it as? BlockDefinition.If)?.condition as? ConditionDefinition.CastMember)?.check }.toSet()
        assertEquals(emptySet(), checksOffered(SentenceReader(WordedBlocks.scope)))
        assertEquals(setOf(CastCheck.HERE, CastCheck.GONE), checksOffered(SentenceReader(scope.copy(otherActor = null))))
        assertEquals(CastCheck.entries.toSet(), checksOffered(SentenceReader(WordedBlocks.scope.copy(family = scope.family))))
    }
}
