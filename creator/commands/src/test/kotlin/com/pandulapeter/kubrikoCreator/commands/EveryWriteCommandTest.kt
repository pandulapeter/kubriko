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

import com.pandulapeter.kubrikoCreator.actors.ActorShape
import com.pandulapeter.kubrikoCreator.actors.ActorTypeDefinition
import com.pandulapeter.kubrikoCreator.actors.ActorTypeValue
import com.pandulapeter.kubrikoCreator.actors.AudioFiles
import com.pandulapeter.kubrikoCreator.actors.BlockArgument
import com.pandulapeter.kubrikoCreator.actors.BlockDefinition
import com.pandulapeter.kubrikoCreator.actors.BlockTypeDefinition
import com.pandulapeter.kubrikoCreator.actors.BlockTypeKind
import com.pandulapeter.kubrikoCreator.actors.CastMemberDefinition
import com.pandulapeter.kubrikoCreator.actors.ConditionDefinition
import com.pandulapeter.kubrikoCreator.actors.ConversationBlock
import com.pandulapeter.kubrikoCreator.actors.ConversationPartner
import com.pandulapeter.kubrikoCreator.actors.Conversations
import com.pandulapeter.kubrikoCreator.actors.CustomBlockResult
import com.pandulapeter.kubrikoCreator.actors.CustomEventDefinition
import com.pandulapeter.kubrikoCreator.actors.DefinitionKinds
import com.pandulapeter.kubrikoCreator.actors.DefinitionSets
import com.pandulapeter.kubrikoCreator.actors.EventDefinition
import com.pandulapeter.kubrikoCreator.actors.EventType
import com.pandulapeter.kubrikoCreator.actors.FontFiles
import com.pandulapeter.kubrikoCreator.actors.GeneratedCodeLocation
import com.pandulapeter.kubrikoCreator.actors.KeyChoice
import com.pandulapeter.kubrikoCreator.actors.KeyValue
import com.pandulapeter.kubrikoCreator.actors.ManagerTypeDefinition
import com.pandulapeter.kubrikoCreator.actors.NumberValue
import com.pandulapeter.kubrikoCreator.actors.ProjectCustomBlocks
import com.pandulapeter.kubrikoCreator.actors.PropertyDefinition
import com.pandulapeter.kubrikoCreator.actors.RoutineBlock
import com.pandulapeter.kubrikoCreator.actors.ScreenTextDefinition
import com.pandulapeter.kubrikoCreator.actors.SoundValue
import com.pandulapeter.kubrikoCreator.actors.Speaker
import com.pandulapeter.kubrikoCreator.actors.SpriteFiles
import com.pandulapeter.kubrikoCreator.actors.StoryBlock
import com.pandulapeter.kubrikoCreator.commands.actorTypes.AddBlock
import com.pandulapeter.kubrikoCreator.commands.actorTypes.AddEvent
import com.pandulapeter.kubrikoCreator.commands.actorTypes.AddParameter
import com.pandulapeter.kubrikoCreator.commands.actorTypes.AddProperty
import com.pandulapeter.kubrikoCreator.commands.actorTypes.AddState
import com.pandulapeter.kubrikoCreator.commands.actorTypes.ConvertToCode
import com.pandulapeter.kubrikoCreator.commands.actorTypes.CreateActorType
import com.pandulapeter.kubrikoCreator.commands.actorTypes.DeleteActorType
import com.pandulapeter.kubrikoCreator.commands.actorTypes.DeleteCustomBlock
import com.pandulapeter.kubrikoCreator.commands.actorTypes.DeleteRoutine
import com.pandulapeter.kubrikoCreator.commands.actorTypes.DeleteState
import com.pandulapeter.kubrikoCreator.commands.actorTypes.DeleteTimer
import com.pandulapeter.kubrikoCreator.commands.actorTypes.DiscardChangesMadeByHand
import com.pandulapeter.kubrikoCreator.commands.actorTypes.DiscardGeneratedFileChanges
import com.pandulapeter.kubrikoCreator.commands.actorTypes.EditBlock
import com.pandulapeter.kubrikoCreator.commands.actorTypes.EditParameter
import com.pandulapeter.kubrikoCreator.commands.actorTypes.EditProperty
import com.pandulapeter.kubrikoCreator.commands.actorTypes.FollowKotlinWords
import com.pandulapeter.kubrikoCreator.commands.actorTypes.InsertEvent
import com.pandulapeter.kubrikoCreator.commands.actorTypes.InsertWritten
import com.pandulapeter.kubrikoCreator.commands.actorTypes.MoveBlock
import com.pandulapeter.kubrikoCreator.commands.actorTypes.MoveEvent
import com.pandulapeter.kubrikoCreator.commands.actorTypes.MoveRule
import com.pandulapeter.kubrikoCreator.commands.actorTypes.MoveState
import com.pandulapeter.kubrikoCreator.commands.actorTypes.PutBlocksBack
import com.pandulapeter.kubrikoCreator.commands.actorTypes.RemoveBlock
import com.pandulapeter.kubrikoCreator.commands.actorTypes.RemoveEvent
import com.pandulapeter.kubrikoCreator.commands.actorTypes.RemoveParameter
import com.pandulapeter.kubrikoCreator.commands.actorTypes.RemoveProperty
import com.pandulapeter.kubrikoCreator.commands.actorTypes.RemoveState
import com.pandulapeter.kubrikoCreator.commands.actorTypes.RenameActorType
import com.pandulapeter.kubrikoCreator.commands.actorTypes.RenameCustomBlock
import com.pandulapeter.kubrikoCreator.commands.actorTypes.RenameRoutine
import com.pandulapeter.kubrikoCreator.commands.actorTypes.RenameState
import com.pandulapeter.kubrikoCreator.commands.actorTypes.RenameTimer
import com.pandulapeter.kubrikoCreator.commands.actorTypes.ReplaceBlocks
import com.pandulapeter.kubrikoCreator.commands.actorTypes.SetAppearance
import com.pandulapeter.kubrikoCreator.commands.actorTypes.SetCarriedActor
import com.pandulapeter.kubrikoCreator.commands.actorTypes.SetCustomBlockDetails
import com.pandulapeter.kubrikoCreator.commands.actorTypes.SetCustomBlockKotlinBody
import com.pandulapeter.kubrikoCreator.commands.actorTypes.SetEventCustomEvent
import com.pandulapeter.kubrikoCreator.commands.actorTypes.SetEventKey
import com.pandulapeter.kubrikoCreator.commands.actorTypes.SetEventOtherActorType
import com.pandulapeter.kubrikoCreator.commands.actorTypes.SetEventState
import com.pandulapeter.kubrikoCreator.commands.actorTypes.SetEventTimer
import com.pandulapeter.kubrikoCreator.commands.actorTypes.SetInteracts
import com.pandulapeter.kubrikoCreator.commands.actorTypes.SetLocalValue
import com.pandulapeter.kubrikoCreator.commands.actorTypes.SetMovement
import com.pandulapeter.kubrikoCreator.commands.actorTypes.SetOnlyParent
import com.pandulapeter.kubrikoCreator.commands.actorTypes.SetParent
import com.pandulapeter.kubrikoCreator.commands.actorTypes.SetRuleGroup
import com.pandulapeter.kubrikoCreator.commands.actorTypes.TurnIntoBlock
import com.pandulapeter.kubrikoCreator.commands.cast.CreateCastMember
import com.pandulapeter.kubrikoCreator.commands.cast.DeleteCastMember
import com.pandulapeter.kubrikoCreator.commands.cast.RenameCastMember
import com.pandulapeter.kubrikoCreator.commands.cast.SetCastMemberDetails
import com.pandulapeter.kubrikoCreator.commands.cast.SetCastMemberValue
import com.pandulapeter.kubrikoCreator.commands.code.CreateFile
import com.pandulapeter.kubrikoCreator.commands.code.DeleteFile
import com.pandulapeter.kubrikoCreator.commands.code.RenameFile
import com.pandulapeter.kubrikoCreator.commands.code.RestoreFile
import com.pandulapeter.kubrikoCreator.commands.code.WriteCode
import com.pandulapeter.kubrikoCreator.commands.conversations.DeleteConversation
import com.pandulapeter.kubrikoCreator.commands.conversations.RenameConversation
import com.pandulapeter.kubrikoCreator.commands.conversations.SetConversationDescription
import com.pandulapeter.kubrikoCreator.commands.customEvents.AddCustomEventParameter
import com.pandulapeter.kubrikoCreator.commands.customEvents.CreateCustomEvent
import com.pandulapeter.kubrikoCreator.commands.customEvents.DeleteCustomEvent
import com.pandulapeter.kubrikoCreator.commands.customEvents.EditCustomEventParameter
import com.pandulapeter.kubrikoCreator.commands.customEvents.RemoveCustomEventParameter
import com.pandulapeter.kubrikoCreator.commands.customEvents.RenameCustomEvent
import com.pandulapeter.kubrikoCreator.commands.customEvents.SetCustomEventDetails
import com.pandulapeter.kubrikoCreator.commands.folders.CreateFolder
import com.pandulapeter.kubrikoCreator.commands.folders.DeleteFolder
import com.pandulapeter.kubrikoCreator.commands.folders.FolderGroup
import com.pandulapeter.kubrikoCreator.commands.folders.MoveCustomEventToFolder
import com.pandulapeter.kubrikoCreator.commands.folders.MoveFolder
import com.pandulapeter.kubrikoCreator.commands.folders.MoveFontToFolder
import com.pandulapeter.kubrikoCreator.commands.folders.MoveSpriteToFolder
import com.pandulapeter.kubrikoCreator.commands.folders.MoveToFolder
import com.pandulapeter.kubrikoCreator.commands.folders.RelocateFolder
import com.pandulapeter.kubrikoCreator.commands.folders.RemoveEmptyFolders
import com.pandulapeter.kubrikoCreator.commands.folders.RenameFolder
import com.pandulapeter.kubrikoCreator.commands.folders.foldersOf
import com.pandulapeter.kubrikoCreator.commands.git.Commit
import com.pandulapeter.kubrikoCreator.commands.git.DiscardChanges
import com.pandulapeter.kubrikoCreator.commands.git.StartVersionControl
import com.pandulapeter.kubrikoCreator.commands.managerTypes.AddText
import com.pandulapeter.kubrikoCreator.commands.managerTypes.CreateComposable
import com.pandulapeter.kubrikoCreator.commands.managerTypes.CreateManagerType
import com.pandulapeter.kubrikoCreator.commands.managerTypes.DeleteManagerType
import com.pandulapeter.kubrikoCreator.commands.managerTypes.EditText
import com.pandulapeter.kubrikoCreator.commands.managerTypes.RemoveText
import com.pandulapeter.kubrikoCreator.commands.managerTypes.RenameManagerType
import com.pandulapeter.kubrikoCreator.commands.managerTypes.SetComposable
import com.pandulapeter.kubrikoCreator.commands.managerTypes.SetKotlinUi
import com.pandulapeter.kubrikoCreator.commands.managerTypes.SetManagerSaved
import com.pandulapeter.kubrikoCreator.commands.myBlocks.AddToMyBlocks
import com.pandulapeter.kubrikoCreator.commands.myBlocks.CallMyBlock
import com.pandulapeter.kubrikoCreator.commands.myBlocks.ChangeMyBlocks
import com.pandulapeter.kubrikoCreator.commands.myBlocks.RemoveFromMyBlocks
import com.pandulapeter.kubrikoCreator.commands.myBlocks.UpdateFromMyBlocks
import com.pandulapeter.kubrikoCreator.commands.myBlocks.UseMyBlock
import com.pandulapeter.kubrikoCreator.commands.project.OptInProject
import com.pandulapeter.kubrikoCreator.commands.project.RestoreProjectSettings
import com.pandulapeter.kubrikoCreator.commands.project.SetDefaultEntryPoint
import com.pandulapeter.kubrikoCreator.commands.project.SetDescription
import com.pandulapeter.kubrikoCreator.commands.project.SetEntryPointRole
import com.pandulapeter.kubrikoCreator.commands.project.SetProjectSettings
import com.pandulapeter.kubrikoCreator.commands.project.SetTarget
import com.pandulapeter.kubrikoCreator.commands.project.UpgradeProject
import com.pandulapeter.kubrikoCreator.commands.resources.AddResource
import com.pandulapeter.kubrikoCreator.commands.resources.CreateSprite
import com.pandulapeter.kubrikoCreator.commands.resources.DeleteResource
import com.pandulapeter.kubrikoCreator.commands.resources.DrawPixels
import com.pandulapeter.kubrikoCreator.commands.resources.EditSprite
import com.pandulapeter.kubrikoCreator.commands.resources.EditSpriteFrames
import com.pandulapeter.kubrikoCreator.commands.resources.ImportSpriteFrames
import com.pandulapeter.kubrikoCreator.commands.resources.RenameResource
import com.pandulapeter.kubrikoCreator.commands.resources.SaveSprite
import com.pandulapeter.kubrikoCreator.commands.resources.SetPalette
import com.pandulapeter.kubrikoCreator.commands.resources.SetSpriteSheet
import com.pandulapeter.kubrikoCreator.commands.scenes.ActorValueChanges
import com.pandulapeter.kubrikoCreator.commands.scenes.CreateScene
import com.pandulapeter.kubrikoCreator.commands.scenes.DeleteScene
import com.pandulapeter.kubrikoCreator.commands.scenes.DuplicateScene
import com.pandulapeter.kubrikoCreator.commands.scenes.MoveActor
import com.pandulapeter.kubrikoCreator.commands.scenes.MoveActorOrder
import com.pandulapeter.kubrikoCreator.commands.scenes.PlaceActor
import com.pandulapeter.kubrikoCreator.commands.scenes.PlaceActors
import com.pandulapeter.kubrikoCreator.commands.scenes.RemoveActor
import com.pandulapeter.kubrikoCreator.commands.scenes.RemoveActors
import com.pandulapeter.kubrikoCreator.commands.scenes.RenameScene
import com.pandulapeter.kubrikoCreator.commands.scenes.RestoreActor
import com.pandulapeter.kubrikoCreator.commands.scenes.RestoreActors
import com.pandulapeter.kubrikoCreator.commands.scenes.SetActorState
import com.pandulapeter.kubrikoCreator.commands.scenes.SetActorStateValue
import com.pandulapeter.kubrikoCreator.commands.scenes.SetActorValues
import com.pandulapeter.kubrikoCreator.commands.scenes.SetActorsState
import com.pandulapeter.kubrikoCreator.commands.scenes.SetActorsValues
import com.pandulapeter.kubrikoCreator.commands.scenes.SetSceneSettings
import com.pandulapeter.kubrikoCreator.commands.scenes.SetSceneValues
import com.pandulapeter.kubrikoCreator.commands.screenplay.AddDocumentToScreenplay
import com.pandulapeter.kubrikoCreator.commands.screenplay.AddPageImage
import com.pandulapeter.kubrikoCreator.commands.screenplay.CreateDocument
import com.pandulapeter.kubrikoCreator.commands.screenplay.CreatePage
import com.pandulapeter.kubrikoCreator.commands.screenplay.DeleteDocument
import com.pandulapeter.kubrikoCreator.commands.screenplay.DeletePage
import com.pandulapeter.kubrikoCreator.commands.screenplay.EditDocument
import com.pandulapeter.kubrikoCreator.commands.screenplay.EditPage
import com.pandulapeter.kubrikoCreator.commands.screenplay.KeepPageImages
import com.pandulapeter.kubrikoCreator.commands.screenplay.MoveDocument
import com.pandulapeter.kubrikoCreator.commands.screenplay.MovePage
import com.pandulapeter.kubrikoCreator.commands.screenplay.MovePageToDocument
import com.pandulapeter.kubrikoCreator.commands.screenplay.RemovePage
import com.pandulapeter.kubrikoCreator.commands.screenplay.RestoreDocument
import com.pandulapeter.kubrikoCreator.commands.screenplay.RestoreMarkdown
import com.pandulapeter.kubrikoCreator.commands.screenplay.RestorePage
import com.pandulapeter.kubrikoCreator.commands.screenplay.SetScreenplayReminders
import com.pandulapeter.kubrikoCreator.commands.screenplay.UnlinkMentions
import com.pandulapeter.kubrikoCreator.commands.storylines.DeleteBeat
import com.pandulapeter.kubrikoCreator.commands.storylines.RenameBeat
import com.pandulapeter.kubrikoCreator.commands.storylines.SetBeatFacts
import com.pandulapeter.kubrikoCreator.commands.storylines.SetBeatPage
import com.pandulapeter.kubrikoCreator.commands.storylines.SetBeatTexts
import com.pandulapeter.kubrikoCreator.foundation.EditorMutation
import com.pandulapeter.kubrikoCreator.myBlocks.MyBlock
import com.pandulapeter.kubrikoCreator.myBlocks.MyBlocksLibrary
import com.pandulapeter.kubrikoCreator.project.GameIdentity
import com.pandulapeter.kubrikoCreator.project.GameSettings
import com.pandulapeter.kubrikoCreator.scenes.SceneActorEntry
import com.pandulapeter.kubrikoCreator.scenes.SceneDescriptions
import com.pandulapeter.kubrikoCreator.scenes.SceneDocument
import com.pandulapeter.kubrikoCreator.sprites.SpritePalette
import com.pandulapeter.kubrikoCreator.sprites.SpriteSheet
import com.pandulapeter.kubrikoCreator.sprites.pixels.Pixel
import com.pandulapeter.kubrikoCreator.sprites.pixels.PixelImage
import com.pandulapeter.kubrikoCreator.template.GameTarget
import com.pandulapeter.kubrikoCreator.testing.FakeBlockTypeRepository
import com.pandulapeter.kubrikoCreator.testing.putCustomEvent
import com.pandulapeter.kubrikoCreator.testing.putProjectBlock
import com.pandulapeter.kubrikoCreator.testing.testDirectory
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.descriptors.elementNames
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonObject
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.minutes

