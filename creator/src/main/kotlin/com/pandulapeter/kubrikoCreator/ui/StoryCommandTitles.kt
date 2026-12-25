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

import com.pandulapeter.kubrikoCreator.commands.cast.CreateCastMember
import com.pandulapeter.kubrikoCreator.commands.cast.DeleteCastMember
import com.pandulapeter.kubrikoCreator.commands.cast.RenameCastMember
import com.pandulapeter.kubrikoCreator.commands.cast.SetCastMemberDetails
import com.pandulapeter.kubrikoCreator.commands.cast.SetCastMemberValue
import com.pandulapeter.kubrikoCreator.commands.conversations.DeleteConversation
import com.pandulapeter.kubrikoCreator.commands.conversations.RenameConversation
import com.pandulapeter.kubrikoCreator.commands.conversations.SetConversationDescription
import com.pandulapeter.kubrikoCreator.commands.managerTypes.SetManagerSaved
import com.pandulapeter.kubrikoCreator.commands.storylines.DeleteBeat
import com.pandulapeter.kubrikoCreator.commands.storylines.RenameBeat
import com.pandulapeter.kubrikoCreator.commands.storylines.SetBeatFacts
import com.pandulapeter.kubrikoCreator.commands.storylines.SetBeatPage
import com.pandulapeter.kubrikoCreator.commands.storylines.SetBeatTexts
import kubriko.creator.generated.resources.Res
import kubriko.creator.generated.resources.command_create_cast_member
import kubriko.creator.generated.resources.command_delete_beat
import kubriko.creator.generated.resources.command_delete_cast_member
import kubriko.creator.generated.resources.command_delete_conversation
import kubriko.creator.generated.resources.command_rename_beat
import kubriko.creator.generated.resources.command_rename_cast_member
import kubriko.creator.generated.resources.command_rename_conversation
import kubriko.creator.generated.resources.command_set_beat_facts
import kubriko.creator.generated.resources.command_set_beat_page
import kubriko.creator.generated.resources.command_set_beat_texts
import kubriko.creator.generated.resources.command_set_cast_member_details
import kubriko.creator.generated.resources.command_set_cast_member_value
import kubriko.creator.generated.resources.command_set_conversation_description
import kubriko.creator.generated.resources.command_set_manager_saved
import org.jetbrains.compose.resources.StringResource

/**
 * The titles of the commands about the story: its cast, conversations, and storylines, and what of it is saved.
 */
internal val storyCommandTitles: Map<String, StringResource> = mapOf(
    CreateCastMember.name to Res.string.command_create_cast_member,
    RenameCastMember.name to Res.string.command_rename_cast_member,
    SetCastMemberDetails.name to Res.string.command_set_cast_member_details,
    SetCastMemberValue.name to Res.string.command_set_cast_member_value,
    DeleteCastMember.name to Res.string.command_delete_cast_member,
    RenameBeat.name to Res.string.command_rename_beat,
    SetBeatPage.name to Res.string.command_set_beat_page,
    SetBeatTexts.name to Res.string.command_set_beat_texts,
    SetBeatFacts.name to Res.string.command_set_beat_facts,
    DeleteBeat.name to Res.string.command_delete_beat,
    RenameConversation.name to Res.string.command_rename_conversation,
    SetConversationDescription.name to Res.string.command_set_conversation_description,
    DeleteConversation.name to Res.string.command_delete_conversation,
    SetManagerSaved.name to Res.string.command_set_manager_saved,
)
