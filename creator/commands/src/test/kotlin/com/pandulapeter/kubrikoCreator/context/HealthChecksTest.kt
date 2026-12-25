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
import com.pandulapeter.kubrikoCreator.actors.ActorTypeFamily
import com.pandulapeter.kubrikoCreator.actors.ActorTypeValue
import com.pandulapeter.kubrikoCreator.actors.AudioFiles
import com.pandulapeter.kubrikoCreator.actors.BlockArgument
import com.pandulapeter.kubrikoCreator.actors.BlockDefinition
import com.pandulapeter.kubrikoCreator.actors.BlockTypeKind
import com.pandulapeter.kubrikoCreator.actors.CarriedActor
import com.pandulapeter.kubrikoCreator.actors.CastMemberDefinition
import com.pandulapeter.kubrikoCreator.actors.Comparison
import com.pandulapeter.kubrikoCreator.actors.ConditionDefinition
import com.pandulapeter.kubrikoCreator.actors.DefinitionKinds
import com.pandulapeter.kubrikoCreator.actors.DefinitionSets
import com.pandulapeter.kubrikoCreator.actors.EventDefinition
import com.pandulapeter.kubrikoCreator.actors.EventType
import com.pandulapeter.kubrikoCreator.actors.Interactor
import com.pandulapeter.kubrikoCreator.actors.KeyChoice
import com.pandulapeter.kubrikoCreator.actors.KotlinParent
import com.pandulapeter.kubrikoCreator.actors.KotlinWord
import com.pandulapeter.kubrikoCreator.actors.ManagerTypeDefinition
import com.pandulapeter.kubrikoCreator.actors.MovingBlock
import com.pandulapeter.kubrikoCreator.actors.MusicValue
import com.pandulapeter.kubrikoCreator.actors.NoteBlock
import com.pandulapeter.kubrikoCreator.actors.NumberValue
import com.pandulapeter.kubrikoCreator.actors.OfferInteraction
import com.pandulapeter.kubrikoCreator.actors.PlaceValue
import com.pandulapeter.kubrikoCreator.actors.ProjectCustomBlocks
import com.pandulapeter.kubrikoCreator.actors.PropertyDefinition
import com.pandulapeter.kubrikoCreator.actors.RoutineBlock
import com.pandulapeter.kubrikoCreator.actors.SceneValue
import com.pandulapeter.kubrikoCreator.actors.ScreenTextDefinition
import com.pandulapeter.kubrikoCreator.actors.SoundValue
import com.pandulapeter.kubrikoCreator.actors.StandIn
import com.pandulapeter.kubrikoCreator.actors.TextValue
import com.pandulapeter.kubrikoCreator.actors.WhichActors
import com.pandulapeter.kubrikoCreator.actors.codegen.SceneMarkerCode
import com.pandulapeter.kubrikoCreator.commands.commandContext
import com.pandulapeter.kubrikoCreator.commands.scenes.writeScene
import kotlinx.coroutines.test.runTest
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals

class HealthChecksTest {
    private val ball = ActorTypeDefinition(
        name = "Ball",
        events = listOf(
            EventDefinition(EventType.COLLISION, otherActorType = "Brick", blocks = listOf(BlockDefinition.Log("Score: {Game.score}"))),
            EventDefinition(EventType.COLLISION, otherActorType = "Ghost"),
            EventDefinition(EventType.TIMER_FINISHED, timer = "speedUp"),
            EventDefinition(EventType.TIMER_FINISHED, timer = "spawn"),
            EventDefinition(EventType.ADDED_TO_SCENE, blocks = listOf(BlockDefinition.StartTimer("spawn"), BlockDefinition.GoToScene("level-2"))),
        ),
    )
    private val enemyBase = ActorTypeDefinition(name = "EnemyBase")
    private val bat = ActorTypeDefinition(name = "Bat", parent = "EnemyBase")
    private val brick = ActorTypeDefinition(name = "Brick")
    private val ghost = ActorTypeDefinition(name = "Ghost")
    private val game = ManagerTypeDefinition(
        name = "Game",
        properties = listOf(PropertyDefinition.Number("score"), PropertyDefinition.Number("lives"), PropertyDefinition.Number("combo")),
        events = listOf(EventDefinition(EventType.EVERY_FRAME, blocks = listOf(BlockDefinition.Kotlin("if (lives < 0) println(\"over\")")))),
    )
    private val types = listOf(ball, enemyBase, bat, brick, ghost, game)
    private val scenes = mapOf(
        "level-1" to mapOf("Ball" to 1, "Brick" to 10, "Bat" to 2),
        "level-2" to mapOf("Ball" to 1),
        "secret" to emptyMap(),
    )

    @Test
    fun whatIsWorthALookIsFoundFromTheModel() = assertEquals(
        listOf(
            HealthFinding(HealthFinding.Kind.UNUSED_ACTOR_TYPE, RelationSubject.Type("Ghost")),
            HealthFinding(HealthFinding.Kind.UNREACHED_SCENE, RelationSubject.Scene("level-1")),
            HealthFinding(HealthFinding.Kind.UNREACHED_SCENE, RelationSubject.Scene("secret")),
            HealthFinding(HealthFinding.Kind.UNREAD_PROPERTY, RelationSubject.Property("Game", "combo")),
            HealthFinding(HealthFinding.Kind.TIMER_NEVER_STARTED, RelationSubject.Type("Ball"), "speedUp", place = RelationPlace.Type("Ball", 2)),
            HealthFinding(HealthFinding.Kind.COLLISION_WITH_ABSENT_TYPE, RelationSubject.Type("Ball"), "Ghost", place = RelationPlace.Type("Ball", 1)),
        ),
        HealthChecks.of(types, ProjectRelations(types, scenes), scenes.keys).sortedBy { it.kind.ordinal },
    )

