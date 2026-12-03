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
import com.pandulapeter.kubrikoCreator.commands.actorTypes.ConvertToCode
import com.pandulapeter.kubrikoCreator.commands.actorTypes.CreateActorType
import com.pandulapeter.kubrikoCreator.commands.actorTypes.DeleteActorType
import com.pandulapeter.kubrikoCreator.commands.actorTypes.DeleteCustomBlock
import com.pandulapeter.kubrikoCreator.commands.actorTypes.DeleteTimer
import com.pandulapeter.kubrikoCreator.commands.actorTypes.DiscardChangesMadeByHand
import com.pandulapeter.kubrikoCreator.commands.actorTypes.EditBlock
import com.pandulapeter.kubrikoCreator.commands.actorTypes.EditParameter
import com.pandulapeter.kubrikoCreator.commands.actorTypes.EditProperty
import com.pandulapeter.kubrikoCreator.commands.actorTypes.GetBlockCatalog
import com.pandulapeter.kubrikoCreator.commands.actorTypes.GetCodeConversion
import com.pandulapeter.kubrikoCreator.commands.actorTypes.ListActorTypes
import com.pandulapeter.kubrikoCreator.commands.actorTypes.MoveBlock
import com.pandulapeter.kubrikoCreator.commands.actorTypes.MoveEvent
import com.pandulapeter.kubrikoCreator.commands.actorTypes.ReadActorType
import com.pandulapeter.kubrikoCreator.commands.actorTypes.RemoveBlock
import com.pandulapeter.kubrikoCreator.commands.actorTypes.RemoveEvent
import com.pandulapeter.kubrikoCreator.commands.actorTypes.RemoveParameter
import com.pandulapeter.kubrikoCreator.commands.actorTypes.RemoveProperty
import com.pandulapeter.kubrikoCreator.commands.actorTypes.RenameActorType
import com.pandulapeter.kubrikoCreator.commands.actorTypes.RenameCustomBlock
import com.pandulapeter.kubrikoCreator.commands.actorTypes.RenameTimer
import com.pandulapeter.kubrikoCreator.commands.actorTypes.ReplaceBlocks
import com.pandulapeter.kubrikoCreator.commands.actorTypes.SetAppearance
import com.pandulapeter.kubrikoCreator.commands.actorTypes.SetCustomBlockDetails
import com.pandulapeter.kubrikoCreator.commands.actorTypes.SetCustomBlockKotlinBody
import com.pandulapeter.kubrikoCreator.commands.actorTypes.SetEventCustomEvent
import com.pandulapeter.kubrikoCreator.commands.actorTypes.SetEventKey
import com.pandulapeter.kubrikoCreator.commands.actorTypes.SetEventOtherActorType
import com.pandulapeter.kubrikoCreator.commands.actorTypes.SetEventTimer
import com.pandulapeter.kubrikoCreator.commands.actorTypes.SetLocalValue
import com.pandulapeter.kubrikoCreator.commands.actorTypes.SetMovement
import com.pandulapeter.kubrikoCreator.commands.actorTypes.SetOnlyParent
import com.pandulapeter.kubrikoCreator.commands.actorTypes.SetParent
import com.pandulapeter.kubrikoCreator.commands.customEvents.AddCustomEventParameter
import com.pandulapeter.kubrikoCreator.commands.customEvents.CreateCustomEvent
import com.pandulapeter.kubrikoCreator.commands.customEvents.DeleteCustomEvent
import com.pandulapeter.kubrikoCreator.commands.customEvents.EditCustomEventParameter
import com.pandulapeter.kubrikoCreator.commands.customEvents.RemoveCustomEventParameter
import com.pandulapeter.kubrikoCreator.commands.customEvents.RenameCustomEvent
import com.pandulapeter.kubrikoCreator.commands.customEvents.SetCustomEventDetails
import com.pandulapeter.kubrikoCreator.commands.folders.CreateFolder
import com.pandulapeter.kubrikoCreator.commands.folders.DeleteFolder
import com.pandulapeter.kubrikoCreator.commands.folders.MoveFolder
import com.pandulapeter.kubrikoCreator.commands.folders.MoveFontToFolder
import com.pandulapeter.kubrikoCreator.commands.folders.MoveSpriteToFolder
import com.pandulapeter.kubrikoCreator.commands.folders.MoveToFolder
import com.pandulapeter.kubrikoCreator.commands.folders.RenameFolder
import com.pandulapeter.kubrikoCreator.commands.game.ListPlayTargets
import com.pandulapeter.kubrikoCreator.commands.game.PressKeys
import com.pandulapeter.kubrikoCreator.commands.game.StartGame
import com.pandulapeter.kubrikoCreator.commands.game.StopGame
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
import com.pandulapeter.kubrikoCreator.commands.managerTypes.ListManagerTypes
import com.pandulapeter.kubrikoCreator.commands.managerTypes.ReadManagerType
import com.pandulapeter.kubrikoCreator.commands.managerTypes.RemoveText
import com.pandulapeter.kubrikoCreator.commands.managerTypes.RenameManagerType
import com.pandulapeter.kubrikoCreator.commands.managerTypes.SetComposable
import com.pandulapeter.kubrikoCreator.commands.managerTypes.SetKotlinUi
import com.pandulapeter.kubrikoCreator.commands.project.AskUser
import com.pandulapeter.kubrikoCreator.commands.project.Build
import com.pandulapeter.kubrikoCreator.commands.project.CheckChange
import com.pandulapeter.kubrikoCreator.commands.project.CheckProject
import com.pandulapeter.kubrikoCreator.commands.project.FindUsages
import com.pandulapeter.kubrikoCreator.commands.project.GetHealthChecks
import com.pandulapeter.kubrikoCreator.commands.project.GetKubrikoApi
import com.pandulapeter.kubrikoCreator.commands.project.GetProjectDigest
import com.pandulapeter.kubrikoCreator.commands.project.GetProjectOverview
import com.pandulapeter.kubrikoCreator.commands.project.GetProjectSettings
import com.pandulapeter.kubrikoCreator.commands.project.GetProjectUpgrade
import com.pandulapeter.kubrikoCreator.commands.project.GetRelations
import com.pandulapeter.kubrikoCreator.commands.project.GetTargetChange
import com.pandulapeter.kubrikoCreator.commands.project.GetVersionControlStatus
import com.pandulapeter.kubrikoCreator.commands.project.Play
import com.pandulapeter.kubrikoCreator.commands.project.ReadConsole
import com.pandulapeter.kubrikoCreator.commands.project.ReadGameNotes
import com.pandulapeter.kubrikoCreator.commands.project.RememberForNextTime
import com.pandulapeter.kubrikoCreator.commands.project.SearchProject
import com.pandulapeter.kubrikoCreator.commands.project.SetDescription
import com.pandulapeter.kubrikoCreator.commands.project.SetGameNotes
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
import com.pandulapeter.kubrikoCreator.commands.resources.ListResources
import com.pandulapeter.kubrikoCreator.commands.resources.ReadSprite
import com.pandulapeter.kubrikoCreator.commands.resources.RenameResource
import com.pandulapeter.kubrikoCreator.commands.resources.SetPalette
import com.pandulapeter.kubrikoCreator.commands.resources.SetSpriteSheet
import com.pandulapeter.kubrikoCreator.commands.scenes.CreateScene
import com.pandulapeter.kubrikoCreator.commands.scenes.DeleteScene
import com.pandulapeter.kubrikoCreator.commands.scenes.ListScenes
import com.pandulapeter.kubrikoCreator.commands.scenes.MoveActor
import com.pandulapeter.kubrikoCreator.commands.scenes.MoveActorOrder
import com.pandulapeter.kubrikoCreator.commands.scenes.PlaceActor
import com.pandulapeter.kubrikoCreator.commands.scenes.PlaceActors
import com.pandulapeter.kubrikoCreator.commands.scenes.ReadScene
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
import com.pandulapeter.kubrikoCreator.commands.screenplay.ListPages
import com.pandulapeter.kubrikoCreator.commands.screenplay.MoveDocument
import com.pandulapeter.kubrikoCreator.commands.screenplay.MovePage
import com.pandulapeter.kubrikoCreator.commands.screenplay.ReadDocuments
import com.pandulapeter.kubrikoCreator.commands.screenplay.ReadPages
import com.pandulapeter.kubrikoCreator.commands.screenplay.SetScreenplayReminders
import com.pandulapeter.kubrikoCreator.commands.screenplay.ViewPageImage

