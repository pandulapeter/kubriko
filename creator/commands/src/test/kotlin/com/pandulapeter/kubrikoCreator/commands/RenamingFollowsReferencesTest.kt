/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.commands

import com.pandulapeter.kubrikoCreator.actors.ActorTypeDefinition
import com.pandulapeter.kubrikoCreator.actors.ActorTypeValue
import com.pandulapeter.kubrikoCreator.actors.BlockArgument
import com.pandulapeter.kubrikoCreator.actors.BlockDefinition
import com.pandulapeter.kubrikoCreator.actors.CarriedActor
import com.pandulapeter.kubrikoCreator.actors.CastMemberDefinition
import com.pandulapeter.kubrikoCreator.actors.ConditionDefinition
import com.pandulapeter.kubrikoCreator.actors.ConversationBlock
import com.pandulapeter.kubrikoCreator.actors.CustomBlockResult
import com.pandulapeter.kubrikoCreator.actors.CustomEventDefinition
import com.pandulapeter.kubrikoCreator.actors.DefinitionKinds
import com.pandulapeter.kubrikoCreator.actors.EventDefinition
import com.pandulapeter.kubrikoCreator.actors.EventReceivers
import com.pandulapeter.kubrikoCreator.actors.EventType
import com.pandulapeter.kubrikoCreator.actors.ManagerTypeDefinition
import com.pandulapeter.kubrikoCreator.actors.MovingBlock
import com.pandulapeter.kubrikoCreator.actors.MusicValue
import com.pandulapeter.kubrikoCreator.actors.NumberValue
import com.pandulapeter.kubrikoCreator.actors.PlaceValue
import com.pandulapeter.kubrikoCreator.actors.PropertyDefinition
import com.pandulapeter.kubrikoCreator.actors.RoutineBlock
import com.pandulapeter.kubrikoCreator.actors.ScreenTextDefinition
import com.pandulapeter.kubrikoCreator.actors.Speaker
import com.pandulapeter.kubrikoCreator.actors.StoryBlock
import com.pandulapeter.kubrikoCreator.actors.TimeBlock
import com.pandulapeter.kubrikoCreator.commands.actorTypes.EditProperty
import com.pandulapeter.kubrikoCreator.commands.actorTypes.RenameActorType
import com.pandulapeter.kubrikoCreator.commands.actorTypes.RenameCustomBlock
import com.pandulapeter.kubrikoCreator.commands.actorTypes.RenameRoutine
import com.pandulapeter.kubrikoCreator.commands.actorTypes.RenameState
import com.pandulapeter.kubrikoCreator.commands.actorTypes.RenameTimer
import com.pandulapeter.kubrikoCreator.commands.actorTypes.requireBlockTypes
import com.pandulapeter.kubrikoCreator.commands.cast.RenameCastMember
import com.pandulapeter.kubrikoCreator.commands.conversations.RenameConversation
import com.pandulapeter.kubrikoCreator.commands.customEvents.RenameCustomEvent
import com.pandulapeter.kubrikoCreator.commands.managerTypes.RenameManagerType
import com.pandulapeter.kubrikoCreator.commands.resources.RenameResource
import com.pandulapeter.kubrikoCreator.commands.scenes.RenameScene
import com.pandulapeter.kubrikoCreator.commands.screenplay.CreatePage
import com.pandulapeter.kubrikoCreator.commands.screenplay.MovePage
import com.pandulapeter.kubrikoCreator.commands.storylines.RenameBeat
import com.pandulapeter.kubrikoCreator.context.RelationKind
import com.pandulapeter.kubrikoCreator.context.RelationSubject
import com.pandulapeter.kubrikoCreator.context.Usage
import com.pandulapeter.kubrikoCreator.context.UsagePlace
import com.pandulapeter.kubrikoCreator.context.projectReferences
import com.pandulapeter.kubrikoCreator.foundation.EditorMutation
import com.pandulapeter.kubrikoCreator.scenes.SceneDocument
import com.pandulapeter.kubrikoCreator.testing.putCustomEvent
import kotlinx.coroutines.test.runTest
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * Every rename follows what a delete of the same thing would clean up ([com.pandulapeter.kubrikoCreator.context.ProjectReferences]):
 * afterwards the new name has the usages the old one had, and the old one none but hand-written Kotlin, which Kubriko
 * Creator never rewrites. Each project here refers to what is renamed in every way [RelationKind] has for it, so that a
 * kind a rename misses fails here.
 */