    @Test
    fun aMemberOfTheCastIsThereOncePlacedOrAddedAndItsTypeWithIt() {
        val villager = ActorTypeDefinition(name = "Villager")
        val crier = ActorTypeDefinition(name = "Crier", events = listOf(EventDefinition(EventType.EVERY_FRAME, blocks = listOf(BlockDefinition.AddActor(ActorTypeValue.Fixed("Baker"))))))
        val cast = listOf("Smith", "Baker", "Miller").map { CastMemberDefinition(it, "Villager") }
        fun findings(members: List<CastMemberDefinition>, placed: Map<String, Int>) =
            listOf(villager, crier).let { types -> HealthChecks.of(types, ProjectRelations(types, mapOf("main" to placed + ("Crier" to 1)), cast = members), listOf("main")) }
                .filter { it.kind == HealthFinding.Kind.CAST_MEMBER_NEVER_THERE || it.kind == HealthFinding.Kind.UNUSED_ACTOR_TYPE }
        assertEquals(listOf(HealthFinding(HealthFinding.Kind.CAST_MEMBER_NEVER_THERE, RelationSubject.CastMember("Miller"))), findings(cast, mapOf("Smith" to 1)))
        assertEquals(
            listOf(HealthFinding(HealthFinding.Kind.UNUSED_ACTOR_TYPE, RelationSubject.Type("Villager")), HealthFinding(HealthFinding.Kind.CAST_MEMBER_NEVER_THERE, RelationSubject.CastMember("Smith"))),
            findings(cast.take(1), emptyMap()),
        )
    }

    @Test
    fun reactingToAndCountingAnActorTypeThatIsNeverThereIsReported() {
        val referee = ManagerTypeDefinition(
            name = "Referee",
            events = listOf(
                EventDefinition(EventType.ACTOR_REMOVED, otherActorType = "Ghost"),
                EventDefinition(EventType.ACTOR_ADDED, otherActorType = "Brick"),
                EventDefinition(
                    EventType.EVERY_FRAME,
                    blocks = listOf(
                        BlockDefinition.If(ConditionDefinition.ActorCount("Ghost")),
                        BlockDefinition.If(ConditionDefinition.ActorCount("Ghost", Comparison.GREATER)),
                        BlockDefinition.If(ConditionDefinition.ActorCount("Brick")),
                    ),
                ),
            ),
        )
        val ghostHunter = ActorTypeDefinition(
            name = "GhostHunter",
            events = listOf(
                EventDefinition(EventType.EVERY_FRAME, blocks = listOf(BlockDefinition.If(ConditionDefinition.Distance(ActorTypeValue.Fixed("Ghost"))), BlockDefinition.End)),
                EventDefinition(
                    EventType.COLLISION,
                    otherActorType = "Ghost",
                    blocks = listOf(BlockDefinition.If(ConditionDefinition.InState("haunting", actorType = "Ghost")), BlockDefinition.End, BlockDefinition.SetVelocity(x = NumberValue.TimeInState("Ghost"))),
                ),
            ),
        )
        val withReferee = types + referee + ghostHunter
        assertEquals(
            listOf(
                HealthFinding(HealthFinding.Kind.REACTION_TO_ABSENT_TYPE, RelationSubject.Type("Referee"), "Ghost", place = RelationPlace.Type("Referee", 0)),
                HealthFinding(HealthFinding.Kind.COUNT_OF_ABSENT_TYPE, RelationSubject.Type("Referee"), "Ghost", place = RelationPlace.Type("Referee", 2, 0)),
            ),
            HealthChecks.of(withReferee, ProjectRelations(withReferee, scenes), scenes.keys).filter { it.subject == RelationSubject.Type("Referee") }.sortedBy { it.kind.ordinal },
        )
        assertEquals(
            listOf(HealthFinding(HealthFinding.Kind.DISTANCE_TO_ABSENT_TYPE, RelationSubject.Type("GhostHunter"), "Ghost", place = RelationPlace.Type("GhostHunter", 0, 0))),
            HealthChecks.of(withReferee, ProjectRelations(withReferee, scenes), scenes.keys).filter { it.kind == HealthFinding.Kind.DISTANCE_TO_ABSENT_TYPE },
        )
        assertEquals(
            listOf(HealthFinding(HealthFinding.Kind.STATE_OF_ABSENT_TYPE, RelationSubject.Type("GhostHunter"), "Ghost", place = RelationPlace.Type("GhostHunter", 1, 0))),
            HealthChecks.of(withReferee, ProjectRelations(withReferee, scenes), scenes.keys).filter { it.kind == HealthFinding.Kind.STATE_OF_ABSENT_TYPE },
        )
        assertEquals(
            listOf(HealthFinding(HealthFinding.Kind.TIME_IN_STATE_OF_ABSENT_TYPE, RelationSubject.Type("GhostHunter"), "Ghost", place = RelationPlace.Type("GhostHunter", 1, 2))),
            HealthChecks.of(withReferee, ProjectRelations(withReferee, scenes), scenes.keys).filter { it.kind == HealthFinding.Kind.TIME_IN_STATE_OF_ABSENT_TYPE },
        )
    }

    @Test
    fun aTextShownWhileAConditionWithNoPropertyChosenNeverShows() {
        val hud = ManagerTypeDefinition(
            name = "Hud",
            properties = listOf(PropertyDefinition.Toggle("isOver")),
            texts = listOf(
                ScreenTextDefinition("Over", shownWhen = ConditionDefinition.Toggle("isOver")),
                ScreenTextDefinition("Never", shownWhen = ConditionDefinition.Toggle()),
                ScreenTextDefinition("Always"),
            ),
        )
        val types = listOf(hud)
        assertEquals(
            listOf(HealthFinding(HealthFinding.Kind.TEXT_NEVER_SHOWN, RelationSubject.Type("Hud"), "2", place = RelationPlace.Text("Hud", 1, isCondition = true))),
            HealthChecks.of(types, ProjectRelations(types, emptyMap()), emptyList()).filter { it.kind == HealthFinding.Kind.TEXT_NEVER_SHOWN },
        )
    }