/**
 * Every command that changes the project, applied to one that has something of each kind, undone, made again, and undone
 * once more: the project is as it was each time, its files byte for byte. A new command joins it here, or says in
 * [WITHOUT_UNDO] that it has none.
 */
@OptIn(EditorMutation::class)
class EveryWriteCommandTest {
    private val enemy = ActorTypeDefinition(
        name = "Enemy",
        states = listOf("wandering", "fleeing", "resting"),
        properties = listOf(PropertyDefinition.Number("speed", 3f), PropertyDefinition.Text("label", "Hi")),
        events = listOf(
            EventDefinition(EventType.EVERY_FRAME, blocks = listOf(BlockDefinition.StartTimer("spawn"), RoutineBlock.StartRoutine("patrol"), BlockDefinition.CallBlock("explode", arguments = listOf(BlockArgument.Number("strength", NumberValue.Property("speed")))), BlockDefinition.GoToScene("other"), BlockDefinition.PlaySound(SoundValue.Fixed(SOUND)), BlockDefinition.AddActor(ActorTypeValue.Fixed("Brick"))), locals = listOf(PropertyDefinition.Number("steps"))),
            EventDefinition(EventType.COLLISION, otherActorType = "Brick", state = "fleeing", blocks = listOf(BlockDefinition.RemoveOther)),
            EventDefinition(EventType.TIMER_FINISHED, timer = "spawn"),
            EventDefinition(EventType.ROUTINE, routine = "patrol"),
            EventDefinition(EventType.CUSTOM_BLOCK, name = "explode", parameters = listOf(PropertyDefinition.Number("strength"))),
            EventDefinition(
                EventType.DECIDE_STATE,
                group = "fighting",
                blocks = listOf(BlockDefinition.If(ConditionDefinition.KeyHeld(KeyValue.Fixed(KeyChoice.SPACE))), BlockDefinition.SwitchState("fleeing"), BlockDefinition.End, BlockDefinition.SwitchState("wandering")),
            ),
            EventDefinition(EventType.CUSTOM_EVENT, customEvent = "Hit"),
            EventDefinition(EventType.KEY_PRESSED, key = KeyChoice.SPACE),
        ),
    )
    private val bat = ActorTypeDefinition("Bat", parent = "Enemy", sprite = SPRITE)
    private val brick = ActorTypeDefinition("Brick")
    private val loner = ActorTypeDefinition("Loner")
    private val game = ManagerTypeDefinition(
        name = "Game",
        properties = listOf(PropertyDefinition.Number("score", 1f)),
        events = listOf(EventDefinition(EventType.CUSTOM_BLOCK, name = "half", result = CustomBlockResult.NUMBER)),
        texts = listOf(ScreenTextDefinition("Score: {score}"), ScreenTextDefinition("Two", fontFile = FONT)),
    )
    private val story = ManagerTypeDefinition("Story", events = listOf(EventDefinition(EventType.BEAT, name = "Opening", blocks = listOf(StoryBlock.GoToBeat("Closing"))), EventDefinition(EventType.BEAT, name = "Closing")))
    private val smith = CastMemberDefinition("Smith", "Enemy", title = "The old smith", portrait = SPRITE, values = listOf(PropertyDefinition.Number("speed", 9f)))
    private val wobble = EventDefinition(EventType.CUSTOM_BLOCK, name = "wobble", blocks = listOf(BlockDefinition.Log("Wobbling")))
    private val sway = EventDefinition(EventType.CUSTOM_BLOCK, name = "sway", blocks = listOf(BlockDefinition.Log("Swaying")))
    private val dance = EventDefinition(EventType.CUSTOM_BLOCK, name = "dance", blocks = listOf(BlockDefinition.CallBlock("sway"), BlockDefinition.CallBlock("wobble")))
    private val spin = EventDefinition(EventType.CUSTOM_BLOCK, name = "spin", blocks = listOf(BlockDefinition.CallBlock("wobble"), BlockDefinition.Log("Spinning")))
    private val greeting = EventDefinition(EventType.CONVERSATION, name = "Greeting", otherActorType = "Enemy", blocks = listOf(ConversationBlock.Say(Speaker.Member("Smith"), "Good day"), ConversationBlock.StartConversation("Greeting", ConversationPartner.OTHER)))
    private val sceneActors = listOf(
        SceneActorEntry("Enemy", """{"body":{"position":{"x":1.0,"y":2.0}},"speed":4.0,"label":"Boo"}""", "a"),
        SceneActorEntry("Brick", """{"body":{"position":{"x":1.0,"y":2.0}}}""", "b"),
        SceneActorEntry("Bat", """{"speed":9.0,"pace":1.0}""", "c"),
        SceneActorEntry("Enemy", """{"body":{"position":{"x":5.0,"y":6.0}},"castMember":"Smith"}""", "smith"),
    )

