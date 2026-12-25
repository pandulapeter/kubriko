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
import com.pandulapeter.kubrikoCreator.commands.folders.MoveCustomEventToFolder
import com.pandulapeter.kubrikoCreator.commands.folders.MoveFolder
import com.pandulapeter.kubrikoCreator.commands.folders.MoveFontToFolder
import com.pandulapeter.kubrikoCreator.commands.folders.MoveSpriteToFolder
import com.pandulapeter.kubrikoCreator.commands.folders.MoveToFolder
import com.pandulapeter.kubrikoCreator.commands.folders.RelocateFolder
import com.pandulapeter.kubrikoCreator.commands.folders.RenameFolder
import com.pandulapeter.kubrikoCreator.commands.game.ListPlayTargets
import com.pandulapeter.kubrikoCreator.commands.game.PressKeys
import com.pandulapeter.kubrikoCreator.commands.game.RunTool
import com.pandulapeter.kubrikoCreator.commands.game.StartGame
import com.pandulapeter.kubrikoCreator.commands.game.StopGame
import com.pandulapeter.kubrikoCreator.commands.game.StopTool
import com.pandulapeter.kubrikoCreator.commands.game.TakeScreenshot
import com.pandulapeter.kubrikoCreator.commands.game.Wait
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
import com.pandulapeter.kubrikoCreator.commands.myBlocks.RemoveFromMyBlocks
import com.pandulapeter.kubrikoCreator.commands.myBlocks.UpdateFromMyBlocks
import com.pandulapeter.kubrikoCreator.commands.myBlocks.UseMyBlock
import com.pandulapeter.kubrikoCreator.commands.names.Delete
import com.pandulapeter.kubrikoCreator.commands.names.FindUsages
import com.pandulapeter.kubrikoCreator.commands.names.Rename
import com.pandulapeter.kubrikoCreator.commands.project.AskUser
import com.pandulapeter.kubrikoCreator.commands.project.Build
import com.pandulapeter.kubrikoCreator.commands.project.CheckProject
import com.pandulapeter.kubrikoCreator.commands.project.GetKubrikoApi
import com.pandulapeter.kubrikoCreator.commands.project.OptInProject
import com.pandulapeter.kubrikoCreator.commands.project.Play
import com.pandulapeter.kubrikoCreator.commands.project.ReadConsole
import com.pandulapeter.kubrikoCreator.commands.project.RememberForNextTime
import com.pandulapeter.kubrikoCreator.commands.project.SetDefaultEntryPoint
import com.pandulapeter.kubrikoCreator.commands.project.SetDescription
import com.pandulapeter.kubrikoCreator.commands.project.SetEntryPointRole
import com.pandulapeter.kubrikoCreator.commands.project.SetPlan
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
import com.pandulapeter.kubrikoCreator.commands.resources.ReadSprite
import com.pandulapeter.kubrikoCreator.commands.resources.RenameResource
import com.pandulapeter.kubrikoCreator.commands.resources.SetPalette
import com.pandulapeter.kubrikoCreator.commands.resources.SetSpriteSheet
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
import com.pandulapeter.kubrikoCreator.commands.screenplay.MoveDocument
import com.pandulapeter.kubrikoCreator.commands.screenplay.MovePage
import com.pandulapeter.kubrikoCreator.commands.screenplay.SetScreenplayReminders
import com.pandulapeter.kubrikoCreator.commands.storylines.DeleteBeat
import com.pandulapeter.kubrikoCreator.commands.storylines.RenameBeat
import com.pandulapeter.kubrikoCreator.commands.storylines.SetBeatFacts
import com.pandulapeter.kubrikoCreator.commands.storylines.SetBeatPage
import com.pandulapeter.kubrikoCreator.commands.storylines.SetBeatTexts
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

/**
 * Every command of the editor; a test fails if a command exists that isn't here.
 *
 * @param alwaysLoaded The commands nearly every conversation uses, whose tools a client that defers tool schemas loads
 *   from the start, saving the model a round trip to look each one up.
 */
