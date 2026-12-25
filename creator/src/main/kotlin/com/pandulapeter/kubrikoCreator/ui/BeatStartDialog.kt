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

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.pandulapeter.kubrikoCreator.actors.ManagerTypeDefinition
import com.pandulapeter.kubrikoCreator.actors.PropertyDefinition
import com.pandulapeter.kubrikoCreator.actors.StoryFacts
import com.pandulapeter.kubrikoCreator.ui.actorTypes.InitialValueField
import com.pandulapeter.kubrikoCreator.ui.actorTypes.ReferenceChoices
import com.pandulapeter.kubrikoCreator.ui.components.CreatorDialog
import kubriko.creator.generated.resources.Res
import kubriko.creator.generated.resources.action_cancel
import kubriko.creator.generated.resources.action_play
import kubriko.creator.generated.resources.action_work_out_facts
import kubriko.creator.generated.resources.beat_start_message
import kubriko.creator.generated.resources.beat_start_title
import kubriko.creator.generated.resources.beat_start_unknown
import org.jetbrains.compose.resources.stringResource

/**
 * The facts of [storyline] the game starts with when it is played from its beat called [beat], as the beat has them or as they
 * follow from the beats before it, each to be changed first.
 *
 * @param onPlay Plays it, with the facts the beat keeps from now on: null where they are just what follows.
 */
@Composable
internal fun BeatStartDialog(
    beat: String,
    storyline: ManagerTypeDefinition,
    choices: ReferenceChoices,
    onPlay: (List<PropertyDefinition>?) -> Unit,
    onDismiss: () -> Unit,
) {
    val workedOut = remember(beat, storyline) { StoryFacts.before(beat, storyline) }
    var facts by remember(beat, storyline) { mutableStateOf(StoryFacts.at(beat, storyline).facts) }
    CreatorDialog(
        title = stringResource(Res.string.beat_start_title, beat),
        maxWidth = 560.dp,
        onDismiss = onDismiss,
        text = {
            Column(
                modifier = Modifier.heightIn(max = 480.dp).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text(stringResource(Res.string.beat_start_message))
                if (workedOut.unknownBeats.isNotEmpty()) {
                    Text(text = stringResource(Res.string.beat_start_unknown, workedOut.unknownBeats.joinToString()), color = MaterialTheme.colorScheme.tertiary)
                }
                facts.forEachIndexed { index, fact ->
                    key(fact.name) {
                        Column(modifier = Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(text = fact.name, style = MaterialTheme.typography.bodyMedium)
                            InitialValueField(fact, choices, onChange = { changed -> facts = facts.toMutableList().apply { set(index, changed) } })
                        }
                    }
                }
            }
        },
        confirmButton = { Button(onClick = { onPlay(facts.takeIf { it != workedOut.facts }) }) { Text(stringResource(Res.string.action_play)) } },
        dismissButton = {
            Row {
                if (facts != workedOut.facts) TextButton(onClick = { facts = workedOut.facts }) { Text(stringResource(Res.string.action_work_out_facts)) }
                TextButton(onClick = onDismiss) { Text(stringResource(Res.string.action_cancel)) }
            }
        },
    )
}