    /**
     * What is added to the project from elsewhere on the disk.
     */
    private val outside = testDirectory().also { directory ->
        File(directory, "import.wav").writeBytes("RIFF\u0000\u0000\u0000\u0000WAVEfmt ".toByteArray())
        listOf("frame.png", "next.png").forEach { File(directory, it).writeBytes(PixelImage(2, 2).toPng()) }
    }

    private suspend fun TestScope.project(): CommandContext {
        val root = testDirectory()
        fun file(path: String) = File(root, path).apply { parentFile.mkdirs() }
        fun resource(path: String) = file("src/commonMain/composeResources/$path")
        resource(SPRITE).writeBytes(PixelImage(4, 1).with(listOf(Pixel(0, 0, 0xFFFF0000.toInt()))).toPng())
        listOf(SOUND, MUSIC, FONT, "files/all/other.wav").forEach { resource(it).writeBytes(byteArrayOf(1, 2, 3)) }
        file("build.gradle.kts").writeText("val gameName = providers.gradleProperty(\"game.name\")\nval gameFirstScene = providers.gradleProperty(\"game.firstScene\")\n")
        file("gradle.properties").writeText(GameSettings(firstScene = "main").writtenTo(GameIdentity("My Game", "1.0.0", 1, "com.example.mygame", "", "").writtenTo("org.gradle.caching=true\n")))
        file(CAVE_PAGE).writeText("# Cave\n\nThe [Enemy](../../.kubriko/actors/Enemy.json) sleeps.\n\n![Ship](../../src/commonMain/composeResources/$SPRITE)\n\n![Cave](cave-1.png)\n")
        file("screenplay/levels/cave-1.png").writeBytes(PixelImage(1, 1).toPng())
        file(".kubriko/sprites/ships/gone.json").writeText("{}\n")
        file("notes.md").writeText("# Notes\n\n[Bats](.kubriko/actors/Bat.json).\n")
        fun existing(vararg paths: String) = paths.filter { File(root, "src/commonMain/composeResources/$it").exists() }
        return commandContext(
            blockTypes = blockTypesController(repository = FakeBlockTypeRepository(listOf(enemy, bat, brick, loner, game, story), codeLocation = GeneratedCodeLocation("src/commonMain/kotlin", "com.example"))),
            rootDirectory = root,
            scannedAudioFiles = { AudioFiles(sounds = existing(SOUND, "files/all/other.wav"), music = existing(MUSIC)) },
            spriteFiles = SpriteFiles(mapOf(SPRITE to resource(SPRITE))),
            fontFiles = FontFiles(mapOf(FONT to resource(FONT))),
            documents = listOf("notes.md"),
        ).also { context ->
            context.blockTypes!!.putCustomEvent(CustomEventDefinition("Hit", parameters = listOf(PropertyDefinition.Number("damage"))))
            context.blockTypes!!.putCustomEvent(CustomEventDefinition("Win", folder = "combat"))
            context.blockTypes!!.putProjectBlock(EventDefinition(EventType.CUSTOM_BLOCK, name = "shake"))
            context.myBlocks.apply(MyBlocksLibrary.Change(put = listOf(wobble, sway, dance, spin).map { MyBlock.of(it) }))
            context.blockTypes.putProjectBlock(EventDefinition(EventType.CUSTOM_BLOCK, name = "hop", origin = MyBlock.of(dance).origin))
            context.blockTypes.putProjectBlock(wobble.copy(description = "Wobbles more.", origin = MyBlock.of(wobble).origin))
            context.blockTypes.putProjectBlock(sway.copy(description = "Swayed less.", origin = MyBlock.of(sway.copy(description = "Swayed less.")).origin))
            context.blockTypes!!.replaceDefinitions(DefinitionKinds.CAST, put = listOf(smith))
            context.blockTypes!!.replaceDefinitions(DefinitionKinds.CONVERSATIONS, put = listOf(greeting))
            context.scenes.write("main", sceneActors)
            context.scenes.write("other", "[ ]")
            context.scenes.write("worlds/ice", "[ ]")
            context.scenes.descriptions.set("worlds/ice", "The cold one.")
            context.scenes.descriptions.set("main", "The first one.")
            context.scenes.descriptions.set("other", "The next one.")
            context.spriteFolders.refresh()
            context.spriteFolders.setSheet("ship", SpriteSheet(frameWidth = 2, frameHeight = 1, frameCount = 2, framesPerRow = 2))
            context.screenplay.refresh()
            context.blockTypes!!.createFolder(BlockTypeKind.ACTOR, "cast")
            context.spriteFolders.createFolder("ships")
            context.spriteFolders.refresh()
            CreateFolder.apply(context, CreateFolder.Input(FolderGroup.FONTS, "small"))
        }
    }