@OptIn(EditorMutation::class)
class RenamingFollowsReferencesTest {
    private val actorTypeKinds = setOf(
        RelationKind.ADDS,
        RelationKind.MOVES_TOWARDS,
        RelationKind.NAMES_IN_KOTLIN,
        RelationKind.COLLIDES_WITH,
        RelationKind.REACTS_TO,
        RelationKind.COUNTS,
        RelationKind.MEASURES,
        RelationKind.CHECKS_STATE_OF,
        RelationKind.READS_TIME_IN_STATE_OF,
        RelationKind.SENSES,
        RelationKind.LOOKS_FOR,
        RelationKind.LOOKS_PAST,
        RelationKind.HEADS_FOR,
        RelationKind.PLACES,
        RelationKind.INHERITS_FROM,
        RelationKind.STARTS_AS,
        RelationKind.SAVES_REFERENCE_TO,
        RelationKind.MENTIONS,
        RelationKind.SENDS_TO,
        RelationKind.RUNS_FOR,
        RelationKind.HANDS_ON,
        RelationKind.CARRIES,
        RelationKind.IS_CAST_AS,
        RelationKind.HELD_WITH,
        RelationKind.TAKES,
    )

    /**
     * What names a type names a member of the cast too, but for what asks about any Actor of a type.
     */
    private val castMemberKinds = setOf(
        RelationKind.ADDS,
        RelationKind.MOVES_TOWARDS,
        RelationKind.MEASURES,
        RelationKind.CHECKS_STATE_OF,
        RelationKind.CHECKS_MEMBER,
        RelationKind.SAID_BY,
        RelationKind.READS_TIME_IN_STATE_OF,
        RelationKind.SENSES,
        RelationKind.LOOKS_FOR,
        RelationKind.HEADS_FOR,
        RelationKind.PLACES,
        RelationKind.STARTS_AS,
        RelationKind.SAVES_REFERENCE_TO,
        RelationKind.SENDS_TO,
        RelationKind.RUNS_FOR,
        RelationKind.HANDS_ON,
        RelationKind.NAMES_IN_KOTLIN,
    )
    private val managerTypeKinds = setOf(
        RelationKind.CHANGES,
        RelationKind.READS,
        RelationKind.READS_VALUE,
        RelationKind.GIVES_VALUES_TO,
        RelationKind.CALLS,
        RelationKind.READS_RESULT,
        RelationKind.CHECKS_RESULT,
        RelationKind.MENTIONS,
    )
    private val sceneKinds = setOf(RelationKind.GOES_TO, RelationKind.STARTS_AS, RelationKind.STARTS_WITH, RelationKind.PLAYED_IN, RelationKind.NAMES_IN_KOTLIN, RelationKind.MENTIONS)
    private val propertyKinds = setOf(RelationKind.READS, RelationKind.READS_VALUE, RelationKind.CHANGES, RelationKind.GIVES_NEW_ACTOR, RelationKind.HAS_VALUE_FOR)
    private val pageKinds = setOf(RelationKind.MENTIONS, RelationKind.DESCRIBED_ON)
    private val spriteKinds = setOf(RelationKind.DRAWN_AS, RelationKind.SHOWS, RelationKind.SHOWN_AS, RelationKind.NAMES_IN_KOTLIN, RelationKind.MENTIONS)
    private val fontKinds = setOf(RelationKind.WRITES_IN, RelationKind.NAMES_IN_KOTLIN, RelationKind.MENTIONS)
    private val audioKinds = setOf(RelationKind.PLAYS, RelationKind.STARTS_AS, RelationKind.SAVES_REFERENCE_TO, RelationKind.NAMES_IN_KOTLIN, RelationKind.MENTIONS)
    private val timerKinds = setOf(RelationKind.USES_TIMER, RelationKind.NAMES_IN_KOTLIN)
    private val routineKinds = setOf(RelationKind.DECLARES, RelationKind.USES_ROUTINE, RelationKind.NAMES_IN_KOTLIN)
    private val stateKinds = setOf(RelationKind.USES_STATE, RelationKind.NAMES_IN_KOTLIN)
    private val customBlockKinds = setOf(RelationKind.DECLARES, RelationKind.CALLS, RelationKind.READS_RESULT, RelationKind.NAMES_IN_KOTLIN)

    /**
     * What a folder holds isn't named in it, so renaming the folder has nothing to follow: it moves its contents
     * (`FolderCommandsTest`).
     */
    private val folderKinds = setOf(RelationKind.IS_IN)
    private val beatKinds = setOf(RelationKind.DECLARES, RelationKind.GOES_ON_WITH, RelationKind.CHECKS_BEAT, RelationKind.NAMES_IN_KOTLIN)
    private val conversationKinds = setOf(RelationKind.DECLARES, RelationKind.STARTS_CONVERSATION, RelationKind.CHECKS_CONVERSATION, RelationKind.NAMES_IN_KOTLIN, RelationKind.MENTIONS)
    private val customEventKinds = setOf(RelationKind.SENDS, RelationKind.RECEIVES, RelationKind.WAITS_FOR, RelationKind.NAMES_IN_KOTLIN)

    @Test
    fun everyKindOfReferenceIsCoveredByARename() {
        assertEquals(RelationKind.entries.toSet(), actorTypeKinds + castMemberKinds + managerTypeKinds + sceneKinds + propertyKinds + pageKinds + spriteKinds + fontKinds + audioKinds + timerKinds + routineKinds + stateKinds + customBlockKinds + folderKinds + customEventKinds + conversationKinds + beatKinds)
    }

