/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.ui

import androidx.compose.runtime.Composable
import com.pandulapeter.kubrikoCreator.commands.AssistantTurns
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
import com.pandulapeter.kubrikoCreator.commands.code.WriteCode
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
import com.pandulapeter.kubrikoCreator.commands.resources.SaveSprite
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
import kubriko.creator.generated.resources.Res
import kubriko.creator.generated.resources.command_add_block
import kubriko.creator.generated.resources.command_add_custom_event_parameter
import kubriko.creator.generated.resources.command_add_document_to_screenplay
import kubriko.creator.generated.resources.command_add_event
import kubriko.creator.generated.resources.command_add_page_image
import kubriko.creator.generated.resources.command_add_parameter
import kubriko.creator.generated.resources.command_add_property
import kubriko.creator.generated.resources.command_add_resource
import kubriko.creator.generated.resources.command_add_state
import kubriko.creator.generated.resources.command_add_text
import kubriko.creator.generated.resources.command_add_to_my_blocks
import kubriko.creator.generated.resources.command_ask_user
import kubriko.creator.generated.resources.command_build
import kubriko.creator.generated.resources.command_call_my_block
import kubriko.creator.generated.resources.command_check_project
import kubriko.creator.generated.resources.command_commit
import kubriko.creator.generated.resources.command_convert_to_code
import kubriko.creator.generated.resources.command_create_actor_type
import kubriko.creator.generated.resources.command_create_composable
import kubriko.creator.generated.resources.command_create_custom_event
import kubriko.creator.generated.resources.command_create_document
import kubriko.creator.generated.resources.command_create_folder
import kubriko.creator.generated.resources.command_create_manager_type
import kubriko.creator.generated.resources.command_create_page
import kubriko.creator.generated.resources.command_create_scene
import kubriko.creator.generated.resources.command_create_sprite
import kubriko.creator.generated.resources.command_delete
import kubriko.creator.generated.resources.command_delete_actor_type
import kubriko.creator.generated.resources.command_delete_custom_block
import kubriko.creator.generated.resources.command_delete_custom_event
import kubriko.creator.generated.resources.command_delete_document
import kubriko.creator.generated.resources.command_delete_folder
import kubriko.creator.generated.resources.command_delete_manager_type
import kubriko.creator.generated.resources.command_delete_page
import kubriko.creator.generated.resources.command_delete_resource
import kubriko.creator.generated.resources.command_delete_routine
import kubriko.creator.generated.resources.command_delete_scene
import kubriko.creator.generated.resources.command_delete_state
import kubriko.creator.generated.resources.command_delete_timer
import kubriko.creator.generated.resources.command_discard_changes
import kubriko.creator.generated.resources.command_discard_changes_made_by_hand
import kubriko.creator.generated.resources.command_discard_generated_file_changes
import kubriko.creator.generated.resources.command_draw_pixels
import kubriko.creator.generated.resources.command_duplicate_scene
import kubriko.creator.generated.resources.command_edit_block
import kubriko.creator.generated.resources.command_edit_custom_event_parameter
import kubriko.creator.generated.resources.command_edit_document
import kubriko.creator.generated.resources.command_edit_files
import kubriko.creator.generated.resources.command_edit_page
import kubriko.creator.generated.resources.command_edit_parameter
import kubriko.creator.generated.resources.command_edit_property
import kubriko.creator.generated.resources.command_edit_sprite
import kubriko.creator.generated.resources.command_edit_sprite_frames
import kubriko.creator.generated.resources.command_edit_text
import kubriko.creator.generated.resources.command_find_usages
import kubriko.creator.generated.resources.command_follow_kotlin_words
import kubriko.creator.generated.resources.command_get_kubriko_api
import kubriko.creator.generated.resources.command_import_sprite_frames
import kubriko.creator.generated.resources.command_insert_written
import kubriko.creator.generated.resources.command_list_play_targets
import kubriko.creator.generated.resources.command_move_actor
import kubriko.creator.generated.resources.command_move_actor_order
import kubriko.creator.generated.resources.command_move_block
import kubriko.creator.generated.resources.command_move_custom_event_to_folder
import kubriko.creator.generated.resources.command_move_document
import kubriko.creator.generated.resources.command_move_event
import kubriko.creator.generated.resources.command_move_folder
import kubriko.creator.generated.resources.command_move_font_to_folder
import kubriko.creator.generated.resources.command_move_page
import kubriko.creator.generated.resources.command_move_rule
import kubriko.creator.generated.resources.command_move_sprite_to_folder
import kubriko.creator.generated.resources.command_move_state
import kubriko.creator.generated.resources.command_move_to_folder
import kubriko.creator.generated.resources.command_opt_in_project
import kubriko.creator.generated.resources.command_place_actor
import kubriko.creator.generated.resources.command_place_actors
import kubriko.creator.generated.resources.command_play
import kubriko.creator.generated.resources.command_press_keys
import kubriko.creator.generated.resources.command_put_blocks_back
import kubriko.creator.generated.resources.command_read_console
import kubriko.creator.generated.resources.command_read_sprite
import kubriko.creator.generated.resources.command_remember_for_next_time
import kubriko.creator.generated.resources.command_remove_actor
import kubriko.creator.generated.resources.command_remove_actors
import kubriko.creator.generated.resources.command_remove_block
import kubriko.creator.generated.resources.command_remove_custom_event_parameter
import kubriko.creator.generated.resources.command_remove_event
import kubriko.creator.generated.resources.command_remove_from_my_blocks
import kubriko.creator.generated.resources.command_remove_parameter
import kubriko.creator.generated.resources.command_remove_property
import kubriko.creator.generated.resources.command_remove_state
import kubriko.creator.generated.resources.command_remove_text
import kubriko.creator.generated.resources.command_rename
import kubriko.creator.generated.resources.command_rename_actor_type
import kubriko.creator.generated.resources.command_rename_custom_block
import kubriko.creator.generated.resources.command_rename_custom_event
import kubriko.creator.generated.resources.command_rename_folder
import kubriko.creator.generated.resources.command_rename_manager_type
import kubriko.creator.generated.resources.command_rename_resource
import kubriko.creator.generated.resources.command_rename_routine
import kubriko.creator.generated.resources.command_rename_scene
import kubriko.creator.generated.resources.command_rename_state
import kubriko.creator.generated.resources.command_rename_timer
import kubriko.creator.generated.resources.command_replace_blocks
import kubriko.creator.generated.resources.command_restore_actor
import kubriko.creator.generated.resources.command_restore_actors
import kubriko.creator.generated.resources.command_run_tool
import kubriko.creator.generated.resources.command_save_sprite
import kubriko.creator.generated.resources.command_set_actor_state
import kubriko.creator.generated.resources.command_set_actor_values
import kubriko.creator.generated.resources.command_set_actors_state
import kubriko.creator.generated.resources.command_set_actors_values
import kubriko.creator.generated.resources.command_set_appearance
import kubriko.creator.generated.resources.command_set_carried_actor
import kubriko.creator.generated.resources.command_set_composable
import kubriko.creator.generated.resources.command_set_custom_block_details
import kubriko.creator.generated.resources.command_set_custom_block_kotlin_body
import kubriko.creator.generated.resources.command_set_custom_event_details
import kubriko.creator.generated.resources.command_set_default_entry_point
import kubriko.creator.generated.resources.command_set_description
import kubriko.creator.generated.resources.command_set_entry_point_role
import kubriko.creator.generated.resources.command_set_event_custom_event
import kubriko.creator.generated.resources.command_set_event_key
import kubriko.creator.generated.resources.command_set_event_other_actor_type
import kubriko.creator.generated.resources.command_set_event_state
import kubriko.creator.generated.resources.command_set_event_timer
import kubriko.creator.generated.resources.command_set_interacts
import kubriko.creator.generated.resources.command_set_kotlin_ui
import kubriko.creator.generated.resources.command_set_local_value
import kubriko.creator.generated.resources.command_set_movement
import kubriko.creator.generated.resources.command_set_only_parent
import kubriko.creator.generated.resources.command_set_palette
import kubriko.creator.generated.resources.command_set_parent
import kubriko.creator.generated.resources.command_set_plan
import kubriko.creator.generated.resources.command_set_project_settings
import kubriko.creator.generated.resources.command_set_rule_group
import kubriko.creator.generated.resources.command_set_scene_settings
import kubriko.creator.generated.resources.command_set_scene_values
import kubriko.creator.generated.resources.command_set_screenplay_reminders
import kubriko.creator.generated.resources.command_set_sprite_sheet
import kubriko.creator.generated.resources.command_set_target
import kubriko.creator.generated.resources.command_start_game
import kubriko.creator.generated.resources.command_start_version_control
import kubriko.creator.generated.resources.command_stop_game
import kubriko.creator.generated.resources.command_stop_tool
import kubriko.creator.generated.resources.command_take_screenshot
import kubriko.creator.generated.resources.command_turn_into_block
import kubriko.creator.generated.resources.command_update_from_my_blocks
import kubriko.creator.generated.resources.command_upgrade_project
import kubriko.creator.generated.resources.command_use_my_block
import kubriko.creator.generated.resources.command_wait
import kubriko.creator.generated.resources.command_write_code
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

