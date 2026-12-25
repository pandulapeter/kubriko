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

import com.pandulapeter.kubrikoCreator.commands.code.CreateFile
import com.pandulapeter.kubrikoCreator.commands.code.DeleteFile
import com.pandulapeter.kubrikoCreator.commands.code.RenameFile
import com.pandulapeter.kubrikoCreator.commands.code.WriteCode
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
import kubriko.creator.generated.resources.command_add_document_to_screenplay
import kubriko.creator.generated.resources.command_add_page_image
import kubriko.creator.generated.resources.command_create_document
import kubriko.creator.generated.resources.command_create_file
import kubriko.creator.generated.resources.command_create_page
import kubriko.creator.generated.resources.command_delete_document
import kubriko.creator.generated.resources.command_delete_file
import kubriko.creator.generated.resources.command_delete_page
import kubriko.creator.generated.resources.command_edit_document
import kubriko.creator.generated.resources.command_edit_page
import kubriko.creator.generated.resources.command_move_document
import kubriko.creator.generated.resources.command_move_page
import kubriko.creator.generated.resources.command_rename_file
import kubriko.creator.generated.resources.command_set_screenplay_reminders
import kubriko.creator.generated.resources.command_write_code
import org.jetbrains.compose.resources.StringResource

/**
 * The part of [commandTitle] for the commands about the screenplay's pages, the other documents, and the code's files.
 */
internal val documentCommandTitles: Map<String, StringResource> = mapOf(
    CreatePage.name to Res.string.command_create_page,
    EditPage.name to Res.string.command_edit_page,
    MovePage.name to Res.string.command_move_page,
    AddPageImage.name to Res.string.command_add_page_image,
    DeletePage.name to Res.string.command_delete_page,
    CreateDocument.name to Res.string.command_create_document,
    CreateFile.name to Res.string.command_create_file,
    RenameFile.name to Res.string.command_rename_file,
    DeleteFile.name to Res.string.command_delete_file,
    WriteCode.name to Res.string.command_write_code,
    EditDocument.name to Res.string.command_edit_document,
    MoveDocument.name to Res.string.command_move_document,
    DeleteDocument.name to Res.string.command_delete_document,
    AddDocumentToScreenplay.name to Res.string.command_add_document_to_screenplay,
    SetScreenplayReminders.name to Res.string.command_set_screenplay_reminders,
)