    @Test
    fun interactionEventsThatNeverRunAreReported() {
        val offering = EventDefinition(EventType.OFFER_INTERACTION, blocks = listOf(OfferInteraction()))
        val opened = EventDefinition(EventType.INTERACTED_WITH)
        val door = ActorTypeDefinition(name = "Door", events = listOf(offering, opened))
        val gate = ActorTypeDefinition(name = "Gate", parent = "Door", events = listOf(EventDefinition(EventType.IN_REACH)))
        val sign = ActorTypeDefinition(name = "Sign", events = listOf(EventDefinition(EventType.OFFER_INTERACTION), opened))
        val player = ActorTypeDefinition(name = "Player", interacts = Interactor())
        fun findingsOf(types: List<ActorTypeDefinition>) = InteractionChecks.of(types, ActorTypeFamily(types))
        assertEquals(
            listOf("Door", "Gate", "Sign").map { HealthFinding(HealthFinding.Kind.INTERACTION_WITHOUT_INTERACTOR, RelationSubject.Type(it)) },
            findingsOf(listOf(door, gate, sign)),
        )
        assertEquals(listOf(HealthFinding(HealthFinding.Kind.INTERACTION_NEVER_OFFERED, RelationSubject.Type("Sign"))), findingsOf(listOf(player, door, gate, sign)))
        val chest = ActorTypeDefinition(name = "Chest", events = listOf(opened))
        val goldenChest = ActorTypeDefinition(name = "GoldenChest", parent = "Chest", events = listOf(offering))
        assertEquals(emptyList(), findingsOf(listOf(player, chest, goldenChest)), "A child's offer reaches its parent's Events.")
    }

    @Test
    fun everyNoteIsUnfinishedWhereItIs() {
        val hud = ManagerTypeDefinition(name = "Hud", events = listOf(EventDefinition(EventType.GAME_STARTED, blocks = listOf(BlockDefinition.RestartScene, NoteBlock("Greet the player\nby name"), NoteBlock(" ")))))
        val findings = HealthChecks.of(listOf(hud), ProjectRelations(listOf(hud), emptyMap()), sceneNames = emptyList())
        assertEquals(
            listOf(
                HealthFinding(HealthFinding.Kind.NOTE_LEFT, RelationSubject.Type("Hud"), "Hud#0.1", "Greet the player by name", RelationPlace.Type("Hud", 0, 1)),
                HealthFinding(HealthFinding.Kind.NOTE_LEFT, RelationSubject.Type("Hud"), "Hud#0.2", null, RelationPlace.Type("Hud", 0, 2)),
            ),
            findings,
        )
        assertEquals("Hud#0.1: unfinished, as its note Block says: \"Greet the player by name\"; put the Blocks doing it in its place.", findings.first().toString())
    }

    @Test
    fun whatNamesSomethingThatNoLongerExistsIsReportedWhereItIs() {
        val door = ActorTypeDefinition(
            name = "Door",
            parent = "Gone",
            properties = listOf(PropertyDefinition.Number("hp")),
            events = listOf(
                EventDefinition(EventType.COLLISION, otherActorType = "Ghost"),
                EventDefinition(
                    EventType.EVERY_FRAME,
                    blocks = listOf(
                        BlockDefinition.AddActor(ActorTypeValue.Fixed("Brick")),
                        BlockDefinition.GoToScene("cave"),
                        BlockDefinition.SetNumber("gold", manager = "Game"),
                        BlockDefinition.Log("{hp} {mana}"),
                        BlockDefinition.GoToScene("main"),
                        BlockDefinition.Kotlin("Brick()"),
                    ),
                ),
            ),
        )
        val placed = mapOf("main" to mapOf("Door" to 1, "HandWritten" to 2))
        val missing = HealthChecks.of(listOf(door, game), ProjectRelations(listOf(door, game), placed), placed.keys).filter { it.kind == HealthFinding.Kind.REFERENCE_MISSING }
        assertEquals(
            listOf(
                HealthFinding(HealthFinding.Kind.REFERENCE_MISSING, RelationSubject.Type("Door"), "Door", usage = "Gone", place = RelationPlace.Type("Door")),
                HealthFinding(HealthFinding.Kind.REFERENCE_MISSING, RelationSubject.Type("Door"), "Door#0", usage = "Ghost", place = RelationPlace.Type("Door", 0)),
                HealthFinding(HealthFinding.Kind.REFERENCE_MISSING, RelationSubject.Type("Door"), "Door#1.0", usage = "Brick", place = RelationPlace.Type("Door", 1, 0)),
                HealthFinding(HealthFinding.Kind.REFERENCE_MISSING, RelationSubject.Type("Door"), "Door#1.1", usage = "Scene cave", place = RelationPlace.Type("Door", 1, 1)),
                HealthFinding(HealthFinding.Kind.REFERENCE_MISSING, RelationSubject.Type("Door"), "Door#1.2", usage = "Game.gold", place = RelationPlace.Type("Door", 1, 2)),
                HealthFinding(HealthFinding.Kind.REFERENCE_MISSING, RelationSubject.Type("Door"), "Door#1.3", usage = "Door.mana", place = RelationPlace.Type("Door", 1, 3)),
            ),
            missing,
        )
    }

    @Test
    fun anEventOrBlockNamingAStateItsFamilyLineOrTheTypeItChecksLacksIsReported() {
        val animal = ActorTypeDefinition("Animal", states = listOf("idle"))
        val dog = ActorTypeDefinition(
            name = "Dog",
            parent = "Animal",
            events = listOf(
                EventDefinition(EventType.EVERY_FRAME, state = "idle", blocks = listOf(BlockDefinition.SwitchState("gone"), BlockDefinition.SwitchState(), BlockDefinition.If(ConditionDefinition.InState("idle")), BlockDefinition.End)),
                EventDefinition(EventType.STATE_STARTED, state = "chasing"),
            ),
        )
        val hunter = ActorTypeDefinition(
            name = "Hunter",
            states = listOf("gone"),
            events = listOf(
                EventDefinition(
                    EventType.EVERY_FRAME,
                    blocks = listOf(
                        BlockDefinition.WithActors("Dog"),
                        BlockDefinition.If(ConditionDefinition.Combined(listOf(ConditionDefinition.InState("gone", actorType = "Dog"), ConditionDefinition.InState("lost")))),
                        BlockDefinition.End,
                        BlockDefinition.If(ConditionDefinition.InState("idle", actorType = "Dog")),
                        BlockDefinition.End,
                        BlockDefinition.If(ConditionDefinition.InState("", actorType = "Dog")),
                        BlockDefinition.End,
                        BlockDefinition.End,
                    ),
                ),
            ),
        )
        val types = listOf(animal, dog, hunter)
        assertEquals(
            listOf(
                HealthFinding(HealthFinding.Kind.REFERENCE_MISSING, RelationSubject.Type("Dog"), "Dog#0.0", usage = "gone", place = RelationPlace.Type("Dog", 0, 0)),
                HealthFinding(HealthFinding.Kind.REFERENCE_MISSING, RelationSubject.Type("Dog"), "Dog#1", usage = "chasing", place = RelationPlace.Type("Dog", 1)),
                HealthFinding(HealthFinding.Kind.REFERENCE_MISSING, RelationSubject.Type("Hunter"), "Hunter#0.1", usage = "lost", place = RelationPlace.Type("Hunter", 0, 1)),
                HealthFinding(HealthFinding.Kind.REFERENCE_MISSING, RelationSubject.Type("Hunter"), "Hunter#0.1", usage = "Dog.gone", place = RelationPlace.Type("Hunter", 0, 1)),
            ),
            HealthChecks.of(types, ProjectRelations(types, emptyMap()), emptySet()).filter { it.kind == HealthFinding.Kind.REFERENCE_MISSING },
        )
    }

