/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.context

import com.pandulapeter.kubrikoCreator.actors.ActorTypeDefinition
import com.pandulapeter.kubrikoCreator.actors.BlockDefinition
import com.pandulapeter.kubrikoCreator.actors.BlockTypeDefinition
import com.pandulapeter.kubrikoCreator.actors.CastMemberDefinition
import com.pandulapeter.kubrikoCreator.actors.ConversationBlock
import com.pandulapeter.kubrikoCreator.actors.CustomEventDefinition
import com.pandulapeter.kubrikoCreator.actors.DefinitionKind
import com.pandulapeter.kubrikoCreator.actors.DefinitionKinds
import com.pandulapeter.kubrikoCreator.actors.DefinitionSets
import com.pandulapeter.kubrikoCreator.actors.EventDefinition
import com.pandulapeter.kubrikoCreator.actors.EventReceivers
import com.pandulapeter.kubrikoCreator.actors.EventType
import com.pandulapeter.kubrikoCreator.actors.KotlinWord
import com.pandulapeter.kubrikoCreator.actors.ManagerTypeDefinition
import com.pandulapeter.kubrikoCreator.actors.NumberValue
import com.pandulapeter.kubrikoCreator.actors.ProjectModel
import com.pandulapeter.kubrikoCreator.actors.PropertyDefinition
import com.pandulapeter.kubrikoCreator.actors.Speaker
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class DigestTextTest {
    private val game = ManagerTypeDefinition(name = "Game", description = "keeps the score", properties = listOf(PropertyDefinition.Number("score")))
    private val ball = ActorTypeDefinition(
        name = "Ball",
        description = "bounces off the paddle",
        events = listOf(
            EventDefinition(
                type = EventType.COLLISION,
                otherActorType = "Brick",
                blocks = listOf(BlockDefinition.RemoveOther, BlockDefinition.ChangeNumber("score", NumberValue.Fixed(10f), manager = "Game"), BlockDefinition.GoToScene("won")),
            ),
        ),
    )
    private val brick = ActorTypeDefinition(name = "Brick", folder = "walls", isSolid = true, sleepsFarAway = true, staysBetweenScenes = true)

    @Test
    fun anExpensiveFunctionSaysSo() {
        val sees = KotlinWord("game.sees", receiver = null, path = "Words.kt", parameters = emptyList(), sentence = "it sees", isExpensive = true)
        val digest = ProjectDigest.of("maze", project = ProjectModel.EMPTY.copy(words = listOf(sees, sees.copy(isExpensive = false), sees.copy(isExpensive = false, step = "seeing"))), sceneCounts = emptyMap(), sceneDescriptions = emptyMap())
        assertEquals(listOf("game.sees (): it sees, expensive", "game.sees (): it sees", "game.sees (): it sees, takes time"), digest.words.map { it.notation })
    }

    @Test
    fun aSmallGameIsDescribedInFull() {
        val digest = ProjectDigest.of(
            projectName = "breakout",
            project = projectWith(brick, game, ball),
            sceneCounts = mapOf("level" to mapOf("Ball" to 1, "Brick" to 40, "SceneSettings" to 1, "Game" to 1), "won" to emptyMap()),
            sceneDescriptions = mapOf("level" to "the only level"),
        )
        assertEquals(
            """
            Project breakout: 2 Actor types, 1 Manager type, and 2 Scenes.

            Actor types:
            - Ball: bounces off the paddle. Events: When it collides with Brick.
            - walls/Brick. Solid. Sleeps far off screen. Stays when the Scene changes.

            Manager types:
            - Game: keeps the score. Properties score: number = 0.
            A Scene can start these Properties at values of its own, in its file.

            Scenes:
            - level: the only level. Places Ball, Brick (40).
            - won.

            References:
            - Ball collides with Brick; changes Game.score; goes to Scene won.
            - Scene level gives values to Game.

            """.trimIndent(),
            DigestText.of(digest),
        )
    }

    @Test
    fun aLargeGameDropsDetailsFirstAndStaysUnderTheBudget() {
        val types = (1..400).map { index ->
            ActorTypeDefinition(
                name = "Enemy$index",
                folder = "enemies/wave${index % 7}",
                description = "an enemy of wave ${index % 7} that flies towards the player",
                properties = listOf(PropertyDefinition.Number("health", 3f)),
                events = listOf(EventDefinition(EventType.COLLISION, otherActorType = "Enemy${index % 400 + 1}")),
            )
        }
        val text = DigestText.of(ProjectDigest.of("shooter", ProjectModel.EMPTY.copy(types = types), emptyMap(), emptyMap()))
        assertTrue(text.length <= DigestText.BUDGET, "The digest is ${text.length} characters long.")
        assertFalse("health" in text)
        val medium = DigestText.of(ProjectDigest.of("shooter", ProjectModel.EMPTY.copy(types = types.take(50)), emptyMap(), emptyMap()))
        assertTrue(medium.length <= DigestText.BUDGET)
        assertContains(medium, "flies towards the player")
        assertFalse("health" in medium)
    }

    @Test
    fun aGameWhoseReferencesDoNotFitLosesThemBeforeItIsCutShort() {
        val types = (1..400).map { index -> ActorTypeDefinition(name = "Enemy$index", events = listOf(EventDefinition(EventType.COLLISION, otherActorType = "Enemy${index % 400 + 1}"))) }
        val text = DigestText.of(ProjectDigest.of("shooter", ProjectModel.EMPTY.copy(types = types), emptyMap(), emptyMap()))
        assertTrue(text.length <= DigestText.BUDGET, "The digest is ${text.length} characters long.")
        assertContains(text, "Enemy400")
        assertFalse("collides with" in text)
        assertFalse("Cut short" in text)
        assertTrue(text.endsWith("\nWhat refers to what is left out: the files have it.\n"))
        val huge = DigestText.of(ProjectDigest.of("shooter", ProjectModel.EMPTY.copy(types = (1..2_000).map { ActorTypeDefinition(name = "Enemy$it") }), emptyMap(), emptyMap()))
        assertTrue(huge.length <= DigestText.BUDGET, "The digest is ${huge.length} characters long.")
        assertContains(huge, "the files have the rest")
    }

    @Test
    fun aListOfNamesThatDoesNotFitIsCutBetweenTwoNames() {
        val text = DigestText.of(ProjectDigest.of("shooter", ProjectModel.EMPTY.copy(types = (1..2_000).map { ActorTypeDefinition(name = "Enemy$it") }), emptyMap(), emptyMap()))
        assertTrue(text.length <= DigestText.BUDGET, "The digest is ${text.length} characters long.")
        assertContains(text, "\nActor types:\n- Enemy1, Enemy10, ")
        assertTrue(Regex("Enemy\\d+, …\n\\(Cut short: the files have the rest\\.\\)\n$").containsMatchIn(text), text.takeLast(200))
    }

    @Test
    fun customEventsAreListedWithTheirParametersAndTheReferencesSayWhoSendsAndReceivesThem() {
        val hit = CustomEventDefinition("Hit", description = "the ball hit something", parameters = listOf(PropertyDefinition.Number("damage", 1f)), hasSender = true)
        val sender = ActorTypeDefinition(name = "Ball", events = listOf(EventDefinition(EventType.EVERY_FRAME, blocks = listOf(BlockDefinition.SendEvent("Hit", EventReceivers.ACTORS_OF_TYPE, actorType = "Brick")))))
        val receiver = ActorTypeDefinition(name = "Brick", events = listOf(EventDefinition(EventType.CUSTOM_EVENT, customEvent = "Hit")))
        val text = DigestText.of(ProjectDigest.of(projectName = "game", project = projectWith(sender, receiver).with(DefinitionKinds.CUSTOM_EVENTS, hit), sceneCounts = emptyMap(), sceneDescriptions = emptyMap()))
        assertContains(text, "Custom Events, which sendEvent Blocks send and customEvent Events receive:\n- Custom Event Hit, reaching its sender as other, taking damage (number, 1 if left out): the ball hit something\n")
        assertContains(text, "- Ball sends custom Event Hit; sends a custom Event to Brick.\n")
        assertContains(text, "- Brick receives custom Event Hit.\n")
    }

    @Test
    fun theCastIsListedWithWhatEachMemberIsAndHasOfItsOwn() {
        val villager = ActorTypeDefinition(name = "Villager", properties = listOf(PropertyDefinition.Number("hp", 1f)))
        val smith = CastMemberDefinition("Smith", "Villager", description = "Shoes the horses", values = listOf(PropertyDefinition.Number("hp", 9f)))
        val text = DigestText.of(ProjectDigest.of("game", projectWith(villager).with(DefinitionKinds.CAST, smith), sceneCounts = mapOf("main" to mapOf("Villager" to 3, "Smith" to 1)), sceneDescriptions = emptyMap()))
        assertContains(text, "The cast, one particular Actor each, named like an Actor type (.kubriko/cast):\n- Smith, a Villager: Shoes the horses. Its own hp: number = 9\n")
        assertFalse("The cast" in DigestText.of(ProjectDigest.of("game", projectWith(villager), emptyMap(), emptyMap())))
    }

    @Test
    fun aMemberOfTheCastWithoutATypeSaysSo() {
        val text = DigestText.of(ProjectDigest.of("game", projectWith().with(DefinitionKinds.CAST, CastMemberDefinition("Smith", "")), sceneCounts = emptyMap(), sceneDescriptions = emptyMap()))
        assertContains(text, "\n- Smith, of no Actor type yet")
    }

    @Test
    fun theConversationsAreListedWithWhoIsInThem() {
        val smith = CastMemberDefinition("Smith", "Villager")
        val greeting = EventDefinition(EventType.CONVERSATION, name = "Greeting", otherActorType = "Villager", description = "Asks for work", blocks = listOf(ConversationBlock.Say(Speaker.Member("Smith"), "What do you want?")))
        val project = projectWith(ActorTypeDefinition(name = "Villager")).with(DefinitionKinds.CAST, smith).with(DefinitionKinds.CONVERSATIONS, greeting)
        val text = DigestText.of(ProjectDigest.of("game", project, sceneCounts = emptyMap(), sceneDescriptions = emptyMap()))
        assertContains(text, "Conversations, which startConversation Blocks start (.kubriko/conversations):\n- Greeting, with an Actor of Villager, said by Smith: Asks for work\n")
        assertFalse("Conversations" in DigestText.of(ProjectDigest.of("game", projectWith(ActorTypeDefinition(name = "Villager")), emptyMap(), emptyMap())))
    }

    @Test
    fun theSceneValuesAreNamedOnlyWhereAScenesCouldGiveDifferentOnes() {
        fun digest(types: List<ManagerTypeDefinition>, scenes: List<String>) = DigestText.of(ProjectDigest.of(projectName = "game", project = ProjectModel.EMPTY.copy(types = types), sceneCounts = scenes.associateWith { emptyMap() }, sceneDescriptions = emptyMap()))
        assertContains(digest(listOf(game), listOf("level-1", "level-2")), DigestText.SCENE_VALUES_HINT)
        assertFalse(DigestText.SCENE_VALUES_HINT in digest(listOf(game), listOf("level-1")))
        assertFalse(DigestText.SCENE_VALUES_HINT in digest(listOf(ManagerTypeDefinition(name = "Hud")), listOf("level-1", "level-2")))
    }

    @Test
    fun theSharedCustomBlocksAreListedWithWhereTheyAre() {
        val spin = EventDefinition(EventType.CUSTOM_BLOCK, name = "spin", parameters = listOf(PropertyDefinition.Number("turns", 2f)))
        val text = DigestText.of(ProjectDigest.of("game", projectWith(ActorTypeDefinition("Enemy")).with(DefinitionKinds.PROJECT_BLOCKS, spin), emptyMap(), emptyMap()))
        assertContains(text, "Shared custom Blocks, which every Actor type calls as its own (.kubriko/blocks):\n- Custom Block spin taking turns")
    }

    private fun projectWith(vararg types: BlockTypeDefinition) = ProjectModel.EMPTY.copy(types = types.toList())

    private fun <T : Any> ProjectModel.with(kind: DefinitionKind<T>, definition: T) = copy(definitions = definitions.with(kind, listOf(definition)))

    @Test
    fun customEventsAreListedWithTheirFolders() {
        fun digestOf(events: List<CustomEventDefinition>) = DigestText.of(ProjectDigest.of("maze", ProjectModel.EMPTY.copy(definitions = DefinitionSets.EMPTY.with(DefinitionKinds.CUSTOM_EVENTS, events)), emptyMap(), emptyMap()))
        val won = CustomEventDefinition("Won")
        assertContains(digestOf(listOf(CustomEventDefinition("Hit", folder = "combat"), won)), "- Custom Event Won\n- Custom Event combat/Hit\n")
        val many = (1..300).map { CustomEventDefinition("Hit$it", description = "Something hit it, and what it hit is told about it at once.", folder = "combat") }
        assertContains(digestOf(listOf(won) + many), "- Won\n- combat/: Hit1, Hit10, ")
    }
}