    private val invocations: List<Invocation<*>> = listOf(
        Invocation(CreateActorType, ActorTypeDefinition("Ghost")),
        Invocation(CreateActorType, ActorTypeDefinition("Ghost", folder = "far/away")),
        Invocation(RenameActorType, RenameActorType.Input("Enemy", "Foe")),
        Invocation(DeleteActorType, DeleteActorType.Input("Brick")),
        Invocation(SetAppearance, SetAppearance.Input("Enemy", shape = ActorShape.RECTANGLE, width = 12f)),
        Invocation(SetMovement, SetMovement.Input("Enemy", staysInsideScene = true)),
        Invocation(SetInteracts, SetInteracts.Input("Enemy", interacts = true)),
        Invocation(SetParent, SetParent.Input("Brick", "Enemy")),
        Invocation(SetParent, SetParent.Input("Bat", null)),
        Invocation(SetOnlyParent, SetOnlyParent.Input("Loner", true)),
        Invocation(SetDescription, SetDescription.Input("Enemy", description = "Runs.")),
        Invocation(SetDescription, SetDescription.Input(scene = "main", description = "The start.")),
        Invocation(CreatePage, CreatePage.Input("levels/castle", "# Castle\n")),
        Invocation(CreatePage, CreatePage.Input("far/away/castle", "# Castle\n")),
        Invocation(EditPage, EditPage.Input("levels/cave", "# Cave\n\nDark.\n")),
        Invocation(MovePage, MovePage.Input("levels/cave", "caves/first")),
        Invocation(AddPageImage, AddPageImage.Input("levels/cave", "The ship", sprite = SPRITE)),
        Invocation(DeletePage, DeletePage.Input("levels/cave")),
        Invocation(CreateDocument, CreateDocument.Input("more.md", "# More\n")),
        Invocation(EditDocument, EditDocument.Input("notes.md", "# Notes\n")),
        Invocation(WriteCode, WriteCode.Input("src/New.kt", "val a = 1\n", known = null)),
        Invocation(CreateFile, CreateFile.Input("src/Other.kt", "val b = 1\n")),
        Invocation(RenameFile, RenameFile.Input("gradle.properties", "other.properties")),
        Invocation(DeleteFile, DeleteFile.Input("gradle.properties")),
        Invocation(MoveDocument, MoveDocument.Input("notes.md", "docs/notes.md")),
        Invocation(DeleteDocument, DeleteDocument.Input("notes.md")),
        Invocation(AddDocumentToScreenplay, AddDocumentToScreenplay.Input("notes.md", "notes")),
        Invocation(AddDocumentToScreenplay, AddDocumentToScreenplay.Input("notes.md", "far/notes")),
        Invocation(MovePageToDocument, MovePageToDocument.Input("levels/cave", "docs/cave.md")),
        Invocation(SetScreenplayReminders, SetScreenplayReminders.Input(false)),
        Invocation(SetDefaultEntryPoint, SetDefaultEntryPoint.Input("web", "web:demo")),
        Invocation(SetEntryPointRole, SetEntryPointRole.Input("desktop:editor", isTool = true)),
        Invocation(SetProjectSettings, SetProjectSettings.Input(name = "Brick Breaker", firstScene = "other", frameRate = 30)),
        Invocation(CreateManagerType, ManagerTypeDefinition("Waves")),
        Invocation(CreateManagerType, ManagerTypeDefinition("Waves", folder = "far/away")),
        Invocation(RenameManagerType, RenameManagerType.Input("Game", "Rules")),
        Invocation(DeleteManagerType, DeleteManagerType.Input("Game")),
        Invocation(AddText, AddText.Input("Game", ScreenTextDefinition("New"), 0)),
        Invocation(EditText, EditText.Input("Game", 0, ScreenTextDefinition("Points: {score}"))),
        Invocation(RemoveText, RemoveText.Input("Game", 0)),
        Invocation(SetKotlinUi, SetKotlinUi.Input("Game", "Text(score.toString())")),
        Invocation(SetComposable, SetComposable.Input("Game", "com.example.HudUi")),
        Invocation(SetManagerSaved, SetManagerSaved.Input("Game", isSaved = true)),
        Invocation(CreateComposable, CreateComposable.Input("Game", "HudScreen")),
        Invocation(AddEvent, AddEvent.Input("Enemy", EventType.ADDED_TO_SCENE, index = 1)),
        Invocation(InsertEvent, InsertEvent.Input("Enemy", 1, EventDefinition(EventType.ROUTINE, routine = "patrol", blocks = listOf(BlockDefinition.Stop())))),
        Invocation(
            InsertWritten,
            InsertWritten.Input("Enemy", 0, 0, listOf(BlockDefinition.CallBlock("greet")), listOf(EventDefinition(EventType.CUSTOM_BLOCK, name = "greet", sentence = "Greet the player"))),
        ),
        Invocation(TurnIntoBlock, TurnIntoBlock.Input("Enemy", 0, 0, 2, "prepare")),
        Invocation(TurnIntoBlock, TurnIntoBlock.Input("Enemy", 0, 0, 1, "begin", replacesElsewhere = true)),
        Invocation(AddToMyBlocks, AddToMyBlocks.Input("shake")),
        Invocation(AddToMyBlocks, AddToMyBlocks.Input("wobble", replacing = mapOf("wobble" to AddToMyBlocks.Replacement(there = MyBlock.of(wobble).version, here = MyBlock.of(wobble.copy(description = "Wobbles more.")).version)))),
        Invocation(AddToMyBlocks, AddToMyBlocks.Input("hop", isNew = true)),
        Invocation(UseMyBlock, UseMyBlock.Input("spin")),
        Invocation(CallMyBlock, CallMyBlock.Input("Enemy", 0, "spin", index = 1)),
        Invocation(CallMyBlock, CallMyBlock.Input("Enemy", eventIndex = null, "dance")),
        Invocation(UpdateFromMyBlocks, UpdateFromMyBlocks.Input("sway", MyBlock.of(sway).version, replaced = MyBlock.of(sway.copy(description = "Swayed less.")).version)),
        Invocation(RemoveFromMyBlocks, RemoveFromMyBlocks.Input("dance")),
        Invocation(ChangeMyBlocks, MyBlocksLibrary.Change(put = listOf(MyBlock.of(dance.copy(description = "Dances."))), expected = mapOf("dance" to MyBlock.of(dance).version))),
        Invocation(PutBlocksBack, PutBlocksBack.Input("Enemy", 0, 2)),
        Invocation(PutBlocksBack, PutBlocksBack.Input("Enemy", 0, 2, everywhere = true)),
        Invocation(RemoveEvent, RemoveEvent.Input("Enemy", 3)),
        Invocation(RemoveEvent, RemoveEvent.Input("Enemy", 0)),
        Invocation(MoveEvent, MoveEvent.Input("Enemy", 0, 2)),
        Invocation(SetEventKey, SetEventKey.Input("Enemy", 7, KeyChoice.ENTER)),
        Invocation(SetEventTimer, SetEventTimer.Input("Enemy", 2, "other")),
        Invocation(RenameTimer, RenameTimer.Input("Enemy", "spawn", "appear")),
        Invocation(RenameRoutine, RenameRoutine.Input("Enemy", "patrol", "wander")),
        Invocation(DeleteTimer, DeleteTimer.Input("Enemy", "spawn")),
        Invocation(DeleteRoutine, DeleteRoutine.Input("Enemy", "patrol")),
        Invocation(AddState, AddState.Input("Enemy", "asleep", 1)),
        Invocation(RemoveState, RemoveState.Input("Enemy", "resting")),
        Invocation(MoveState, MoveState.Input("Enemy", "resting", 0)),
        Invocation(RenameState, RenameState.Input("Enemy", "fleeing", "running")),
        Invocation(DeleteState, DeleteState.Input("Enemy", "fleeing")),
        Invocation(SetEventState, SetEventState.Input("Enemy", 0, "resting")),
        Invocation(SetRuleGroup, SetRuleGroup.Input("Enemy", 5, "hurting")),
        Invocation(MoveRule, MoveRule.Input("Enemy", 5, 3, 5, 1)),
        Invocation(SetCarriedActor, SetCarriedActor.Input("Enemy", "resting", "from", "Brick")),
        Invocation(RenameCustomBlock, RenameCustomBlock.Input("Enemy", "explode", "burst")),
        Invocation(SetCustomBlockDetails, SetCustomBlockDetails.Input("Enemy", "explode", description = "Boom.")),
        Invocation(AddParameter, AddParameter.Input("Enemy", "explode", PropertyDefinition.Text("word"), 0)),
        Invocation(EditParameter, EditParameter.Input("Enemy", "explode", "strength", PropertyDefinition.Number("power", 2f))),
        Invocation(RemoveParameter, RemoveParameter.Input("Enemy", "explode", "strength")),
        Invocation(DeleteCustomBlock, DeleteCustomBlock.Input("Enemy", "explode")),
        Invocation(CreateCustomEvent, CreateCustomEvent.Input("Lose")),
        Invocation(RenameCustomEvent, RenameCustomEvent.Input("Hit", "Strike")),
        Invocation(SetCustomEventDetails, SetCustomEventDetails.Input("Hit", description = "Ouch.", hasSender = true)),
        Invocation(AddCustomEventParameter, AddCustomEventParameter.Input("Hit", PropertyDefinition.Text("word"))),
        Invocation(EditCustomEventParameter, EditCustomEventParameter.Input("Hit", "damage", PropertyDefinition.Number("harm", 1f))),
        Invocation(RemoveCustomEventParameter, RemoveCustomEventParameter.Input("Hit", "damage")),
        Invocation(DeleteCustomEvent, DeleteCustomEvent.Input("Hit")),
        Invocation(CreateCastMember, CreateCastMember.Input("Baker", "Enemy", title = "The baker")),
        Invocation(RenameCastMember, RenameCastMember.Input("Smith", "Ironsmith")),
        Invocation(SetCastMemberDetails, SetCastMemberDetails.Input("Smith", actorType = "Bat", description = "Old.")),
        Invocation(SetCastMemberValue, SetCastMemberValue.Input("Smith", "speed", PropertyDefinition.Number("speed", 1f))),
        Invocation(DeleteCastMember, DeleteCastMember.Input("Smith")),
        Invocation(RenameBeat, RenameBeat.Input("Closing", "Epilogue")),
        Invocation(SetBeatPage, SetBeatPage.Input("Opening", "levels/cave")),
        Invocation(SetBeatTexts, SetBeatTexts.Input("Opening", "It begins", "Get ready.")),
        Invocation(SetBeatFacts, SetBeatFacts.Input("Opening", emptyList())),
        Invocation(DeleteBeat, DeleteBeat.Input("Closing")),
        Invocation(RenameConversation, RenameConversation.Input("Greeting", "Welcome")),
        Invocation(SetConversationDescription, SetConversationDescription.Input("Greeting", "The first one.")),
        Invocation(DeleteConversation, DeleteConversation.Input("Greeting")),
        Invocation(SetLocalValue, SetLocalValue.Input("Enemy", 0, "steps", PropertyDefinition.Number("paces"))),
        Invocation(SetCustomBlockKotlinBody, SetCustomBlockKotlinBody.Input("Game", "half", true)),
        Invocation(SetEventOtherActorType, SetEventOtherActorType.Input("Enemy", 1, "Enemy")),
        Invocation(SetEventCustomEvent, SetEventCustomEvent.Input("Enemy", 6, "Win")),
        Invocation(AddBlock, AddBlock.Input("Enemy", 0, BlockDefinition.Stop(), 1)),
        Invocation(EditBlock, EditBlock.Input("Enemy", 0, 3, BlockDefinition.GoToScene("main"))),
        Invocation(MoveBlock, MoveBlock.Input("Enemy", 0, 0, 4)),
        Invocation(MoveBlock, MoveBlock.Input("Enemy", 0, 0, 0, 2)),
        Invocation(RemoveBlock, RemoveBlock.Input("Enemy", 0, 1)),
        Invocation(ReplaceBlocks, ReplaceBlocks.Input("Enemy", 0, 0, 2, listOf(BlockDefinition.Stop()))),
        Invocation(AddProperty, AddProperty.Input("Enemy", PropertyDefinition.Number("lives", 3f), 0)),
        Invocation(EditProperty, EditProperty.Input("Enemy", "speed", PropertyDefinition.Number("pace", 3f))),
        Invocation(EditProperty, EditProperty.Input("Enemy", "speed", PropertyDefinition.Number("speed", 8f))),
        Invocation(EditProperty, EditProperty.Input("Bat", "speed", PropertyDefinition.Number("speed", 8f))),
        Invocation(RemoveProperty, RemoveProperty.Input("Enemy", "speed")),
        Invocation(CreateFolder, CreateFolder.Input(FolderGroup.ACTOR_TYPES, "crowd")),
        Invocation(CreateFolder, CreateFolder.Input(FolderGroup.SOUNDS, "sounds/loud")),
        Invocation(RenameFolder, RenameFolder.Input(FolderGroup.PAGES, "levels", "places")),
        Invocation(MoveFolder, MoveFolder.Input(FolderGroup.SOUNDS, "sounds", "all")),
        Invocation(RelocateFolder, RelocateFolder.Input(FolderGroup.SOUNDS, "sounds", "all/effects")),
        Invocation(DeleteFolder, DeleteFolder.Input(FolderGroup.PAGES, "levels")),
        Invocation(RenameFolder, RenameFolder.Input(FolderGroup.SPRITES, "ships", "boats")),
        Invocation(DeleteFolder, DeleteFolder.Input(FolderGroup.SPRITES, "ships")),
        Invocation(DeleteFolder, DeleteFolder.Input(FolderGroup.CUSTOM_EVENTS, "combat")),
        Invocation(RenameFolder, RenameFolder.Input(FolderGroup.SCENES, "worlds", "lands")),
        Invocation(MoveToFolder, MoveToFolder.Input("Enemy", "cast")),
        Invocation(MoveSpriteToFolder, MoveSpriteToFolder.Input(SPRITE, "ships")),
        Invocation(MoveFontToFolder, MoveFontToFolder.Input(FONT, "small")),
        Invocation(MoveCustomEventToFolder, MoveCustomEventToFolder.Input("Hit", "combat")),
        Invocation(CreateScene, CreateScene.Input("third")),
        Invocation(CreateScene, CreateScene.Input("far/third")),
        Invocation(DuplicateScene, DuplicateScene.Input("other", "far/third")),
        Invocation(DeleteScene, DeleteScene.Input("other")),
        Invocation(RenameScene, RenameScene.Input("other", "third")),
        Invocation(RenameScene, RenameScene.Input("other", "far/away/third")),
        Invocation(AddResource, AddResource.Input(File(outside, "import.wav").path, "files/sounds/new.wav")),
        Invocation(AddResource, AddResource.Input(File(outside, "import.wav").path, "files/far/new.wav")),
        Invocation(RenameResource, RenameResource.Input(SPRITE, "drawable/boat.png")),
        Invocation(RenameResource, RenameResource.Input(SOUND, "files/sounds/bang.wav")),
        Invocation(RenameResource, RenameResource.Input(SOUND, "files/far/bang.wav")),
        Invocation(DeleteResource, DeleteResource.Input(SPRITE)),
        Invocation(DeleteResource, DeleteResource.Input(FONT)),
        Invocation(SetSpriteSheet, SetSpriteSheet.Input(SPRITE, null)),
        Invocation(CreateSprite, CreateSprite.Input("drawable/new.png")),
        Invocation(DrawPixels, DrawPixels.Input(SPRITE, pixels = listOf(DrawPixels.DrawnPixel(1, 0, 0xFF00FF00), DrawPixels.DrawnPixel(0, 0, 0xFF0000FF)))),
        Invocation(EditSprite, EditSprite.Input(SPRITE, EditSprite.Operation.Flip())),
        Invocation(EditSpriteFrames, EditSpriteFrames.Input(SPRITE, EditSpriteFrames.Operation.Add())),
        Invocation(SetPalette, SetPalette.Input(listOf(0xFFFF0000, 0xFF00FF00))),
        Invocation(ImportSpriteFrames, ImportSpriteFrames.Input(listOf("frame.png", "next.png").map { File(outside, it).path }, "drawable/imported.png")),
        Invocation(PlaceActor, PlaceActor.Input("main", "Brick", 1f, 2f)),
        Invocation(PlaceActors, PlaceActors.Input("main", listOf(PlaceActors.Placement("Brick", 1f, 2f), PlaceActors.Placement("Enemy", 3f, 4f)))),
        Invocation(MoveActor, MoveActor.Input("main", "a", 5f, 6f)),
        Invocation(MoveActorOrder, MoveActorOrder.Input("main", "a", 2)),
        Invocation(SetActorValues, SetActorValues.Input("main", "a", x = 3f, name = "Boss")),
        Invocation(SetActorState, SetActorState.Input("main", "a", """{"speed":1.0}""")),
        Invocation(SetActorsValues, SetActorsValues.Input("main", listOf(ActorValueChanges("a", x = 3f), ActorValueChanges("b", y = 3f)))),
        Invocation(SetActorsState, SetActorsState.Input("main", listOf(SetActorsState.ActorState("a", "{}"), SetActorsState.ActorState("b", "{}")))),
        Invocation(SetSceneSettings, SetSceneSettings.Input("main", width = 500f, music = MUSIC)),
        Invocation(SetSceneValues, SetSceneValues.Input("main", "Game", listOf(ActorValueChanges.PropertyValue("score", number = 5f)))),
        Invocation(RemoveActor, RemoveActor.Input("main", "a")),
        Invocation(RemoveActors, RemoveActors.Input("main", listOf("a", "c"))),
        Invocation(RestoreActor, RestoreActor.Input("main", 1, "Brick", "{}")),
        Invocation(RestoreActors, RestoreActors.Input("main", listOf(RestoreActors.Restored(1, "Brick", "{}"), RestoreActors.Restored(3, "Enemy", "{}")))),
        Invocation(ReplaceTypes, ReplaceTypes.Input(listOf(enemy, game).map { it.withDescription("Changed.") })),
        Invocation(ReplaceDefinitions, ReplaceDefinitions.Input(put = DefinitionSets.EMPTY.with(DefinitionKinds.CUSTOM_EVENTS, listOf(CustomEventDefinition("Hit"), CustomEventDefinition("Lose"))), delete = mapOf(DefinitionKinds.CUSTOM_EVENTS to listOf("Win")))),
        Invocation(ReplaceScenes, ReplaceScenes.Input(mapOf("main" to "[]", "other" to "[]"))),
        Invocation(ReplaceFiles, ReplaceFiles.Input(mapOf("notes.md" to null, "more.txt" to byteArrayOf(1), SpritePalette.FILE to byteArrayOf(2)))),
        Invocation(RestoreMarkdown, RestoreMarkdown.Input(mapOf(CAVE_PAGE to "# Cave\n", "notes.md" to "# Notes\n"))),
        Invocation(UnlinkMentions, UnlinkMentions.Input(mapOf(CAVE_PAGE to listOf(".kubriko/actors/Enemy.json"), "notes.md" to listOf(".kubriko/actors/Bat.json")))),
    )