/**
 * Every command of the editor; a test fails if a command exists that isn't here.
 *
 * @param offered The commands agents get as tools: what they can't do by editing the project's files.
 * @param alwaysLoaded The commands nearly every conversation uses, whose tools a client that defers tool schemas loads
 *   from the start, saving the model a round trip to look each one up.
 */
public class CommandRegistry(
    public val commands: List<EditorCommand<*>>,
    private val offered: List<EditorCommand<*>> = commands,
    public val alwaysLoaded: Set<EditorCommand<*>> = emptySet(),
) {
    private val commandsByName = commands.associateBy { it.name }

    init {
        require(commandsByName.size == commands.size) { "Command names must be unique." }
        require(commands.containsAll(offered)) { "Only registered commands can be offered as tools." }
        require(offered.containsAll(alwaysLoaded)) { "Only tools can be always loaded." }
    }

    public operator fun get(name: String): EditorCommand<*>? = commandsByName[name]

    /**
     * Why there is no command called [name], naming the ones called similarly.
     */
    internal fun missing(name: String): Rejection = SimilarNames.rejection(LookupProblem.UNKNOWN, LookupProblem.UNKNOWN_SIMILAR, name, commandsByName.keys, name)

    public val tools: List<ToolDefinition> by lazy {
        offered.map { command ->
            ToolDefinition(
                name = command.name,
                description = command.description,
                inputSchema = JsonSchema.of(command.inputSerializer.descriptor),
                isReadOnly = command is ReadCommand || (command is ActionCommand && command.leavesEverythingAsItWas),
                readsProject = command is ReadCommand,
                isDestructive = command is WriteCommand && command.isDestructive,
                isAlwaysLoaded = command in alwaysLoaded,
            )
        }
    }

    public companion object {
        public val editor: CommandRegistry = CommandRegistry(
            commands = listOf(
                GetProjectDigest,
                GetProjectOverview,
                GetBlockCatalog,
                ListActorTypes,
                ReadActorType,
                ListManagerTypes,
                ReadManagerType,
                ListScenes,
                ListResources,
                ReadSprite,
                ReadScene,
                GetRelations,
                FindUsages,
                SearchProject,
                GetHealthChecks,
                CheckChange,
                CheckProject,
                ReadGameNotes,
                ListPages,
                ReadPages,
                ViewPageImage,
                ReadDocuments,
                GetKubrikoApi,
                ReadConsole,
                GetVersionControlStatus,
                GetProjectUpgrade,
                GetProjectSettings,
                GetTargetChange,
                GetCodeConversion,
                Build,
                Play,
                ListPlayTargets,
                StartGame,
                PressKeys,
                Wait,
                TakeScreenshot,
                StopGame,
                CreateActorType,
                RenameActorType,
                DeleteActorType,
                ConvertToCode,
                SetAppearance,
                SetMovement,
                SetParent,
                SetOnlyParent,
                SetDescription,
                SetGameNotes,
                CreatePage,
                EditPage,
                MovePage,
                AddPageImage,
                DeletePage,
                CreateDocument,
                EditDocument,
                MoveDocument,
                DeleteDocument,
                AddDocumentToScreenplay,
                SetScreenplayReminders,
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
                CreateComposable,
                AddEvent,
                RemoveEvent,
                MoveEvent,
                SetEventKey,
                SetEventTimer,
                RenameTimer,
                DeleteTimer,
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
                CreateFolder,
                RenameFolder,
                MoveFolder,
                DeleteFolder,
                MoveToFolder,
                MoveSpriteToFolder,
                MoveFontToFolder,
                CreateScene,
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
                UpgradeProject,
            ),
            offered = listOf(
                CheckProject,
                GetKubrikoApi,
                Build,
                ListPlayTargets,
                StartGame,
                PressKeys,
                Wait,
                TakeScreenshot,
                StopGame,
                ReadConsole,
                AskUser,
                SetPlan,
                RememberForNextTime,
                RenameActorType,
                RenameManagerType,
                RenameTimer,
                RenameCustomBlock,
                RenameCustomEvent,
                EditProperty,
                RenameScene,
                RenameResource,
                RenameFolder,
                MovePage,
                DeleteActorType,
                DeleteManagerType,
                DeleteTimer,
                DeleteCustomBlock,
                DeleteCustomEvent,
                RemoveProperty,
                DeleteScene,
                DeleteResource,
                DeleteFolder,
                AddPageImage,
                CreateSprite,
                ReadSprite,
                DrawPixels,
                SetSpriteSheet,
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
         * [editor] with every command offered as a tool, which the end-to-end checks drive Kubriko Creator by.
         */
        public val everyCommand: CommandRegistry by lazy { CommandRegistry(editor.commands, alwaysLoaded = editor.alwaysLoaded) }

        /**
         * The system property that makes the server for outside clients offer [everyCommand].
         */
        public const val EVERY_COMMAND_PROPERTY: String = "kubriko.creator.offersEveryCommand"
    }
}