public class CommandRegistry(
    public val commands: List<EditorCommand<*>>,
    public val alwaysLoaded: Set<EditorCommand<*>> = emptySet(),
) {
    private val commandsByName = commands.associateBy { it.name }

    init {
        require(commandsByName.size == commands.size) { "Command names must be unique." }
        require(commands.containsAll(alwaysLoaded) && alwaysLoaded.all { it.description != null }) { "Only tools can be always loaded." }
    }

    public operator fun get(name: String): EditorCommand<*>? = commandsByName[name]

    /**
     * Why there is no command called [name], naming the ones called similarly.
     */
    internal fun missing(name: String): Rejection = SimilarNames.rejection(LookupProblem.UNKNOWN, LookupProblem.UNKNOWN_SIMILAR, name, commandsByName.keys, name)

    /**
     * The commands with a description, as agents get them.
     */
    public val tools: List<ToolDefinition> by lazy {
        commands.mapNotNull { command -> command.description?.let { toolOf(command, it, JsonSchema.of(command.inputSerializer.descriptor)) } }
    }

    /**
     * [tools] and every other command, undescribed, for the end-to-end checks, which know what they call.
     */
    public val everyCommand: List<ToolDefinition> by lazy {
        tools + commands.filter { it.description == null }.map { toolOf(it, description = "", inputSchema = buildJsonObject { put("type", "object") }) }
    }

    private fun toolOf(command: EditorCommand<*>, description: String, inputSchema: JsonObject) = ToolDefinition(
        name = command.name,
        description = description,
        inputSchema = inputSchema,
        isReadOnly = command is ReadCommand || (command is ActionCommand && command.leavesEverythingAsItWas),
        isDestructive = command is WriteCommand && command.isDestructive,
        isAlwaysLoaded = command in alwaysLoaded,
    )

    public companion object {
        public val editor: CommandRegistry = CommandRegistry(
            commands = listOf(
                Rename,
                Delete,
                FindUsages,
                ReadSprite,
                CheckProject,
                GetKubrikoApi,
                ReadConsole,
                Build,
                Play,
                ListPlayTargets,
                StartGame,
                PressKeys,
                Wait,
                TakeScreenshot,
                StopGame,
                RunTool,
                StopTool,
                CreateActorType,
                RenameActorType,
                DeleteActorType,
                ConvertToCode,
                SetAppearance,
                SetMovement,
                SetInteracts,
                SetParent,
                SetOnlyParent,
                SetDescription,
                CreatePage,
                EditPage,
                MovePage,
                AddPageImage,
                DeletePage,
                CreateDocument,
                EditDocument,
                WriteCode,
                CreateFile,
                RenameFile,
                DeleteFile,
                MoveDocument,
                DeleteDocument,
                AddDocumentToScreenplay,
                SetScreenplayReminders,
                SetDefaultEntryPoint,
                SetEntryPointRole,
                AskUser,
                RememberForNextTime,
                SetPlan,
                SetProjectSettings,
                SetTarget,
                CreateManagerType,
                RenameManagerType,
                DeleteManagerType,
                AddText,
                EditText,
                RemoveText,
                SetKotlinUi,
                SetComposable,
                SetManagerSaved,
                CreateComposable,
                AddEvent,
                InsertEvent,
                InsertWritten,
                TurnIntoBlock,
                AddToMyBlocks,
                UseMyBlock,
                CallMyBlock,
                UpdateFromMyBlocks,
                RemoveFromMyBlocks,
                PutBlocksBack,
                RemoveEvent,
                MoveEvent,
                SetEventKey,
                SetEventTimer,
                RenameTimer,
                RenameRoutine,
                DeleteTimer,
                DeleteRoutine,
                AddState,
                RemoveState,
                MoveState,
                RenameState,
                DeleteState,
                SetEventState,
                SetRuleGroup,
                MoveRule,
                SetCarriedActor,
                RenameCustomBlock,
                SetCustomBlockDetails,
                AddParameter,
                EditParameter,
                RemoveParameter,
                DeleteCustomBlock,
                CreateCustomEvent,
                RenameCustomEvent,
                SetCustomEventDetails,
                AddCustomEventParameter,
                EditCustomEventParameter,
                RemoveCustomEventParameter,
                DeleteCustomEvent,
                CreateCastMember,
                RenameCastMember,
                SetCastMemberDetails,
                SetCastMemberValue,
                DeleteCastMember,
                RenameBeat,
                SetBeatTexts,
                SetBeatPage,
                SetBeatFacts,
                DeleteBeat,
                RenameConversation,
                SetConversationDescription,
                DeleteConversation,
                SetLocalValue,
                SetCustomBlockKotlinBody,
                SetEventOtherActorType,
                SetEventCustomEvent,
                AddBlock,
                EditBlock,
                MoveBlock,
                RemoveBlock,
                ReplaceBlocks,
                AddProperty,
                EditProperty,
                RemoveProperty,
                DiscardChangesMadeByHand,
                DiscardGeneratedFileChanges,
                FollowKotlinWords,
                CreateFolder,
                RenameFolder,
                MoveFolder,
                RelocateFolder,
                DeleteFolder,
                MoveToFolder,
                MoveSpriteToFolder,
                MoveFontToFolder,
                MoveCustomEventToFolder,
                CreateScene,
                DuplicateScene,
                DeleteScene,
                RenameScene,
                AddResource,
                RenameResource,
                DeleteResource,
                SetSpriteSheet,
                CreateSprite,
                DrawPixels,
                EditSprite,
                EditSpriteFrames,
                SetPalette,
                ImportSpriteFrames,
                PlaceActor,
                PlaceActors,
                MoveActor,
                MoveActorOrder,
                SetActorValues,
                SetActorState,
                SetActorsValues,
                SetActorsState,
                SetSceneSettings,
                SetSceneValues,
                RemoveActor,
                RemoveActors,
                RestoreActor,
                RestoreActors,
                StartVersionControl,
                Commit,
                DiscardChanges,
                OptInProject,
                UpgradeProject,
            ),
            alwaysLoaded = setOf(
                CheckProject,
                StartGame,
                PressKeys,
                TakeScreenshot,
                StopGame,
                AskUser,
                SetPlan,
                RememberForNextTime,
            ),
        )

        /**
         * The system property that makes the server for outside clients offer [CommandRegistry.everyCommand].
         */
        public const val EVERY_COMMAND_PROPERTY: String = "kubriko.creator.offersEveryCommand"
    }
}