    private fun CommandContext.snapshot(): Map<String, Any?> = mapOf(
        "types" to blockTypes!!.types.value,
        "custom Events" to blockTypes!!.customEvents.value,
        "the cast" to blockTypes!!.cast.value,
        "shared custom Blocks" to blockTypes!!.projectBlocks.value,
        "conversations" to blockTypes!!.model.value.conversations,
        "My Blocks" to myBlocks.refresh(),
        "folders" to FolderGroup.entries.associateWith { foldersOf(it) },
    ) + project.rootDirectory.walkTopDown().filter { it.isFile }.associate { it.relativeTo(project.rootDirectory).invariantSeparatorsPath to it.readBytes().toList() }

    @Test
    fun everyCommandIsUndoneAndMadeAgain() = runTest(timeout = 5.minutes) {
        val problems = invocations.flatMap { invocation ->
            val context = project()
            val name = "${invocation.command.name} ${invocation.input}"
            invocation.validate(context)?.let { return@flatMap listOf("$name is refused: ${it.reason} ${it.arguments}") }
            val before = context.snapshot()
            fun differencesFrom(expected: Map<String, Any?>): Set<String> {
                val found = context.snapshot()
                return (expected.keys + found.keys).filterTo(LinkedHashSet()) { found[it] != expected[it] }
            }
            val applied = invocation.apply(context)
            applied.failure?.let { return@flatMap listOf("$name failed: ${it.reason} ${it.arguments}") }
            val after = context.snapshot()
            if (after == before) return@flatMap listOf("$name changed nothing.")
            suspend fun step(step: Invocation<*>?, what: String, expected: Map<String, Any?>): Pair<Invocation<*>?, List<String>> {
                val restoring = step?.copy(isRestoring = true) ?: return null to listOf("$name has nothing for $what.")
                restoring.validate(context)?.let { return null to listOf("$what $name is refused: ${it.reason} ${it.arguments}") }
                val stepped = restoring.apply(context)
                stepped.failure?.let { return null to listOf("$what $name failed: ${it.reason} ${it.arguments}") }
                return stepped.inverse to differencesFrom(expected).map { "$what $name leaves other $it." }
            }
            val (redo, undoing) = step(applied.inverse, "undoing", before)
            if (undoing.isNotEmpty()) return@flatMap undoing
            val (undoAgain, redoing) = step(redo, "redoing", after)
            if (redoing.isNotEmpty()) return@flatMap redoing
            step(undoAgain, "undoing again", before).second
        }
        assertEquals("", problems.joinToString("\n"))
    }