    @Test
    fun aCarriedActorOfAStateOrTypeThatIsGoneIsReportedOnceWhateverReachesIt() {
        val animal = ActorTypeDefinition(
            "Animal",
            states = listOf("idle", "fleeing"),
            carriedActors = listOf(CarriedActor("hiding", "scarer", "Animal"), CarriedActor("fleeing", "scarer", "Ghost")),
            events = listOf(EventDefinition(EventType.EVERY_FRAME, state = "fleeing", blocks = listOf(BlockDefinition.RemoveOther))),
        )
        val types = listOf(animal)
        assertEquals(
            listOf("hiding", "Ghost"),
            HealthChecks.of(types, ProjectRelations(types, emptyMap()), emptySet()).filter { it.kind == HealthFinding.Kind.REFERENCE_MISSING }.map { it.usage }.sortedBy { it != "hiding" },
        )
    }

    @Test
    fun actorsStartingInACarryingStateAreReportedForEveryTypeStartingThere() {
        val animal = ActorTypeDefinition("Animal", states = listOf("fleeing", "idle"), carriedActors = listOf(CarriedActor("fleeing", "scarer", "Animal")))
        val dog = ActorTypeDefinition("Dog", parent = "Animal")
        val types = listOf(animal, dog)
        assertEquals(
            listOf(
                HealthFinding(HealthFinding.Kind.CARRIED_BY_FIRST_STATE, RelationSubject.Type("Animal"), "fleeing"),
                HealthFinding(HealthFinding.Kind.CARRIED_BY_FIRST_STATE, RelationSubject.Type("Dog"), "fleeing"),
            ),
            HealthChecks.of(types, ProjectRelations(types, emptyMap()), emptySet()).filter { it.kind == HealthFinding.Kind.CARRIED_BY_FIRST_STATE },
        )
        assertEquals(
            "Dog: its Actors start in fleeing, which carries an Actor, so they start carrying nothing and its Events don't run until a switchState Block hands it one; put another state first.",
            HealthFinding(HealthFinding.Kind.CARRIED_BY_FIRST_STATE, RelationSubject.Type("Dog"), "fleeing").toString(),
        )
    }

    @Test
    fun statesSwitchingToEachOtherAsTheyStartAreReported() {
        fun started(state: String, next: String) = EventDefinition(EventType.STATE_STARTED, state = state, blocks = listOf(BlockDefinition.SwitchState(next)))
        val types = listOf(ActorTypeDefinition("Dog", states = listOf("idle", "chase"), events = listOf(started("idle", "chase"), started("chase", "idle"))))
        val finding = HealthChecks.of(types, ProjectRelations(types, emptyMap()), emptySet()).single { it.kind == HealthFinding.Kind.STATES_SWITCH_ENDLESSLY }
        assertEquals(
            "Dog: its states switch to each other as they start, which never ends (idle → chase → idle); put a switchState Block of theirs in an if, or in another Event.",
            finding.toString(),
        )
    }

    @Test
    fun aPlayBlockWhoseAudioFileIsGoneIsReportedOnlyWhenTheFilesAreKnown() {
        val radio = ActorTypeDefinition(
            name = "Radio",
            events = listOf(EventDefinition(EventType.EVERY_FRAME, blocks = listOf(BlockDefinition.PlaySound(SoundValue.Fixed("files/hit.wav")), BlockDefinition.PlaySound(SoundValue.Fixed("files/gone.wav")), BlockDefinition.PlayMusic(MusicValue.Fixed("files/theme.mp3"))))),
        )
        val placed = mapOf("main" to mapOf("Radio" to 1))
        val relations = ProjectRelations(listOf(radio), placed)
        assertEquals(
            listOf(
                HealthFinding(HealthFinding.Kind.REFERENCE_MISSING, RelationSubject.Type("Radio"), "Radio#0.1", usage = "files/gone.wav", place = RelationPlace.Type("Radio", 0, 1)),
                HealthFinding(HealthFinding.Kind.REFERENCE_MISSING, RelationSubject.Type("Radio"), "Radio#0.2", usage = "files/theme.mp3", place = RelationPlace.Type("Radio", 0, 2)),
            ),
            HealthChecks.of(listOf(radio), relations, placed.keys, AudioFiles(sounds = listOf("files/hit.wav"))),
        )
        assertEquals(emptyList(), HealthChecks.of(listOf(radio), relations, placed.keys))
    }

    @Test
    fun aGameWithOneSceneDoesntReportItAsUnreached() =
        assertEquals(emptyList(), HealthChecks.of(listOf(brick), ProjectRelations(listOf(brick), mapOf("main" to mapOf("Brick" to 1))), listOf("main")))