    private fun CommandContext.writeFile(path: String, text: String) = File(project.rootDirectory, path).apply { parentFile.mkdirs() }.writeText(text)

    /**
     * What refers to a subject, apart from hand-written Kotlin: where, how, and how many times.
     */
    private fun List<Usage>.followed() = filterNot { it.place is UsagePlace.KotlinFile }.map { Triple(it.place.toString(), it.kind, it.count) }.sortedBy { it.toString() }

    /**
     * Every usage of [subject], those a delete leaves unsaid since they go with an Event it removes too.
     */
    private suspend fun CommandContext.everythingNaming(subject: RelationSubject) = projectReferences(subject).usagesOf(subject)

    private suspend fun CommandContext.assertFollowed(before: RelationSubject, after: RelationSubject, kinds: Set<RelationKind>, rename: suspend () -> Unit) {
        val usages = everythingNaming(before)
        assertEquals(kinds, usages.map { it.kind }.toSet(), "The project refers to $before in every way it can.")
        rename()
        assertEquals(usages.followed(), everythingNaming(after).followed())
        assertTrue(everythingNaming(before).all { it.place is UsagePlace.KotlinFile }, "Nothing but hand-written Kotlin still refers to $before.")
    }

    @Test
    fun renamingAnActorTypeFollowsEveryReferenceToIt() = runTest {
        val brick = ActorTypeDefinition(name = "Brick", states = listOf("whole"))
        val bigBrick = ActorTypeDefinition(name = "BigBrick", parent = "Brick")
        val ball = ActorTypeDefinition(
            name = "Ball",
            states = listOf("rolling", "chasing"),
            carriedActors = listOf(CarriedActor("chasing", "target", "Brick")),
            events = listOf(
                EventDefinition(
                    EventType.EVERY_FRAME,
                    blocks = listOf(
                        BlockDefinition.AddActor(ActorTypeValue.Fixed("Brick")),
                        BlockDefinition.MoveTowardsNearest(ActorTypeValue.Fixed("Brick")),
                        BlockDefinition.Kotlin("println(Brick::class)"),
                        BlockDefinition.If(ConditionDefinition.Distance(ActorTypeValue.Fixed("Brick"))),
                        BlockDefinition.End,
                        BlockDefinition.SendEvent("Shake", EventReceivers.ACTORS_OF_TYPE, actorType = "Brick", arguments = listOf(BlockArgument.ActorType("by", ActorTypeValue.Fixed("Brick")))),
                        BlockDefinition.WithActors("Brick"),
                        BlockDefinition.If(ConditionDefinition.InState("whole", actorType = "Brick")),
                        BlockDefinition.SetVelocity(x = NumberValue.TimeInState("Brick")),
                        BlockDefinition.SetVelocity(y = NumberValue.ActorsWithin("Brick")),
                        BlockDefinition.If(ConditionDefinition.CanSee("Brick", blockedBy = listOf("Brick"))),
                        MovingBlock.WalkTo(PlaceValue.Nearest("Brick")),
                        BlockDefinition.End,
                        BlockDefinition.End,
                        BlockDefinition.End,
                    ),
                ),
                EventDefinition(EventType.COLLISION, otherActorType = "Brick"),
                EventDefinition(EventType.CUSTOM_BLOCK, name = "smash", otherActorType = "Brick"),
            ),
        )
        val game = ManagerTypeDefinition(
            name = "Game",
            events = listOf(
                EventDefinition(EventType.ACTOR_REMOVED, otherActorType = "Brick", blocks = listOf(BlockDefinition.If(ConditionDefinition.ActorCount("Brick")), BlockDefinition.End)),
            ),
        )
        val spawner = ActorTypeDefinition(name = "Spawner", properties = listOf(PropertyDefinition.ActorType("spawned", "Brick")))
        val context = commandContext(ball, brick, bigBrick, game, spawner)
        context.requireBlockTypes.putCustomEvent(CustomEventDefinition("Shake", parameters = listOf(PropertyDefinition.ActorType("by", "Brick"))))
        context.requireBlockTypes.replaceDefinitions(DefinitionKinds.CAST, put = listOf(CastMemberDefinition("Cornerstone", "Brick")))
        context.requireBlockTypes.replaceDefinitions(DefinitionKinds.CONVERSATIONS, put = listOf(EventDefinition(EventType.CONVERSATION, name = "Laying", otherActorType = "Brick")))
        context.writeFile("src/commonMain/composeResources/files/scenes/level.json", """[{"typeId":"Brick","state":"{}"},{"typeId":"Spawner","state":"{\"spawned\":\"Brick\"}"}]""")
        context.scenes.refresh()
        context.writeFile("src/commonMain/kotlin/Game.kt", "val first = Brick()")
        CreatePage.apply(context, CreatePage.Input("README", "# Breakout\n\nThe ball breaks each [brick](../.kubriko/actors/Brick.json).\n"))
        context.assertFollowed(RelationSubject.Type("Brick"), RelationSubject.Type("Stone"), actorTypeKinds) {
            RenameActorType.apply(context, RenameActorType.Input("Brick", "Stone"))
        }
        val spawnerState = SceneDocument.parse(checkNotNull(context.scenes.read("level"))).single { it.typeId == "Spawner" }.state
        assertEquals("""{"spawned":"Stone"}""", spawnerState, "A saved Actor type reference follows the rename too.")
    }