    /**
     * Whatever names a folder is tried with one that isn't there, which it has to refuse, or take along when it is undone.
     */
    @Test
    fun aFolderMadeForWhatIsPutInItGoesWithIt() = runTest(timeout = 5.minutes) {
        val made = HashSet<String>()
        val problems = invocations.mapNotNull { it.inNewFolder() }.flatMap { invocation ->
            val context = project()
            fun folders() = FolderGroup.entries.associateWith { context.foldersOf(it) }
            if (invocation.validate(context) != null) return@flatMap emptyList()
            val before = folders()
            val undo = invocation.apply(context).inverse?.copy(isRestoring = true)
            if (folders() != before) made += invocation.command.name
            undo?.apply(context)
            if (folders() == before) emptyList() else listOf("Undoing ${invocation.command.name} leaves the folder made for it.")
        }
        assertEquals("", problems.joinToString("\n"))
        assertTrue(made.containsAll(listOf(CreateActorType.name, CreateManagerType.name)), "Only $made made a folder.")
    }

    @Suppress("UNCHECKED_CAST")
    @OptIn(ExperimentalSerializationApi::class)
    private fun <I> Invocation<I>.inNewFolder(): Invocation<I>? {
        (input as? BlockTypeDefinition)?.let { return copy(input = it.withFolder(NEW_FOLDER) as I) }
        val serializer = command.inputSerializer
        if ("folder" !in serializer.descriptor.elementNames) return null
        val fields = Json.encodeToJsonElement(serializer, input).jsonObject
        return copy(input = Json.decodeFromJsonElement(serializer, JsonObject(fields + ("folder" to JsonPrimitive(NEW_FOLDER)))))
    }