    @Test
    fun knowingTheFirstSceneEveryOtherSceneNothingGoesToIsReported() {
        val unreached = { firstScene: String?, sceneNames: List<String> ->
            HealthChecks.of(types, ProjectRelations(types, scenes), sceneNames, firstScene = firstScene).filter { it.kind == HealthFinding.Kind.UNREACHED_SCENE || it.kind == HealthFinding.Kind.FIRST_SCENE_MISSING }
        }
        assertEquals(listOf(HealthFinding(HealthFinding.Kind.UNREACHED_SCENE, RelationSubject.Scene("secret"), "level-1")), unreached("level-1", scenes.keys.toList()))
        assertEquals(emptyList(), unreached("main", listOf("main")), "A game of one Scene, which it starts with")
        assertEquals(listOf(HealthFinding(HealthFinding.Kind.FIRST_SCENE_MISSING, RelationSubject.Scene("main"))), unreached("main", listOf("level-1")), "A game of one Scene, which it doesn't start with")
        assertEquals(
            listOf(
                HealthFinding(HealthFinding.Kind.FIRST_SCENE_MISSING, RelationSubject.Scene("main")),
                HealthFinding(HealthFinding.Kind.UNREACHED_SCENE, RelationSubject.Scene("level-1")),
                HealthFinding(HealthFinding.Kind.UNREACHED_SCENE, RelationSubject.Scene("secret")),
            ),
            unreached("main", scenes.keys.toList()),
            "With the first Scene missing, any other may be the one to start with",
        )
    }

    @Test
    fun twoEventsGivingTheSameFindingGiveItOnce() = runTest {
        val twice = ActorTypeDefinition(name = "Clock", events = List(2) { EventDefinition(EventType.TIMER_FINISHED, timer = "spawn") })
        assertEquals(
            listOf(HealthFinding(HealthFinding.Kind.TIMER_NEVER_STARTED, RelationSubject.Type("Clock"), "spawn", place = RelationPlace.Type("Clock", 0))),
            commandContext(twice).healthFindings().filter { it.kind == HealthFinding.Kind.TIMER_NEVER_STARTED },
        )
    }

    @Test
    fun theFirstSceneIsReadFromTheProjectsSettings() = runTest {
        val context = commandContext(brick)
        context.writeScene("main", emptyList())
        context.writeScene("bonus", emptyList())
        val sceneKinds = setOf(HealthFinding.Kind.UNREACHED_SCENE, HealthFinding.Kind.FIRST_SCENE_MISSING)
        assertEquals(listOf(null, null), context.healthFindings().filter { it.kind in sceneKinds }.map { it.detail }, "A build that doesn't read the settings")
        File(context.project.rootDirectory, "build.gradle.kts").writeText("val gameFirstScene = providers.gradleProperty(\"game.firstScene\")\n")
        assertEquals(
            listOf(HealthFinding(HealthFinding.Kind.UNREACHED_SCENE, RelationSubject.Scene("bonus"), "main")),
            context.healthFindings().filter { it.kind in sceneKinds },
            "game.firstScene is missing, so the game starts with the default",
        )
        File(context.project.rootDirectory, "gradle.properties").writeText("game.firstScene=intro\r\n")
        assertEquals(
            listOf(
                HealthFinding(HealthFinding.Kind.FIRST_SCENE_MISSING, RelationSubject.Scene("intro")),
                HealthFinding(HealthFinding.Kind.UNREACHED_SCENE, RelationSubject.Scene("bonus")),
                HealthFinding(HealthFinding.Kind.UNREACHED_SCENE, RelationSubject.Scene("main")),
            ),
            context.healthFindings().filter { it.kind in sceneKinds },
        )
        assertEquals(
            "Scene intro: the game starts with it, but it doesn't exist; create it, or choose another with set_project_settings' firstScene.",
            HealthFinding(HealthFinding.Kind.FIRST_SCENE_MISSING, RelationSubject.Scene("intro")).toString(),
        )
    }

    @Test
    fun aRedeclaredPropertyIsReadWhereverItsFamilyReadsIt() {
        val health = PropertyDefinition.Number("health")
        val logsHealth = listOf(EventDefinition(EventType.EVERY_FRAME, blocks = listOf(BlockDefinition.Log("{health}"))))
        val parent = ActorTypeDefinition(name = "Parent", properties = listOf(health))
        val child = ActorTypeDefinition(name = "Child", parent = "Parent", properties = listOf(health.copy(initialValue = 3f)))
        val placed = mapOf("main" to mapOf("Parent" to 1, "Child" to 1))
        listOf(listOf(parent.copy(events = logsHealth), child), listOf(parent, child.copy(events = logsHealth))).forEach { types ->
            assertEquals(emptyList(), HealthChecks.of(types, ProjectRelations(types, placed), placed.keys))
        }
    }

    @Test
    fun aKotlinBlockReturningOrUsingARemovedLocalIsReported() {
        val kotlin = { code: String -> BlockDefinition.Kotlin(code) }
        val paddle = ActorTypeDefinition(
            name = "Paddle",
            events = listOf(
                EventDefinition(EventType.EVERY_FRAME, blocks = listOf(BlockDefinition.Stop(), kotlin("if (velocity.x > 0f.sceneUnit) return"))),
                EventDefinition(EventType.EDGE_TOUCHED, blocks = listOf(kotlin("body.position = box.min"), kotlin("Logger.log(\"box\") // box"))),
                EventDefinition(EventType.KEY_PRESSED, key = KeyChoice.SPACE, blocks = listOf(kotlin("println(key)"), kotlin("val key = 1\nprintln(key)"))),
                EventDefinition(EventType.TIMER_FINISHED, timer = "spawn", blocks = listOf(kotlin("listOf(1).forEach { return@forEach }"), kotlin("fun skip(): Int { return 1 }\nprintln(skip())"))),
                EventDefinition(EventType.ADDED_TO_SCENE, blocks = listOf(kotlin("return"))),
            ),
        )
        val types = listOf(paddle)
        val placed = mapOf("main" to mapOf("Paddle" to 1))
        assertEquals(
            listOf(
                HealthFinding(HealthFinding.Kind.KOTLIN_BLOCK_SCOPE_CHANGED, RelationSubject.Type("Paddle"), "Paddle#0.1", "return", RelationPlace.Type("Paddle", 0, 1)),
                HealthFinding(HealthFinding.Kind.KOTLIN_BLOCK_SCOPE_CHANGED, RelationSubject.Type("Paddle"), "Paddle#1.0", "box", RelationPlace.Type("Paddle", 1, 0)),
                HealthFinding(HealthFinding.Kind.KOTLIN_BLOCK_SCOPE_CHANGED, RelationSubject.Type("Paddle"), "Paddle#2.0", "key", RelationPlace.Type("Paddle", 2, 0)),
            ),
            HealthChecks.of(types, ProjectRelations(types, placed), placed.keys).filter { it.kind == HealthFinding.Kind.KOTLIN_BLOCK_SCOPE_CHANGED },
        )
    }

