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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.pandulapeter.kubrikoCreator.actors.ManagerTypeDefinition
import com.pandulapeter.kubrikoCreator.actors.StoryFacts
import com.pandulapeter.kubrikoCreator.ui.actorTypes.InitialValueField
import com.pandulapeter.kubrikoCreator.ui.actorTypes.InitialValueWording
import com.pandulapeter.kubrikoCreator.ui.actorTypes.ReferenceChoices
import com.pandulapeter.kubrikoCreator.ui.actorTypes.isMissingChoice
import com.pandulapeter.kubrikoCreator.ui.actorTypes.missingChoiceLabel
import com.pandulapeter.kubrikoCreator.ui.components.CreatorDialog
import com.pandulapeter.kubrikoCreator.ui.components.SearchableChoiceButton
import kubriko.creator.generated.resources.Res
import kubriko.creator.generated.resources.action_cancel
import kubriko.creator.generated.resources.action_play
import kubriko.creator.generated.resources.action_work_out_facts
import kubriko.creator.generated.resources.beat_start_facts
import kubriko.creator.generated.resources.beat_start_facts_description
import kubriko.creator.generated.resources.beat_start_first_scene
import kubriko.creator.generated.resources.beat_start_first_scene_named
import kubriko.creator.generated.resources.beat_start_message
import kubriko.creator.generated.resources.beat_start_scene
import kubriko.creator.generated.resources.beat_start_title
import kubriko.creator.generated.resources.beat_start_unknown
import kubriko.creator.generated.resources.ic_warning
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource

/**
 * How the game starts when it is played from the beat of [storyline] called [beat]: the Scene, and the facts of the storyline, as the
 * beat has them or as they follow from the beats before it, each to be changed first.
 *
 * @param firstScene The Scene the game starts with otherwise, or null while that isn't known.
 * @param onPlay Plays it, with what the beat keeps from now on.
 */
@Composable
internal fun BeatStartDialog(
    beat: String,
    storyline: ManagerTypeDefinition,
    choices: ReferenceChoices,
    firstScene: String?,
    onPlay: (BeatStart) -> Unit,
    onDismiss: () -> Unit,
) {
    var changes by remember(beat) { mutableStateOf(BeatStartChanges()) }
    val workedOut = remember(beat, storyline) { StoryFacts.before(beat, storyline) }
    val facts = remember(beat, storyline, changes) { changes.factsAt(beat, storyline) }
    val scene = changes.sceneAt(beat, storyline).orEmpty()
    CreatorDialog(
        title = stringResource(Res.string.beat_start_title, beat),
        maxWidth = 560.dp,
        onDismiss = onDismiss,
        isTextScrolled = false,
        text = {
            Column(
                modifier = Modifier.heightIn(max = 480.dp).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text(stringResource(Res.string.beat_start_message))
                StartingSceneRow(scene, choices.sceneNames, firstScene, onSelected = { changes = changes.withScene(it) })
                if (facts.isNotEmpty()) {
                    FactsHeader()
                    if (workedOut.unknownBeats.isNotEmpty()) UnknownFactsNote(workedOut.unknownBeats)
                    facts.forEach { fact ->
                        key(fact.name) {
                            Column(modifier = Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text(text = fact.name, style = MaterialTheme.typography.bodyMedium)
                                InitialValueField(fact, choices, onChange = { changes = changes.withFact(it) }, wording = InitialValueWording.AT_BEAT)
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(onClick = { onPlay(changes.startAt(beat, storyline)) }, enabled = !isMissingChoice(scene, choices.sceneNames)) { Text(stringResource(Res.string.action_play)) }
        },
        dismissButton = {
            Row {
                if (facts != workedOut.facts) TextButton(onClick = { changes = changes.workedOutAgain() }) { Text(stringResource(Res.string.action_work_out_facts)) }
                TextButton(onClick = onDismiss) { Text(stringResource(Res.string.action_cancel)) }
            }
        },
    )
}

/**
 * The choice of the Scene the game starts in, whose first option, empty, is the game's own first one.
 */
@Composable
private fun StartingSceneRow(
    scene: String,
    sceneNames: List<String>?,
    firstScene: String?,
    onSelected: (String) -> Unit,
) = Row(
    horizontalArrangement = Arrangement.spacedBy(12.dp),
    verticalAlignment = Alignment.CenterVertically,
) {
    val firstText = if (firstScene == null) stringResource(Res.string.beat_start_first_scene) else stringResource(Res.string.beat_start_first_scene_named, firstScene)
    Text(text = stringResource(Res.string.beat_start_scene), style = MaterialTheme.typography.bodyMedium)
    SearchableChoiceButton(
        label = if (isMissingChoice(scene, sceneNames)) missingChoiceLabel(scene) else scene.ifEmpty { firstText },
        options = listOf("") + sceneNames.orEmpty(),
        optionText = { it.ifEmpty { firstText } },
        onSelected = onSelected,
        isMissing = isMissingChoice(scene, sceneNames),
    )
}

@Composable
private fun FactsHeader() = Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
    Text(text = stringResource(Res.string.beat_start_facts), style = MaterialTheme.typography.titleSmall)
    Text(text = stringResource(Res.string.beat_start_facts_description), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

@Composable
private fun UnknownFactsNote(beats: List<String>) = Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
    Icon(modifier = Modifier.size(16.dp), painter = painterResource(Res.drawable.ic_warning), contentDescription = null, tint = MaterialTheme.colorScheme.tertiary)
    Text(text = stringResource(Res.string.beat_start_unknown, beats.joinToString()), style = MaterialTheme.typography.bodySmall)
}