    /**
     * The texts, states, and definitions of the project are long here, so a step holding any of them holds [LONG_TEXT].
     */
    @Test
    fun everyStepHoldingALongTextCountsIt() = runTest(timeout = 5.minutes) {
        val problems = invocations.flatMap { invocation ->
            val context = projectOfLongTexts()
            val name = "${invocation.command.name} ${invocation.input}"
            val undo = invocation.apply(context).inverse?.copy(isRestoring = true) ?: return@flatMap listOf("$name has no undo.")
            val redo = undo.apply(context).inverse ?: return@flatMap listOf("$name has no redo.")
            listOf("undoing" to undo, "redoing" to redo).mapNotNull { (what, step) ->
                val held = Regex(LONG_TEXT).findAll(step.input.toString()).count() * LONG_TEXT.length
                "$what $name holds $held characters and counts ${step.retainedBytes} bytes.".takeIf { step.retainedBytes < held }
            }
        }
        assertEquals("", problems.joinToString("\n"))
    }

    @OptIn(EditorMutation::class)
    private suspend fun TestScope.projectOfLongTexts() = project().also { context ->
        context.blockTypes!!.types.value.forEach { context.blockTypes.put(it.withDescription(LONG_TEXT)) }
        context.blockTypes.customEvents.value.forEach { context.blockTypes.putCustomEvent(it.copy(description = LONG_TEXT)) }
        context.blockTypes.replaceDefinitions(DefinitionKinds.CAST, put = listOf(smith.copy(description = LONG_TEXT)))
        context.blockTypes.replaceDefinitions(DefinitionKinds.CONVERSATIONS, put = listOf(greeting.copy(description = LONG_TEXT)))
        context.scenes.write("main", sceneActors.map { it.copy(state = it.state.dropLast(1) + ""","note":"$LONG_TEXT"}""") })
        listOf(CAVE_PAGE, "notes.md").forEach { File(context.project.rootDirectory, it).appendText("\n$LONG_TEXT\n") }
        context.screenplay.refresh()
    }

    /**
     * The user's own tools write what Kubriko Creator would refuse to: whatever a command still makes of such a project is
     * undone and made again, since the state before it is the user's, not Creator's to judge.
     */
    @Test
    fun everyCommandIsUndoneInAProjectWrittenByHand() = runTest(timeout = 5.minutes) {
        var madeCount = 0
        val problems = invocations.flatMap { invocation ->
            val context = projectWrittenByHand()
            val name = "${invocation.command.name} ${invocation.input}"
            val executor = CommandExecutor(context, testScope())
            val before = context.snapshot()
            fun differencesFrom(expected: Map<String, Any?>): Set<String> {
                val found = context.snapshot()
                return (expected.keys + found.keys).filterTo(LinkedHashSet()) { found[it] != expected[it] }
            }
            if (executor.execute(invocation) !is CommandOutcome.Success) return@flatMap differencesFrom(before).map { "$name was refused but changed $it." }
            if (executor.history.value.undoable.isEmpty()) return@flatMap emptyList()
            madeCount++
            val after = context.snapshot()
            for (isUndo in listOf(true, false, true)) {
                val what = if (isUndo) "Undoing" else "Redoing"
                val outcome = executor.step(isUndo)
                if (outcome !is CommandOutcome.Success) return@flatMap listOf("$what $name: $outcome")
                differencesFrom(if (isUndo) before else after).ifEmpty { null }?.let { return@flatMap it.map { changed -> "$what $name leaves other $changed." } }
            }
            emptyList()
        }
        assertEquals("", problems.joinToString("\n"))
        assertTrue(madeCount > invocations.size / 2, "Only $madeCount of the ${invocations.size} commands were made.")
    }