    @Test
    fun aFamilysKotlinBlocksAlwaysRanInFunctionsOfTheirOwn() {
        val parent = ActorTypeDefinition(name = "Parent", events = listOf(EventDefinition(EventType.EVERY_FRAME, blocks = listOf(BlockDefinition.Kotlin("return")))))
        val child = ActorTypeDefinition(name = "Child", parent = "Parent")
        assertEquals(emptyList(), KotlinBlockScopeChecks.of(listOf(parent, child)))
    }

    @Test
    fun aCallOfAHandWrittenFunctionIsMissingOnlyOnceTheFunctionIs() {
        val actor = ActorTypeDefinition("Actor", events = listOf(EventDefinition(EventType.EVERY_FRAME, blocks = listOf(BlockDefinition.CallBlock("game.act")))))
        fun missing(words: List<KotlinWord>) = HealthChecks.of(listOf(actor), ProjectRelations(listOf(actor), emptyMap(), words = words), emptySet())
            .filter { it.kind == HealthFinding.Kind.REFERENCE_MISSING }.map { it.usage }
        assertEquals(listOf("Kotlin function game.act"), missing(emptyList()))
        val act = KotlinWord("game.act", receiver = null, path = "Words.kt", parameters = emptyList(), sentence = "Act")
        assertEquals(emptyList(), missing(listOf(act)))
        assertEquals(emptyList(), missing(listOf(act.copy(receiver = "Actor"))))
        assertEquals(listOf("Kotlin function game.act"), missing(listOf(act.copy(receiver = "Enemy"))))
    }

    @Test
    fun anEventOfAHandWrittenParentIsMissingOnceTheTypeHasAnotherParent() {
        val hit = KotlinWord("game.Walker.onHit", receiver = null, path = "Words.kt", parameters = emptyList(), sentence = "When hit", owner = "game.Walker", parents = setOf("game.Walker"), isEvent = true)
        fun missing(parent: String?): List<String?> {
            val actor = ActorTypeDefinition("Actor", parent = parent, events = listOf(EventDefinition(EventType.CUSTOM_EVENT, customEvent = "game.Walker.onHit")))
            val relations = ProjectRelations(listOf(actor), emptyMap(), words = listOf(hit), kotlinParents = listOf(KotlinParent("game.Walker", "Words.kt")))
            return HealthChecks.of(listOf(actor), relations, emptySet()).filter { it.kind == HealthFinding.Kind.REFERENCE_MISSING }.map { it.usage }
        }
        assertEquals(emptyList(), missing("game.Walker"))
        assertEquals(listOf<String?>("custom Event game.Walker.onHit"), missing(null))
    }

    @Test
    fun theHandWrittenParentOfAManagerTypeIsMissingUnlessItIsAManager() {
        val score = ManagerTypeDefinition("Score", parent = "game.Record")
        fun missing(kind: BlockTypeKind): List<String?> {
            val relations = ProjectRelations(listOf(score), emptyMap(), kotlinParents = listOf(KotlinParent("game.Record", "Record.kt", kind = kind)))
            return HealthChecks.of(listOf(score), relations, emptySet()).filter { it.kind == HealthFinding.Kind.REFERENCE_MISSING }.map { it.usage }
        }
        assertEquals(emptyList(), missing(BlockTypeKind.MANAGER))
        assertEquals(listOf<String?>("game.Record"), missing(BlockTypeKind.ACTOR))
    }

    @Test
    fun theAiReadsFindingsAsSentences() = assertEquals(
        "Ball: the timerFinished Event of speedUp never fires, since no startTimer Block of its family starts it.",
        HealthFinding(HealthFinding.Kind.TIMER_NEVER_STARTED, RelationSubject.Type("Ball"), "speedUp").toString(),
    )

    @Test
    fun aScenesMusicThatIsGoneIsReportedOnlyWhenTheFilesAreKnown() {
        val music = mapOf("main" to "files/theme.mp3", "boss" to "files/boss.mp3")
        assertEquals(
            listOf(HealthFinding(HealthFinding.Kind.REFERENCE_MISSING, RelationSubject.Scene("boss"), "Scene boss", usage = "files/boss.mp3", place = RelationPlace.Scene("boss"))),
            MissingReferenceChecks.of(emptyList(), ProjectRelations(emptyList(), emptyMap()), music.keys, AudioFiles(music = listOf("files/theme.mp3")), music),
        )
        assertEquals(emptyList(), MissingReferenceChecks.of(emptyList(), ProjectRelations(emptyList(), emptyMap()), music.keys, null, music))
    }

    @Test
    fun aPageABeatNamesThatIsGoneIsReportedOnlyWhenThePagesAreKnown() {
        val story = ManagerTypeDefinition("Story", events = listOf(EventDefinition(EventType.BEAT, name = "Opening", page = "start"), EventDefinition(EventType.BEAT, name = "Closing", page = "end")))
        fun missing(pages: List<String>?) = MissingReferenceChecks.of(listOf(story), ProjectRelations(listOf(story), emptyMap()), emptyList(), pageNames = pages).map { it.place to it.usage }
        assertEquals(listOf<Pair<RelationPlace?, String?>>(RelationPlace.Type("Story", 1) to "screenplay/end.md"), missing(listOf("start")))
        assertEquals(emptyList(), missing(null))
    }

    @Test
    fun aSoundOrMusicAPropertyStartsAsOrAScenesSavesThatIsGoneIsReported() {
        val enemy = ActorTypeDefinition(name = "Enemy", properties = listOf(PropertyDefinition.Sound("cry", "files/sounds/gone.wav"), PropertyDefinition.Music("tune", "files/music/theme.mp3")))
        val saved = mapOf("level" to SavedAudio(sounds = setOf("files/sounds/gone.wav"), music = setOf("files/music/theme.mp3")))
        assertEquals(
            listOf(
                HealthFinding(HealthFinding.Kind.REFERENCE_MISSING, RelationSubject.Type("Enemy"), "Enemy", usage = "files/sounds/gone.wav", place = RelationPlace.Type("Enemy")),
                HealthFinding(HealthFinding.Kind.REFERENCE_MISSING, RelationSubject.Scene("level"), "Scene level", usage = "files/sounds/gone.wav", place = RelationPlace.Scene("level")),
            ),
            MissingReferenceChecks.of(listOf(enemy), ProjectRelations(listOf(enemy), emptyMap()), listOf("level"), AudioFiles(music = listOf("files/music/theme.mp3")), sceneSavedAudio = saved),
        )
    }