    @Test
    fun renamingAManagerTypeFollowsEveryReferenceToIt() = runTest {
        val game = ManagerTypeDefinition(
            name = "Game",
            properties = listOf(PropertyDefinition.Number("score")),
            events = listOf(
                EventDefinition(EventType.CUSTOM_BLOCK, name = "reset"),
                EventDefinition(EventType.CUSTOM_BLOCK, name = "level", result = CustomBlockResult.NUMBER),
                EventDefinition(EventType.CUSTOM_BLOCK, name = "ready", result = CustomBlockResult.TOGGLE),
            ),
        )
        val hud = ManagerTypeDefinition(
            name = "Hud",
            texts = listOf(
                ScreenTextDefinition(text = "Score: {Game.score}"),
                ScreenTextDefinition(text = "Record", shownWhen = ConditionDefinition.Number("score", value = NumberValue.Property("score", manager = "Game"), manager = "Game")),
            ),
        )
        val player = ActorTypeDefinition(
            name = "Player",
            events = listOf(EventDefinition(EventType.EVERY_FRAME, blocks = listOf(BlockDefinition.SetNumber("score", NumberValue.Fixed(1f), manager = "Game"), BlockDefinition.If(ConditionDefinition.Number("score", value = NumberValue.Fixed(3f), manager = "Game")), BlockDefinition.End, BlockDefinition.SetVelocity(x = NumberValue.Property("score", manager = "Game")), BlockDefinition.CallBlock("reset", manager = "Game"), BlockDefinition.SetVelocity(y = NumberValue.Result("level", manager = "Game")), BlockDefinition.If(ConditionDefinition.Result("ready", manager = "Game")), BlockDefinition.End))),
        )
        val context = commandContext(game, hud, player)
        context.writeFile("src/commonMain/composeResources/files/scenes/level.json", """[{"typeId":"Game","state":"{\"score\":2.0}"}]""")
        context.scenes.refresh()
        CreatePage.apply(context, CreatePage.Input("README", "# Game\n\nThe [game](../.kubriko/managers/Game.json) keeps the score.\n"))
        context.assertFollowed(RelationSubject.Type("Game"), RelationSubject.Type("Match"), managerTypeKinds) {
            RenameManagerType.apply(context, RenameManagerType.Input("Game", "Match"))
        }
    }

    @Test
    fun renamingASceneFollowsEveryReferenceToIt() = runTest {
        val door = ActorTypeDefinition(name = "Door", events = listOf(EventDefinition(EventType.EVERY_FRAME, blocks = listOf(BlockDefinition.GoToScene("cave")))))
        val story = ManagerTypeDefinition("Story", events = listOf(EventDefinition(EventType.BEAT, name = "Underground", startingScene = "cave")))
        val context = commandContext(door, story)
        context.requireBlockTypes.putCustomEvent(CustomEventDefinition("Travel", parameters = listOf(PropertyDefinition.Scene("to", "cave"))))
        context.writeFile("src/commonMain/composeResources/files/scenes/cave.json", "[]")
        context.scenes.refresh()
        context.writeFile("build.gradle.kts", "val gameFirstScene = providers.gradleProperty(\"game.firstScene\")\n")
        context.writeFile("gradle.properties", "game.name=Game\ngame.firstScene=cave\n")
        context.writeFile("src/commonMain/kotlin/Game.kt", "val start = \"cave\"")
        CreatePage.apply(context, CreatePage.Input("README", "# Game\n\nIt ends in the [cave](../src/commonMain/composeResources/files/scenes/cave.json).\n"))
        context.assertFollowed(RelationSubject.Scene("cave"), RelationSubject.Scene("grotto"), sceneKinds) {
            RenameScene.apply(context, RenameScene.Input("cave", "grotto"))
        }
    }

