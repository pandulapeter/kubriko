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

import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.pandulapeter.kubrikoCreator.commands.Rejection
import com.pandulapeter.kubrikoCreator.ui.components.Accent
import com.pandulapeter.kubrikoCreator.ui.components.NewNameField
import kubriko.creator.generated.resources.Res
import kubriko.creator.generated.resources.action_add
import kubriko.creator.generated.resources.action_rename
import kubriko.creator.generated.resources.ic_file
import kubriko.creator.generated.resources.new_document_hint
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.StringResource

/**
 * The name of a document, or of a file with another [placeholder] and [icon], being typed at [depth], looking like its row (at
 * the headers' level while [isTopLevel]). [onName] says why a name can't be used, or null once it is used, which ends the
 * [naming], at the row [rowKeyOf] names.
 */
@Composable
internal fun SidebarFileNameField(
    depth: Int,
    isTopLevel: Boolean,
    rowKeyOf: (String) -> String,
    onName: (String) -> Rejection?,
    naming: SidebarNamingState,
    modifier: Modifier = Modifier,
    initialName: String = "",
    placeholder: StringResource = Res.string.new_document_hint,
    icon: DrawableResource = Res.drawable.ic_file,
) = Box(modifier) {
    NewNameField(
        placeholder = placeholder,
        initialName = initialName,
        indent = (if (isTopLevel) SIDEBAR_HEADER_START + (SIDEBAR_HEADER_ICON - 16.dp) / 2 else SIDEBAR_ROW_START) + SIDEBAR_INDENT * depth,
        confirmLabel = if (initialName.isEmpty()) Res.string.action_add else Res.string.action_rename,
        icon = icon,
        iconTint = Accent.CODE.color,
        onCreate = { name -> onName(name).also { if (it == null) naming.finish(rowKeyOf(name)) }?.toFieldError() },
        onCancel = { naming.finish(null) },
    )
}