    @Test
    fun aScenesSavedSoundIsLookedForAmongTheSoundsAndNothingElse() {
        val saved = mapOf("level" to SavedAudio(sounds = setOf("files/music/theme.mp3", "files/sounds/old.flac")))
        assertEquals(
            listOf(
                HealthFinding(HealthFinding.Kind.REFERENCE_MISSING, RelationSubject.Scene("level"), "Scene level", usage = "files/music/theme.mp3", place = RelationPlace.Scene("level")),
                HealthFinding(HealthFinding.Kind.REFERENCE_MISSING, RelationSubject.Scene("level"), "Scene level", usage = "files/sounds/old.flac", place = RelationPlace.Scene("level")),
            ),
            MissingReferenceChecks.of(emptyList(), ProjectRelations(emptyList(), emptyMap()), listOf("level"), AudioFiles(music = listOf("files/music/theme.mp3")), sceneSavedAudio = saved),
        )
    }

    @Test
    fun aSceneOrAnActorTypeOnlyACustomBlockIsGivenIsNotReportedUnused() {
        val travel = EventDefinition(
            EventType.CUSTOM_BLOCK,
            name = "travel",
            parameters = listOf(PropertyDefinition.Scene("to"), PropertyDefinition.ActorType("spawned")),
            blocks = listOf(BlockDefinition.AddActor(ActorTypeValue.Property("spawned")), BlockDefinition.GoToScene(SceneValue.Property("to"))),
        )
        val caller = EventDefinition(
            EventType.GAME_STARTED,
            blocks = listOf(BlockDefinition.CallBlock("travel", arguments = listOf(BlockArgument.Scene("to", SceneValue.Fixed("secret")), BlockArgument.ActorType("spawned", ActorTypeValue.Fixed("Ghost"))))),
        )
        val guide = ManagerTypeDefinition("Guide", events = listOf(travel, caller))
        val ghost = ActorTypeDefinition("Ghost")
        val findings = HealthChecks.of(listOf(guide, ghost), ProjectRelations(listOf(guide, ghost), mapOf("main" to emptyMap(), "secret" to emptyMap())), listOf("main", "secret"), firstScene = "main")
        assertEquals(emptyList(), findings.filter { it.kind == HealthFinding.Kind.UNREACHED_SCENE || it.kind == HealthFinding.Kind.UNUSED_ACTOR_TYPE })
    }

    @Test
    fun anActorTypeOnlyACustomEventIsGivenIsNotReportedUnused() {
        val send = BlockDefinition.SendEvent("Spawn", arguments = listOf(BlockArgument.ActorType("spawned", ActorTypeValue.Fixed("Ghost"))))
        val types = listOf(ManagerTypeDefinition("Guide", events = listOf(EventDefinition(EventType.GAME_STARTED, blocks = listOf(send)))), ActorTypeDefinition("Ghost"))
        val findings = HealthChecks.of(types, ProjectRelations(types, mapOf("main" to emptyMap())), listOf("main"))
        assertEquals(emptyList(), findings.filter { it.kind == HealthFinding.Kind.UNUSED_ACTOR_TYPE })
    }

    @Test
    fun readingAnInheritedPropertyOfTheOtherActorDoesntAddItsType() {
        val enemy = ActorTypeDefinition("Enemy", properties = listOf(PropertyDefinition.Number("hp")))
        val boss = ActorTypeDefinition("Boss", parent = "Enemy")
        val hit = EventDefinition(EventType.COLLISION, otherActorType = "Boss", blocks = listOf(BlockDefinition.JumpTo(NumberValue.Property("hp", "Boss"))))
        val types = listOf(ActorTypeDefinition("Ball", events = listOf(hit)), enemy, boss)
        val findings = HealthChecks.of(types, ProjectRelations(types, mapOf("main" to mapOf("Ball" to 1, "Enemy" to 1))), listOf("main"))
        assertEquals(listOf(HealthFinding.Kind.UNUSED_ACTOR_TYPE, HealthFinding.Kind.COLLISION_WITH_ABSENT_TYPE), findings.map { it.kind })
    }

    @Test
    fun aMarkerNameNoSceneGivesAMarkerIsReportedWhereABlockGoesToIt() {
        val walks = listOf(MovingBlock.WalkTo(PlaceValue.Marker(TextValue.Fixed("exit"))), MovingBlock.WalkTo(PlaceValue.Marker(TextValue.Fixed("door"))), MovingBlock.WalkTo(PlaceValue.Marker()))
        val types = listOf(ActorTypeDefinition("Hunter", states = listOf("idle"), events = listOf(EventDefinition(EventType.STATE_ROUTINE, state = "idle", blocks = walks))))
        val sceneCounts = mapOf("main" to mapOf("Hunter" to 1, SceneMarkerCode.NAME to 1))
        val relations = ProjectRelations(types, sceneCounts)
        assertEquals(emptyList(), relations.all.filter { (it.subject as? RelationSubject.Type)?.name == SceneMarkerCode.NAME }, "A Marker is no Actor type.")
        val findings = HealthChecks.of(types, relations, sceneCounts.keys, actorNames = mapOf(SceneMarkerCode.NAME to setOf("exit"), "Hunter" to setOf("door")))
        val expected = HealthFinding(HealthFinding.Kind.MARKER_NAME_UNUSED, RelationSubject.Type("Hunter"), "Hunter#0.1", "door", RelationPlace.Type("Hunter", 0, 1))
        assertEquals(listOf(expected), findings.filter { it.kind == HealthFinding.Kind.MARKER_NAME_UNUSED })
    }