    @Test
    fun renamingAPropertyFollowsEveryReferenceToIt() = runTest {
        val enemy = ActorTypeDefinition(
            name = "Enemy",
            properties = listOf(PropertyDefinition.Number("hp")),
            events = listOf(EventDefinition(EventType.EVERY_FRAME, blocks = listOf(BlockDefinition.Log("{hp} left"), BlockDefinition.ChangeNumber("hp"), BlockDefinition.If(ConditionDefinition.Number("hp")), BlockDefinition.End))),
        )
        val boss = ActorTypeDefinition(name = "Boss", parent = "Enemy", events = listOf(EventDefinition(EventType.EVERY_FRAME, blocks = listOf(BlockDefinition.SetNumber("hp", NumberValue.Fixed(5f)), BlockDefinition.JumpTo(y = NumberValue.Property("hp"))))))
        val nest = ActorTypeDefinition(
            name = "Nest",
            events = listOf(EventDefinition(EventType.EVERY_FRAME, blocks = listOf(BlockDefinition.AddActor(ActorTypeValue.Fixed("Boss"), arguments = listOf(BlockArgument.Number("hp")))))),
        )
        val context = commandContext(enemy, boss, nest)
        context.requireBlockTypes.replaceDefinitions(DefinitionKinds.CAST, put = listOf(CastMemberDefinition("Grunt", "Enemy", values = listOf(PropertyDefinition.Number("hp", 7f)))))
        context.assertFollowed(RelationSubject.Property("Enemy", "hp"), RelationSubject.Property("Enemy", "health"), propertyKinds) {
            EditProperty.apply(context, EditProperty.Input("Enemy", "hp", PropertyDefinition.Number("health")))
        }
    }

    @Test
    fun renamingAManagersPropertyFollowsTheConditionsOfItsTexts() = runTest {
        val game = ManagerTypeDefinition(
            name = "Game",
            properties = listOf(PropertyDefinition.Number("lives")),
            texts = listOf(ScreenTextDefinition("{lives}", shownWhen = ConditionDefinition.Number("lives", value = NumberValue.Property("lives")))),
        )
        val context = commandContext(game)
        context.assertFollowed(RelationSubject.Property("Game", "lives"), RelationSubject.Property("Game", "hearts"), setOf(RelationKind.READS, RelationKind.READS_VALUE)) {
            EditProperty.apply(context, EditProperty.Input("Game", "lives", PropertyDefinition.Number("hearts")))
        }
    }

    @Test
    fun movingAPageFollowsEveryReferenceToIt() = runTest {
        val context = commandContext(ManagerTypeDefinition("Story", events = listOf(EventDefinition(EventType.BEAT, name = "Opening", page = "hero"))))
        CreatePage.apply(context, CreatePage.Input("hero", "# The hero\n\nA knight.\n"))
        CreatePage.apply(context, CreatePage.Input("README", "# Game\n\nStarring the [hero](hero.md).\n"))
        CreatePage.apply(context, CreatePage.Input("people/villain", "# The villain\n\nFights [the hero](../hero.md).\n"))
        context.assertFollowed(RelationSubject.Page("hero"), RelationSubject.Page("people/hero"), pageKinds) {
            MovePage.apply(context, MovePage.Input("hero", "people/hero"))
        }
    }

    @Test
    fun renamingASpriteFollowsEveryReferenceToIt() = runTest {
        val ball = ActorTypeDefinition(name = "Ball", sprite = "drawable/ball.png")
        val context = commandContext(ball)
        context.requireBlockTypes.replaceDefinitions(DefinitionKinds.CAST, put = listOf(CastMemberDefinition("Bouncy", "Ball", portrait = "drawable/ball.png")))
        File(context.project.rootDirectory, "src/commonMain/composeResources/drawable/ball.png").apply { parentFile.mkdirs() }.writeBytes(byteArrayOf(1))
        context.writeFile("src/commonMain/kotlin/Game.kt", "val ball = Res.drawable.ball")
        CreatePage.apply(context, CreatePage.Input("README", "# Game\n\n![The ball](../src/commonMain/composeResources/drawable/ball.png)\n\nA [ball](../src/commonMain/composeResources/drawable/ball.png).\n"))
        context.assertFollowed(RelationSubject.Resource("drawable/ball.png"), RelationSubject.Resource("drawable/orb.png"), spriteKinds) {
            RenameResource.apply(context, RenameResource.Input("drawable/ball.png", "drawable/orb.png"))
        }
    }

    @Test
    fun renamingAFontFollowsEveryReferenceToIt() = runTest {
        val hud = ManagerTypeDefinition(name = "Hud", texts = listOf(ScreenTextDefinition("Score"), ScreenTextDefinition("Lives", fontFile = "font/pixel.ttf")))
        val context = commandContext(hud)
        File(context.project.rootDirectory, "src/commonMain/composeResources/font/pixel.ttf").apply { parentFile.mkdirs() }.writeBytes(byteArrayOf(0, 1, 0, 0))
        context.writeFile("src/commonMain/kotlin/Game.kt", "val pixel = Res.font.pixel")
        CreatePage.apply(context, CreatePage.Input("README", "# Game\n\nThe score is in [pixel](../src/commonMain/composeResources/font/pixel.ttf).\n"))
        context.assertFollowed(RelationSubject.Resource("font/pixel.ttf"), RelationSubject.Resource("font/blocky.ttf"), fontKinds) {
            RenameResource.apply(context, RenameResource.Input("font/pixel.ttf", "font/blocky.ttf"))
        }
    }

