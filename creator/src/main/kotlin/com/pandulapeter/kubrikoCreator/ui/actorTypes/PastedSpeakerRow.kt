/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.ui.actorTypes

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.pandulapeter.kubrikoCreator.ui.components.Accent
import com.pandulapeter.kubrikoCreator.ui.components.SearchableChoiceButton
import kubriko.creator.generated.resources.Res
import kubriko.creator.generated.resources.cast_no_types
import kubriko.creator.generated.resources.ic_cast
import kubriko.creator.generated.resources.paste_page_speaker_add
import kubriko.creator.generated.resources.paste_page_speaker_added
import kubriko.creator.generated.resources.paste_page_speaker_missing
import kubriko.creator.generated.resources.paste_page_speaker_notes
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource

/**
 * Someone a pasted script calls [speaker], who isn't in the cast: what they say becomes notes, unless they join it as an Actor of a
 * type chosen among [actorTypes].
 *
 * @param actorType The type chosen, if one is.
 * @param onChosen Takes the type chosen, or null to leave what they say as notes.
 */
@Composable
internal fun PastedSpeakerRow(speaker: String, actorType: String?, actorTypes: List<String>, onChosen: (String?) -> Unit) = Row(
    modifier = Modifier.fillMaxWidth().heightIn(min = 30.dp),
    horizontalArrangement = Arrangement.spacedBy(8.dp),
    verticalAlignment = Alignment.CenterVertically,
) {
    Icon(modifier = Modifier.size(14.dp), painter = painterResource(Res.drawable.ic_cast), contentDescription = null, tint = Accent.CAST.color)
    Text(
        modifier = Modifier.weight(1f, fill = false),
        text = stringResource(if (actorType == null) Res.string.paste_page_speaker_missing else Res.string.paste_page_speaker_added, speaker),
        style = MaterialTheme.typography.bodyMedium,
    )
    val asNotes = stringResource(Res.string.paste_page_speaker_notes)
    SearchableChoiceButton(
        label = actorType ?: stringResource(Res.string.paste_page_speaker_add),
        options = if (actorType == null) actorTypes else listOf(null) + actorTypes,
        optionText = { it ?: asNotes },
        onSelected = onChosen,
        hint = if (actorTypes.isEmpty()) stringResource(Res.string.cast_no_types) else null,
    )
}