    @Test
    fun aNameNoActorOfTheTypeHasIsReportedWhereABlockLooksForIt() {
        fun with(type: String, name: String) = listOf(BlockDefinition.WithActors(type, WhichActors.NAMED, TextValue.Fixed(name)), BlockDefinition.End)
        val blocks = with("EnemyBase", "Dracula") + with("Brick", "Dracula") + with("EnemyBase", "") + with("", "Dracula") + BlockDefinition.WithActors("Brick", WhichActors.EVERY, TextValue.Fixed("Nobody"))
        val types = listOf(enemyBase, bat, brick, ActorTypeDefinition("Hunter", events = listOf(EventDefinition(EventType.EVERY_FRAME, blocks = blocks))))
        val findings = HealthChecks.of(types, ProjectRelations(types, scenes), scenes.keys, actorNames = mapOf("Bat" to setOf("Dracula")))
        val expected = HealthFinding(HealthFinding.Kind.ACTOR_NAME_UNUSED, RelationSubject.Type("Hunter"), "Hunter#0.2", "Dracula", RelationPlace.Type("Hunter", 0, 2))
        assertEquals(listOf(expected), findings.filter { it.kind == HealthFinding.Kind.ACTOR_NAME_UNUSED })
        val naming = types + ActorTypeDefinition("Namer", events = listOf(EventDefinition(EventType.ADDED_TO_SCENE, blocks = listOf(BlockDefinition.Kotlin("actorName = \"Dracula\"")))))
        assertEquals(emptyList(), HealthChecks.of(naming, ProjectRelations(naming, scenes), scenes.keys).filter { it.kind == HealthFinding.Kind.ACTOR_NAME_UNUSED })
    }

    @Test
    fun anActorTypeAPropertyOnlyStartsAsIsStillReportedUnused() {
        val hunter = ActorTypeDefinition("Hunter", properties = listOf(PropertyDefinition.ActorType("target", "Ghost")))
        val ghost = ActorTypeDefinition("Ghost")
        val types = listOf(hunter, ghost)
        val findings = HealthChecks.of(types, ProjectRelations(types, mapOf("main" to mapOf("Hunter" to 1))), listOf("main"))
        assertEquals(listOf(HealthFinding(HealthFinding.Kind.UNUSED_ACTOR_TYPE, RelationSubject.Type("Ghost"))), findings.filter { it.kind == HealthFinding.Kind.UNUSED_ACTOR_TYPE })
    }

    @Test
    fun theStandInOfTheProjectsCustomBlocksIsNoUnusedActorType() {
        val spin = EventDefinition(EventType.CUSTOM_BLOCK, name = "spin", blocks = listOf(BlockDefinition.If(ConditionDefinition.ActorCount("Ghost", Comparison.GREATER, NumberValue.Fixed(0f))), BlockDefinition.End))
        val types = StandIn.addedTo(listOf(ActorTypeDefinition("Ghost")), DefinitionSets.EMPTY.with(DefinitionKinds.PROJECT_BLOCKS, listOf(spin)))
        val findings = HealthChecks.of(types, ProjectRelations(types, emptyMap()), listOf("main"))
        assertEquals(listOf(RelationSubject.Type("Ghost")), findings.filter { it.kind == HealthFinding.Kind.UNUSED_ACTOR_TYPE }.map { it.subject })
    }

    @Test
    fun aRoutineNothingStartsIsReportedUnlessItsFamilyOrKotlinStartsIt() {
        val parent = ActorTypeDefinition("Animal", events = listOf(EventDefinition(EventType.ROUTINE, routine = "patrol"), EventDefinition(EventType.ROUTINE, routine = "nap"), EventDefinition(EventType.ROUTINE, routine = "hunt")))
        val child = ActorTypeDefinition(
            "Cat",
            parent = "Animal",
            events = listOf(EventDefinition(EventType.EVERY_FRAME, blocks = listOf(RoutineBlock.StartRoutine("patrol"), RoutineBlock.StopRoutine("nap"), BlockDefinition.Kotlin("_runHuntRoutineStep = 0")))),
        )
        val types = listOf(parent, child)
        val findings = HealthChecks.of(types, ProjectRelations(types, emptyMap()), emptyList()).filter { it.kind == HealthFinding.Kind.ROUTINE_NEVER_STARTED }
        assertEquals(listOf(HealthFinding(HealthFinding.Kind.ROUTINE_NEVER_STARTED, RelationSubject.Type("Animal"), "nap", place = RelationPlace.Type("Animal", 1))), findings, "Stopping it doesn't start it.")
    }

    @Test
    fun aRoutineStartedInHandWrittenKotlinIsntReportedButOneWhoseNameIsOnlyPartOfAnotherIs() {
        val guard = ActorTypeDefinition(
            "Guard",
            events = listOf(
                EventDefinition(EventType.ROUTINE, routine = "nap"),
                EventDefinition(EventType.ROUTINE, routine = "patrol"),
                EventDefinition(EventType.EVERY_FRAME, blocks = listOf(BlockDefinition.Kotlin("val _runPatrolRoutineStepCount = 1"))),
            ),
        )
        val findings = HealthChecks.of(listOf(guard), ProjectRelations(listOf(guard), emptyMap()), emptyList(), handWrittenKotlin = listOf("fun Guard.wake() { _runNapRoutineStep = 0 }"))
        assertEquals(listOf("patrol"), findings.filter { it.kind == HealthFinding.Kind.ROUTINE_NEVER_STARTED }.map { it.detail })
    }

    @Test
    fun aRoutineAChildReplacesIsReportedOnceOnItsTopmostType() {
        val guard = ActorTypeDefinition("Guard", events = listOf(EventDefinition(EventType.ROUTINE, routine = "patrol")))
        val elite = ActorTypeDefinition("Elite", parent = "Guard", events = listOf(EventDefinition(EventType.ROUTINE, routine = "patrol"), EventDefinition(EventType.ROUTINE, routine = "dash")))
        val types = listOf(guard, elite)
        val findings = HealthChecks.of(types, ProjectRelations(types, emptyMap()), emptyList()).filter { it.kind == HealthFinding.Kind.ROUTINE_NEVER_STARTED }
        assertEquals(listOf(RelationSubject.Type("Guard") to "patrol", RelationSubject.Type("Elite") to "dash"), findings.map { it.subject to it.detail })
    }
}