    @Test
    fun renamingAudioFollowsEveryReferenceToIt() = runTest {
        val ball = ActorTypeDefinition(
            name = "Ball",
            properties = listOf(PropertyDefinition.Music("tune", "files/music/theme.mp3")),
            events = listOf(EventDefinition(EventType.EVERY_FRAME, blocks = listOf(BlockDefinition.PlayMusic(MusicValue.Fixed("files/music/theme.mp3"))))),
        )
        val context = commandContext(ball)
        context.requireBlockTypes.putCustomEvent(CustomEventDefinition("Dance", parameters = listOf(PropertyDefinition.Music("tune", "files/music/theme.mp3"))))
        File(context.project.rootDirectory, "src/commonMain/composeResources/files/music/theme.mp3").apply { parentFile.mkdirs() }.writeBytes(byteArrayOf(1))
        context.writeFile(
            "src/commonMain/composeResources/files/scenes/level.json",
            """[{"typeId":"SceneSettings","state":"{\"music\":\"files/music/theme.mp3\"}"},{"typeId":"Ball","state":"{\"tune\":\"files/music/theme.mp3\"}"}]""",
        )
        context.scenes.refresh()
        context.writeFile("src/commonMain/kotlin/Game.kt", "val theme = \"files/music/theme.mp3\"")
        CreatePage.apply(context, CreatePage.Input("README", "# Game\n\nThe [theme](../src/commonMain/composeResources/files/music/theme.mp3) plays.\n"))
        context.assertFollowed(RelationSubject.Resource("files/music/theme.mp3"), RelationSubject.Resource("files/music/song.mp3"), audioKinds) {
            RenameResource.apply(context, RenameResource.Input("files/music/theme.mp3", "files/music/song.mp3"))
        }
        val ballState = SceneDocument.parse(checkNotNull(context.scenes.read("level"))).single { it.typeId == "Ball" }.state
        assertEquals("""{"tune":"files/music/song.mp3"}""", ballState, "A saved music value follows the rename too.")
    }

    @Test
    fun renamingATimerFollowsEveryReferenceToIt() = runTest {
        val enemy = ActorTypeDefinition(
            name = "Enemy",
            events = listOf(
                EventDefinition(EventType.ADDED_TO_SCENE, blocks = listOf(BlockDefinition.StartTimer("spawn"))),
                EventDefinition(EventType.TIMER_FINISHED, timer = "spawn"),
            ),
        )
        val boss = ActorTypeDefinition(
            name = "Boss",
            parent = "Enemy",
            events = listOf(EventDefinition(EventType.EVERY_FRAME, blocks = listOf(BlockDefinition.StopTimer("spawn"), BlockDefinition.Kotlin("spawnRemainingInMilliseconds = 0L")))),
        )
        val context = commandContext(enemy, boss)
        context.assertFollowed(RelationSubject.Timer("Enemy", "spawn"), RelationSubject.Timer("Enemy", "wave"), timerKinds) {
            RenameTimer.apply(context, RenameTimer.Input("Boss", "spawn", "wave"))
        }
    }

    @Test
    fun renamingAStateFollowsEveryReferenceToIt() = runTest {
        val animal = ActorTypeDefinition(
            name = "Animal",
            states = listOf("idle", "fleeing"),
            events = listOf(
                EventDefinition(EventType.STATE_STARTED, state = "fleeing"),
                EventDefinition(EventType.EVERY_FRAME, state = "fleeing"),
            ),
        )
        val dog = ActorTypeDefinition(
            name = "Dog",
            parent = "Animal",
            events = listOf(
                EventDefinition(
                    EventType.EVERY_FRAME,
                    blocks = listOf(
                        BlockDefinition.SwitchState("fleeing"),
                        BlockDefinition.If(ConditionDefinition.InState("fleeing")),
                        BlockDefinition.End,
                        BlockDefinition.Kotlin("switchState(STATE_FLEEING)"),
                    ),
                ),
            ),
        )
        val hunter = ActorTypeDefinition(
            name = "Hunter",
            states = listOf("fleeing"),
            events = listOf(
                EventDefinition(
                    EventType.EVERY_FRAME,
                    blocks = listOf(
                        BlockDefinition.WithActors("Dog"),
                        BlockDefinition.If(ConditionDefinition.InState("fleeing", actorType = "Dog")),
                        BlockDefinition.End,
                        BlockDefinition.End,
                        BlockDefinition.If(ConditionDefinition.InState("fleeing")),
                        BlockDefinition.End,
                    ),
                ),
            ),
        )
        val context = commandContext(animal, dog, hunter)
        context.assertFollowed(RelationSubject.State("Animal", "fleeing"), RelationSubject.State("Animal", "running"), stateKinds) {
            RenameState.apply(context, RenameState.Input("Dog", "fleeing", "running"))
        }
        assertEquals(listOf("idle", "running"), context.blockTypes!!.actorType("Animal")!!.states)
        assertEquals(
            listOf(ConditionDefinition.InState("running", actorType = "Dog"), ConditionDefinition.InState("fleeing")),
            context.blockTypes!!.actorType("Hunter")!!.events.single().blocks.mapNotNull { (it as? BlockDefinition.If)?.condition },
            "The other Actor's state is renamed, and a state of the same name of another family isn't.",
        )
    }