/**
 * How the user interface names each command (undo and redo, the AI activity bar, a turn's changes), by its tool name.
 */
internal fun commandTitle(name: String): StringResource? = commandTitles[name] ?: storyCommandTitles[name]

/**
 * The text of [commandTitle] for the command called [name], or the name itself for one without a title.
 */
@Composable
internal fun commandTitleText(name: String) = commandTitle(name)?.let { stringResource(it) } ?: name

/**
 * The command names [commandTitle] knows.
 */
internal val commandTitleNames: Set<String> get() = commandTitles.keys

/**
 * The commands that aren't tools but that the user's own actions dispatch, or that name what an agent changed without one, so they show too.
 */
internal val userOnlyCommandNames: Set<String> = setOf(SaveSprite.name, AssistantTurns.EDIT_FILES)

private val commandTitles = mapOf(
    AddBlock.name to Res.string.command_add_block,
    AddEvent.name to Res.string.command_add_event,
    InsertEvent.name to Res.string.command_add_event,
    InsertWritten.name to Res.string.command_insert_written,
    TurnIntoBlock.name to Res.string.command_turn_into_block,
    AddToMyBlocks.name to Res.string.command_add_to_my_blocks,
    CallMyBlock.name to Res.string.command_call_my_block,
    UseMyBlock.name to Res.string.command_use_my_block,
    UpdateFromMyBlocks.name to Res.string.command_update_from_my_blocks,
    RemoveFromMyBlocks.name to Res.string.command_remove_from_my_blocks,
    PutBlocksBack.name to Res.string.command_put_blocks_back,
    AssistantTurns.EDIT_FILES to Res.string.command_edit_files,
    AddProperty.name to Res.string.command_add_property,
    CreateActorType.name to Res.string.command_create_actor_type,
    DeleteActorType.name to Res.string.command_delete_actor_type,
    ConvertToCode.name to Res.string.command_convert_to_code,
    DiscardChangesMadeByHand.name to Res.string.command_discard_changes_made_by_hand,
    DiscardGeneratedFileChanges.name to Res.string.command_discard_generated_file_changes,
    FollowKotlinWords.name to Res.string.command_follow_kotlin_words,
    EditBlock.name to Res.string.command_edit_block,
    EditProperty.name to Res.string.command_edit_property,
    MoveBlock.name to Res.string.command_move_block,
    MoveEvent.name to Res.string.command_move_event,
    RemoveBlock.name to Res.string.command_remove_block,
    ReplaceBlocks.name to Res.string.command_replace_blocks,
    RemoveEvent.name to Res.string.command_remove_event,
    RemoveProperty.name to Res.string.command_remove_property,
    RenameActorType.name to Res.string.command_rename_actor_type,
    RenameTimer.name to Res.string.command_rename_timer,
    RenameRoutine.name to Res.string.command_rename_routine,
    DeleteRoutine.name to Res.string.command_delete_routine,
    DeleteTimer.name to Res.string.command_delete_timer,
    AddState.name to Res.string.command_add_state,
    RemoveState.name to Res.string.command_remove_state,
    MoveState.name to Res.string.command_move_state,
    RenameState.name to Res.string.command_rename_state,
    DeleteState.name to Res.string.command_delete_state,
    RenameCustomBlock.name to Res.string.command_rename_custom_block,
    SetCustomBlockDetails.name to Res.string.command_set_custom_block_details,
    SetLocalValue.name to Res.string.command_set_local_value,
    SetCustomBlockKotlinBody.name to Res.string.command_set_custom_block_kotlin_body,
    AddParameter.name to Res.string.command_add_parameter,
    EditParameter.name to Res.string.command_edit_parameter,
    RemoveParameter.name to Res.string.command_remove_parameter,
    DeleteCustomBlock.name to Res.string.command_delete_custom_block,
    CreateCustomEvent.name to Res.string.command_create_custom_event,
    RenameCustomEvent.name to Res.string.command_rename_custom_event,
    SetCustomEventDetails.name to Res.string.command_set_custom_event_details,
    AddCustomEventParameter.name to Res.string.command_add_custom_event_parameter,
    EditCustomEventParameter.name to Res.string.command_edit_custom_event_parameter,
    RemoveCustomEventParameter.name to Res.string.command_remove_custom_event_parameter,
    DeleteCustomEvent.name to Res.string.command_delete_custom_event,
    SetAppearance.name to Res.string.command_set_appearance,
    SetMovement.name to Res.string.command_set_movement,
    SetInteracts.name to Res.string.command_set_interacts,
    SetEventKey.name to Res.string.command_set_event_key,
    SetEventOtherActorType.name to Res.string.command_set_event_other_actor_type,
    SetEventCustomEvent.name to Res.string.command_set_event_custom_event,
    SetEventTimer.name to Res.string.command_set_event_timer,
    SetEventState.name to Res.string.command_set_event_state,
    SetRuleGroup.name to Res.string.command_set_rule_group,
    MoveRule.name to Res.string.command_move_rule,
    SetCarriedActor.name to Res.string.command_set_carried_actor,
    SetOnlyParent.name to Res.string.command_set_only_parent,
    SetParent.name to Res.string.command_set_parent,
    CreateFolder.name to Res.string.command_create_folder,
    DeleteFolder.name to Res.string.command_delete_folder,
    MoveToFolder.name to Res.string.command_move_to_folder,
    MoveSpriteToFolder.name to Res.string.command_move_sprite_to_folder,
    MoveFontToFolder.name to Res.string.command_move_font_to_folder,
    MoveCustomEventToFolder.name to Res.string.command_move_custom_event_to_folder,
    SetSpriteSheet.name to Res.string.command_set_sprite_sheet,
    CreateSprite.name to Res.string.command_create_sprite,
    DrawPixels.name to Res.string.command_draw_pixels,
    EditSprite.name to Res.string.command_edit_sprite,
    EditSpriteFrames.name to Res.string.command_edit_sprite_frames,
    SaveSprite.name to Res.string.command_save_sprite,
    ReadSprite.name to Res.string.command_read_sprite,
    SetPalette.name to Res.string.command_set_palette,
    ImportSpriteFrames.name to Res.string.command_import_sprite_frames,
    RenameFolder.name to Res.string.command_rename_folder,
    MoveFolder.name to Res.string.command_move_folder,
    RelocateFolder.name to Res.string.command_move_folder,
    PressKeys.name to Res.string.command_press_keys,
    ListPlayTargets.name to Res.string.command_list_play_targets,
    StartGame.name to Res.string.command_start_game,
    StopGame.name to Res.string.command_stop_game,
    RunTool.name to Res.string.command_run_tool,
    StopTool.name to Res.string.command_stop_tool,
    TakeScreenshot.name to Res.string.command_take_screenshot,
    Wait.name to Res.string.command_wait,
    Commit.name to Res.string.command_commit,
    DiscardChanges.name to Res.string.command_discard_changes,
    StartVersionControl.name to Res.string.command_start_version_control,
    AddText.name to Res.string.command_add_text,
    CreateManagerType.name to Res.string.command_create_manager_type,
    DeleteManagerType.name to Res.string.command_delete_manager_type,
    EditText.name to Res.string.command_edit_text,
    RemoveText.name to Res.string.command_remove_text,
    RenameManagerType.name to Res.string.command_rename_manager_type,
    SetKotlinUi.name to Res.string.command_set_kotlin_ui,
    SetComposable.name to Res.string.command_set_composable,
    CreateComposable.name to Res.string.command_create_composable,
    Build.name to Res.string.command_build,
    Rename.name to Res.string.command_rename,
    Delete.name to Res.string.command_delete,
    FindUsages.name to Res.string.command_find_usages,
    CheckProject.name to Res.string.command_check_project,
    GetKubrikoApi.name to Res.string.command_get_kubriko_api,
    Play.name to Res.string.command_play,
    ReadConsole.name to Res.string.command_read_console,
    SetDescription.name to Res.string.command_set_description,
    CreatePage.name to Res.string.command_create_page,
    EditPage.name to Res.string.command_edit_page,
    MovePage.name to Res.string.command_move_page,
    AddPageImage.name to Res.string.command_add_page_image,
    DeletePage.name to Res.string.command_delete_page,
    CreateDocument.name to Res.string.command_create_document,
    WriteCode.name to Res.string.command_write_code,
    EditDocument.name to Res.string.command_edit_document,
    MoveDocument.name to Res.string.command_move_document,
    DeleteDocument.name to Res.string.command_delete_document,
    AddDocumentToScreenplay.name to Res.string.command_add_document_to_screenplay,
    SetScreenplayReminders.name to Res.string.command_set_screenplay_reminders,
    AskUser.name to Res.string.command_ask_user,
    RememberForNextTime.name to Res.string.command_remember_for_next_time,
    SetPlan.name to Res.string.command_set_plan,
    SetProjectSettings.name to Res.string.command_set_project_settings,
    SetTarget.name to Res.string.command_set_target,
    SetDefaultEntryPoint.name to Res.string.command_set_default_entry_point,
    SetEntryPointRole.name to Res.string.command_set_entry_point_role,
    OptInProject.name to Res.string.command_opt_in_project,
    UpgradeProject.name to Res.string.command_upgrade_project,
    CreateScene.name to Res.string.command_create_scene,
    DuplicateScene.name to Res.string.command_duplicate_scene,
    DeleteScene.name to Res.string.command_delete_scene,
    MoveActor.name to Res.string.command_move_actor,
    MoveActorOrder.name to Res.string.command_move_actor_order,
    PlaceActor.name to Res.string.command_place_actor,
    PlaceActors.name to Res.string.command_place_actors,
    RemoveActor.name to Res.string.command_remove_actor,
    RemoveActors.name to Res.string.command_remove_actors,
    RenameScene.name to Res.string.command_rename_scene,
    AddResource.name to Res.string.command_add_resource,
    RenameResource.name to Res.string.command_rename_resource,
    DeleteResource.name to Res.string.command_delete_resource,
    RestoreActor.name to Res.string.command_restore_actor,
    RestoreActors.name to Res.string.command_restore_actors,
    SetActorState.name to Res.string.command_set_actor_state,
    SetActorValues.name to Res.string.command_set_actor_values,
    SetActorsState.name to Res.string.command_set_actors_state,
    SetActorsValues.name to Res.string.command_set_actors_values,
    SetSceneSettings.name to Res.string.command_set_scene_settings,
    SetSceneValues.name to Res.string.command_set_scene_values,
)