    private suspend fun TestScope.projectWrittenByHand() = project().also { context ->
        val types = context.blockTypes!!
        val gone = listOf(PropertyDefinition.Sound("cry", "files/gone.wav"), PropertyDefinition.Music("tune", "files/gone.mp3"), PropertyDefinition.ActorType("prey", "Ghost"))
        val naming = listOf(BlockDefinition.GoToScene("nowhere"), BlockDefinition.PlaySound(SoundValue.Fixed("files/gone.wav")), BlockDefinition.AddActor(ActorTypeValue.Fixed("Ghost")), BlockDefinition.CallBlock("nothing"))
        types.put(enemy.copy(properties = enemy.properties + gone, events = enemy.events + EventDefinition(EventType.EVERY_FRAME, blocks = naming)).withDescription("Two\nlines."))
        types.put(bat.copy(sprite = "drawable/gone.png"))
        types.put(brick.copy(isOnlyParent = true))
        types.put(game.withDescription("Two\nlines."))
        types.putCustomEvent(CustomEventDefinition("Hit", parameters = listOf(PropertyDefinition.Number("damage"), PropertyDefinition.ActorType("target", "Ghost")), description = "Two\nlines."))
        types.replaceDefinitions(DefinitionKinds.CAST, put = listOf(smith.copy(portrait = "drawable/gone.png", values = listOf(PropertyDefinition.Text("speed", "fast")), description = "Two\nlines.")))
        context.scenes.write("main", SceneDocument.format(sceneActors + SceneActorEntry("Ghost", """{"speed":"fast"}""", "not an ID!")).replace(",\n", " ,\n\n    "))
        listOf("main", "other", "worlds/ice").forEach { context.scenes.descriptions.set(it, "Two\nlines.") }
        val root = context.project.rootDirectory
        File(root, "gradle.properties").appendText("game.name : My \\\n    Game\ngame.frameRate = fast\n")
        File(root, CAVE_PAGE).appendText("\n" + "x".repeat(30_001) + "\n")
        File(root, "notes.md").appendText("\n" + "x".repeat(200_001) + "\n")
        File(root, SpritePalette.FILE).apply { parentFile.mkdirs() }.writeText("red, green, and blue\n")
        context.spriteFolders.setSheet("ship", SpriteSheet(frameWidth = 3, frameHeight = 1, frameCount = 9, framesPerRow = 2))
        context.screenplay.refresh()
    }

    /**
     * Through the history, a step is dropped when what it touches isn't as it left it, which its own changes never look like.
     * So it names everything it changes, whichever way it is stepped: it would write over an edit someone else made to
     * anything it doesn't name. A Kotlin file made for the user to write on isn't named, since a change to it is no reason to
     * keep the step from being undone.
     */
    @Test
    fun everyStepIsSteppedThroughTheHistoryAndNamesWhatItChanges() = runTest(timeout = 5.minutes) {
        val problems = invocations.flatMap { invocation ->
            val context = project()
            val name = "${invocation.command.name} ${invocation.input}"
            val executor = CommandExecutor(context, testScope())
            var before = context.contents()
            fun unnamed(what: String, named: Set<CommandTarget>): List<String> {
                val after = context.contents()
                val changed = (before.keys + after.keys).filter { before[it] != after[it] }
                before = after
                return if (CommandTarget.Project in named) emptyList() else (changed - named).map { "$what $name changes $it without naming it." }
            }
            executor.execute(invocation).let { if (it !is CommandOutcome.Success) return@flatMap listOf("$name: $it") }
            val found = unnamed("Making", context.namedBy(executor.history.value.undoable.single())).toMutableList()
            for (isUndo in listOf(true, false, true)) {
                val what = if (isUndo) "Undoing" else "Redoing"
                val named = context.namedBy(executor.history.value.let { if (isUndo) it.undoable else it.redoable }.single())
                val outcome = executor.step(isUndo)
                if (outcome !is CommandOutcome.Success) return@flatMap found + "$what $name: $outcome"
                found += unnamed(what, named)
            }
            found
        }
        assertEquals("", problems.joinToString("\n"))
    }

    /**
     * What [step] names, each as [targetOfPath] names the file it is in.
     */
    private fun CommandContext.namedBy(step: HistoryEntry): Set<CommandTarget> = (step.contentHashes.keys + step.revert.targets(this) + step.reapply.targets(this)).mapTo(HashSet()) { target ->
        when (target) {
            is CommandTarget.BlockType -> CommandTarget.BlockType(target.name)
            is CommandTarget.Scene -> CommandTarget.Scene(target.name)
            is CommandTarget.Document -> targetOfPath(target.path)
            else -> target
        }
    }

    /**
     * Everything the project holds, by the target that names it.
     */
    private fun CommandContext.contents(): Map<CommandTarget, Any?> = buildMap {
        blockTypes!!.types.value.forEach { put(CommandTarget.BlockType(it.name), it) }
        put(CommandTarget.BlockType(ProjectCustomBlocks.TYPE_NAME), blockTypes.projectBlocks.value)
        put(CommandTarget.BlockType(Conversations.TYPE_NAME), blockTypes.model.value.conversations)
        blockTypes.customEvents.value.forEach { put(CommandTarget.CustomEvent(it.name), it) }
        blockTypes.cast.value.forEach { put(CommandTarget.CastMember(it.name), it) }
        project.rootDirectory.walkTopDown().filter { it.isFile }.forEach { file ->
            val path = file.relativeTo(project.rootDirectory).invariantSeparatorsPath
            if (path !in MADE_FOR_THE_USER && path != SceneDescriptions.FILE) put(targetOfPath(path), file.readBytes().toList())
        }
        scenes.descriptions.all().forEach { (scene, description) -> put(CommandTarget.SceneDescription(scene), description) }
    }

    @Test
    fun onlyWhatEveryFileFollowsIsNamedAsTheWholeProject() = runTest {
        val context = project()
        val wholesale = invocations.filter { CommandTarget.Project in it.targets(context) }.mapTo(HashSet()) { it.command.name }
        assertEquals(setOf(SetProjectSettings.name), wholesale)
        assertEquals(setOf<CommandTarget>(CommandTarget.Project), Invocation(UpgradeProject, NoInput).targets(context) + Invocation(SetTarget, SetTarget.Input(GameTarget.WEB, isOn = true)).targets(context))
        val file = Invocation(DiscardGeneratedFileChanges, DiscardGeneratedFileChanges.Input("Scenes")).targets(context).single()
        assertEquals(CommandTarget.File("src/commonMain/kotlin/com/example/generated/Scenes.kt"), file)
    }

    @Test
    fun everyWriteCommandIsHereOrHasNoUndo() {
        val writing = commandClasses().filter { WriteCommand::class.java.isAssignableFrom(it) }
        val here = (invocations.map { it.command } + WITHOUT_UNDO + INSIDE_OTHERS).mapTo(HashSet<Class<*>>()) { it.javaClass }
        assertEquals(emptyList(), writing.filter { it !in here }.map { it.simpleName }, "These have no undo tested here.")
    }

    private companion object {
        val LONG_TEXT = "long".repeat(500)
        const val SPRITE = "drawable/ship.png"
        const val SOUND = "files/sounds/hit.wav"
        const val MUSIC = "files/music/theme.mp3"
        const val FONT = "font/pixel.ttf"
        const val CAVE_PAGE = "screenplay/levels/cave.md"
        const val NEW_FOLDER = "unheard/of"

        /**
         * The Kotlin files the commands here make for the user to write on.
         */
        val MADE_FOR_THE_USER = setOf("src/commonMain/kotlin/com/example/ui/HudScreen.kt", "src/commonMain/kotlin/com/example/blocks/GameHalf.kt")

        /**
         * What only clears the history, or is about git, whose steps aren't Kubriko Creator's to undo; a target's own test
         * ([com.pandulapeter.kubrikoCreator.commands.project.TargetCommandsTest]) has the build files it needs.
         */
        val WITHOUT_UNDO = listOf<WriteCommand<*>>(ConvertToCode, DiscardChangesMadeByHand, DiscardGeneratedFileChanges, FollowKotlinWords, StartVersionControl, Commit, DiscardChanges, UpgradeProject, SetTarget, OptInProject)

        /**
         * The building blocks naming one thing at most, which the steps of the commands here are made of, or which do what one of
         * them does.
         */
        val INSIDE_OTHERS = listOf<WriteCommand<*>>(CompositeCommand, RenameInSavedGames, DeleteInSavedGames, RemoveCreatedFile, RestoreCreatedFile, RemovePage, RestorePage, KeepPageImages, RestoreDocument, RestoreFile, RemoveEmptyFolders, SaveSprite, SetActorStateValue, RescanFiles, UndoRename, FollowNames, RestoreProjectSettings, RestoreType)
    }
}