    @Test
    fun renamingARoutineFollowsEveryReferenceToIt() = runTest {
        val animal = ActorTypeDefinition("Animal", events = listOf(EventDefinition(EventType.ROUTINE, routine = "patrol")))
        val dog = ActorTypeDefinition(
            name = "Dog",
            parent = "Animal",
            events = listOf(EventDefinition(EventType.EVERY_FRAME, blocks = listOf(RoutineBlock.StartRoutine("patrol"), RoutineBlock.StopRoutine("patrol"), BlockDefinition.Kotlin("if (_runPatrolRoutineStep == -1) println()")))),
        )
        val stranger = ActorTypeDefinition("Stranger", events = listOf(EventDefinition(EventType.ROUTINE, routine = "patrol", blocks = listOf(RoutineBlock.StopRoutine("patrol")))))
        val context = commandContext(animal, dog, stranger)
        context.assertFollowed(RelationSubject.Routine("Animal", "patrol"), RelationSubject.Routine("Dog", "wander"), routineKinds) {
            RenameRoutine.apply(context, RenameRoutine.Input("Dog", "patrol", "wander"))
        }
        assertEquals(stranger, context.blockTypes!!.actorType("Stranger"), "Another family's routine of the same name isn't the same one.")
    }

    @Test
    fun renamingACustomBlockFollowsEveryReferenceToIt() = runTest {
        val strength = PropertyDefinition.Number("strength")
        val enemy = ActorTypeDefinition(
            name = "Enemy",
            events = listOf(
                EventDefinition(EventType.CUSTOM_BLOCK, name = "explode", parameters = listOf(strength), result = CustomBlockResult.NUMBER),
                EventDefinition(
                    EventType.EVERY_FRAME,
                    blocks = listOf(BlockDefinition.CallBlock("explode", arguments = listOf(BlockArgument.Number("strength", NumberValue.Fixed(2f)))), BlockDefinition.SetVelocity(x = NumberValue.Result("explode"))),
                ),
            ),
        )
        val boss = ActorTypeDefinition(
            name = "Boss",
            parent = "Enemy",
            events = listOf(
                EventDefinition(EventType.CUSTOM_BLOCK, name = "explode", parameters = listOf(strength), result = CustomBlockResult.NUMBER, blocks = listOf(BlockDefinition.RunParentEvent)),
                EventDefinition(EventType.ADDED_TO_SCENE, blocks = listOf(BlockDefinition.Kotlin("explode(1f)"))),
            ),
        )
        val context = commandContext(enemy, boss)
        context.assertFollowed(RelationSubject.CustomBlock("Enemy", "explode"), RelationSubject.CustomBlock("Enemy", "blast"), customBlockKinds) {
            RenameCustomBlock.apply(context, RenameCustomBlock.Input("Boss", "explode", "blast"))
        }
    }

    @Test
    fun renamingAMemberOfTheCastFollowsEveryReferenceToIt() = runTest {
        val villager = ActorTypeDefinition(name = "Villager", states = listOf("idle"))
        val crier = ActorTypeDefinition(
            name = "Crier",
            properties = listOf(PropertyDefinition.ActorType("friend", "Smith")),
            events = listOf(
                EventDefinition(
                    EventType.EVERY_FRAME,
                    blocks = listOf(
                        BlockDefinition.AddActor(ActorTypeValue.Fixed("Smith")),
                        BlockDefinition.MoveTowardsNearest(ActorTypeValue.Fixed("Smith")),
                        BlockDefinition.SendEvent("Shake", EventReceivers.ACTORS_OF_TYPE, actorType = "Smith", arguments = listOf(BlockArgument.ActorType("by", ActorTypeValue.Fixed("Smith")))),
                        BlockDefinition.SetVelocity(x = NumberValue.TimeInState("Smith"), y = NumberValue.DistanceTo("Smith")),
                        MovingBlock.WalkTo(PlaceValue.Nearest("Smith")),
                        BlockDefinition.If(ConditionDefinition.Distance(ActorTypeValue.Fixed("Smith"))),
                        BlockDefinition.End,
                        BlockDefinition.If(ConditionDefinition.CanSee("Smith")),
                        BlockDefinition.End,
                        BlockDefinition.If(ConditionDefinition.InState("idle", actorType = "Smith")),
                        BlockDefinition.End,
                        BlockDefinition.If(ConditionDefinition.CastMember("Smith")),
                        BlockDefinition.End,
                        BlockDefinition.WithActors("Smith"),
                        BlockDefinition.End,
                    ),
                ),
            ),
        )
        val context = commandContext(villager, crier)
        context.requireBlockTypes.putCustomEvent(CustomEventDefinition("Shake", parameters = listOf(PropertyDefinition.ActorType("by"))))
        context.requireBlockTypes.replaceDefinitions(DefinitionKinds.CAST, put = listOf(CastMemberDefinition("Smith", "Villager")))
        context.requireBlockTypes.replaceDefinitions(DefinitionKinds.CONVERSATIONS, put = listOf(EventDefinition(EventType.CONVERSATION, name = "Greeting", blocks = listOf(ConversationBlock.Say(Speaker.Member("Smith"), "Hello")))))
        context.writeFile("src/commonMain/composeResources/files/scenes/level.json", """[{"typeId":"Villager","state":"{\"castMember\":\"Smith\"}"},{"typeId":"Crier","state":"{\"friend\":\"Smith\"}"}]""")
        context.scenes.refresh()
        context.writeFile("src/commonMain/kotlin/Game.kt", "val first = \"Smith\"")
        context.assertFollowed(RelationSubject.CastMember("Smith"), RelationSubject.CastMember("Ironsmith"), castMemberKinds) {
            RenameCastMember.apply(context, RenameCastMember.Input("Smith", "Ironsmith"))
        }
    }

    @Test
    fun renamingAConversationFollowsEveryReferenceToIt() = runTest {
        val greeter = ActorTypeDefinition(
            name = "Greeter",
            events = listOf(
                EventDefinition(
                    EventType.EVERY_FRAME,
                    blocks = listOf(
                        ConversationBlock.StartConversation("Greeting"),
                        BlockDefinition.If(ConditionDefinition.Conversation(conversation = "Greeting")),
                        BlockDefinition.End,
                    ),
                ),
            ),
        )
        val context = commandContext(greeter)
        context.requireBlockTypes.replaceDefinitions(DefinitionKinds.CONVERSATIONS, put = listOf(EventDefinition(EventType.CONVERSATION, name = "Greeting", blocks = listOf(ConversationBlock.StartConversation("Greeting")))))
        context.writeFile("src/commonMain/kotlin/Game.kt", "val first = \"Greeting\"")
        CreatePage.apply(context, CreatePage.Input("README", "# Game\n\nThe [greeting](../.kubriko/conversations/Greeting.json).\n"))
        context.assertFollowed(RelationSubject.Conversation("Greeting"), RelationSubject.Conversation("Welcome"), conversationKinds) {
            RenameConversation.apply(context, RenameConversation.Input("Greeting", "Welcome"))
        }
    }

    @Test
    fun renamingABeatFollowsEveryReferenceToIt() = runTest {
        val story = ManagerTypeDefinition("Story", events = listOf(EventDefinition(EventType.BEAT, name = "Opening", blocks = listOf(BlockDefinition.If(ConditionDefinition.Beat("Opening")), StoryBlock.GoToBeat("Opening"), BlockDefinition.End))))
        val listener = ActorTypeDefinition("Listener", events = listOf(EventDefinition(EventType.EVERY_FRAME, blocks = listOf(BlockDefinition.If(ConditionDefinition.Beat("Opening")), BlockDefinition.End))))
        val context = commandContext(story, listener)
        context.writeFile("src/commonMain/kotlin/Game.kt", "val first = Story.Beats.Opening")
        context.assertFollowed(RelationSubject.Beat("Opening"), RelationSubject.Beat("Dawn"), beatKinds) {
            RenameBeat.apply(context, RenameBeat.Input("Opening", "Dawn"))
        }
    }

    @Test
    fun renamingACustomEventFollowsEveryReferenceToIt() = runTest {
        val damage = PropertyDefinition.Number("damage", 1f)
        val enemy = ActorTypeDefinition(
            name = "Enemy",
            events = listOf(
                EventDefinition(EventType.CUSTOM_EVENT, customEvent = "Hit", blocks = listOf(BlockDefinition.ChangeNumber("damage", NumberValue.Fixed(1f)))),
                EventDefinition(EventType.COLLISION, otherActorType = "Enemy", blocks = listOf(BlockDefinition.SendEvent("Hit", EventReceivers.OTHER, arguments = listOf(BlockArgument.Number("damage", NumberValue.Fixed(2f)))))),
                EventDefinition(EventType.ADDED_TO_SCENE, blocks = listOf(BlockDefinition.Kotlin("onHitReceived(null, 3f)"))),
                EventDefinition(EventType.ROUTINE, routine = "wince", blocks = listOf(TimeBlock.WaitForEvent("Hit"))),
            ),
        )
        val context = commandContext(enemy)
        context.requireBlockTypes.putCustomEvent(CustomEventDefinition("Hit", parameters = listOf(damage)))
        context.assertFollowed(RelationSubject.CustomEvent("Hit"), RelationSubject.CustomEvent("Strike"), customEventKinds) {
            RenameCustomEvent.apply(context, RenameCustomEvent.Input("Hit", "Strike"))
        }
        assertEquals("onStrikeReceived(null, 3f)", (context.requireBlockTypes.types.value.single().events[2].blocks.single() as BlockDefinition.Kotlin).code)
    }
}
