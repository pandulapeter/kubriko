/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.ui.cast

import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import com.pandulapeter.kubrikoCreator.actors.ActorTypeDefinition
import com.pandulapeter.kubrikoCreator.actors.ActorTypeFamily
import com.pandulapeter.kubrikoCreator.actors.AudioFiles
import com.pandulapeter.kubrikoCreator.actors.BlockTypeDefinition
import com.pandulapeter.kubrikoCreator.actors.CastMemberDefinition
import com.pandulapeter.kubrikoCreator.commands.Invocation
import com.pandulapeter.kubrikoCreator.commands.Rejection
import com.pandulapeter.kubrikoCreator.commands.cast.CreateCastMember
import com.pandulapeter.kubrikoCreator.commands.cast.DeleteCastMember
import com.pandulapeter.kubrikoCreator.commands.cast.RenameCastMember
import com.pandulapeter.kubrikoCreator.context.RelationSubject
import com.pandulapeter.kubrikoCreator.ui.NamedItem
import com.pandulapeter.kubrikoCreator.ui.NamedItemList
import com.pandulapeter.kubrikoCreator.ui.NamedItemTexts
import com.pandulapeter.kubrikoCreator.ui.ProjectVocabulary
import com.pandulapeter.kubrikoCreator.ui.actorTypes.ReferenceChoices
import com.pandulapeter.kubrikoCreator.ui.actorTypes.SpriteChoices
import com.pandulapeter.kubrikoCreator.ui.components.IconActionButton
import com.pandulapeter.kubrikoCreator.ui.components.PanelLayout
import com.pandulapeter.kubrikoCreator.ui.components.PanelRow
import com.pandulapeter.kubrikoCreator.ui.components.PanelSplitter
import com.pandulapeter.kubrikoCreator.ui.components.PanelWidths.Panel
import com.pandulapeter.kubrikoCreator.ui.components.SearchableChoiceButton
import com.pandulapeter.kubrikoCreator.ui.components.rememberPanelWidth
import com.pandulapeter.kubrikoCreator.ui.components.sidePanel
import com.pandulapeter.kubrikoCreator.ui.freeNameAmong
import com.pandulapeter.kubrikoCreator.ui.toFieldError
import com.pandulapeter.kubrikoCreator.workspace.Reveal
import com.pandulapeter.kubrikoCreator.workspace.RevealedPlace
import kubriko.creator.generated.resources.Res
import kubriko.creator.generated.resources.action_delete_cast_member
import kubriko.creator.generated.resources.action_new_cast_member
import kubriko.creator.generated.resources.cast
import kubriko.creator.generated.resources.cast_member_name_placeholder
import kubriko.creator.generated.resources.cast_no_types
import kubriko.creator.generated.resources.cast_none
import kubriko.creator.generated.resources.ic_add
import kubriko.creator.generated.resources.ic_cast
import org.jetbrains.compose.resources.stringResource

/**
 * The project's cast, master and detail: the members' names on the left, the one chosen on the right ([CastMemberDetails]).
 *
 * @param vocabulary The cast, and the custom Events, whose names a new member can't take.
 * @param types Every Actor type and Manager type, for what the members are of and the names a new one can't take.
 * @param sprites The images a member's portrait can be.
 * @param onCommand Applies a command, calling its `onSuccess` unless it is rejected.
 * @param onCommandIfValid Applies a command unless it is rejected, returning why it was.
 * @param panelLayout The list's width, which the user drags at its edge.
 * @param onTypeSelected Opens the editor of the type of the given name.
 * @param revealed The place the user or the AI went to, which chooses the member shown when it names one.
 */
@Composable
internal fun CastEditor(
    vocabulary: ProjectVocabulary,
    types: List<BlockTypeDefinition>,
    sprites: SpriteChoices,
    audioFiles: AudioFiles?,
    sceneNames: List<String>,
    onCommand: (Invocation<*>, onSuccess: () -> Unit) -> Unit,
    onCommandIfValid: (Invocation<*>) -> Rejection?,
    panelLayout: PanelLayout,
    onTypeSelected: (String) -> Unit,
    modifier: Modifier = Modifier,
    revealed: Reveal? = null,
) = BoxWithConstraints(modifier) {
    val cast = remember(vocabulary.cast) { vocabulary.cast.sortedBy { it.name } }
    var selected by rememberSaveable { mutableStateOf<String?>(null) }
    LaunchedEffect(revealed) {
        (revealed?.place as? RevealedPlace.CastMember)?.let { selected = it.name }
    }
    val shown = shownCastMember(cast, selected)
    val onRename = { name: String, newName: String ->
        val rejection = onCommandIfValid(Invocation(RenameCastMember, RenameCastMember.Input(name, newName)))
        // The one shown stays so, also when it was only the first by name and the new name comes before it.
        if (rejection == null) selected = if (shown?.name == name) newName else shown?.name
        rejection?.toFieldError()
    }
    val actorTypes = remember(types) { types.filterIsInstance<ActorTypeDefinition>() }
    val family = remember(actorTypes, cast) { ActorTypeFamily(actorTypes, cast) }
    val typeChoices = remember(actorTypes) { typesOfCast(actorTypes) }
    val listWidth = rememberPanelWidth(Panel.CAST, panelLayout)
    val row = PanelRow(maxWidth, panelsInRow = 1)
    Row(Modifier.fillMaxSize()) {
        NamedItemList(
            modifier = Modifier.sidePanel(listWidth.widthIn(row)),
            items = remember(cast) { cast.map { NamedItem(it.name, it.description ?: it.actorType.ifEmpty { null }) } },
            icon = Res.drawable.ic_cast,
            texts = LIST_TEXTS,
            selected = shown?.name,
            subjectOf = RelationSubject::CastMember,
            onSelected = { selected = it },
            onRename = onRename,
            onDelete = { onCommand(Invocation(DeleteCastMember, DeleteCastMember.Input(it))) {} },
        ) { onMade ->
            NewCastMemberButton(typeChoices) { actorType ->
                val name = freeNameAmong(types.map { it.name } + vocabulary.customEvents.map { it.name } + cast.map { it.name }, base = "NewMember")
                onCommand(Invocation(CreateCastMember, CreateCastMember.Input(name, actorType))) {
                    selected = name
                    onMade(name)
                }
            }
        }
        PanelSplitter(listWidth, row)
        if (shown != null) {
            CastMemberDetails(
                modifier = Modifier.weight(1f).fillMaxHeight().verticalScroll(rememberScrollState()),
                member = shown,
                properties = remember(shown, family) { memberProperties(shown, family) },
                typeChoices = typeChoices,
                sprites = sprites,
                choices = remember(family, audioFiles, sceneNames) { ReferenceChoices(actorTypes.map { it.name } + cast.map { it.name }, audioFiles, sceneNames) },
                onCommand = onCommand,
                onRename = { onRename(shown.name, it) },
                onTypeSelected = onTypeSelected,
            )
        }
    }
}

/**
 * Adds a member of the cast of the Actor type chosen from its list, which is what it can't do without.
 */
@Composable
private fun NewCastMemberButton(
    actorTypeNames: List<String>,
    onSelected: (String) -> Unit,
) = SearchableChoiceButton(
    label = stringResource(Res.string.action_new_cast_member),
    options = actorTypeNames,
    optionText = { it },
    onSelected = onSelected,
    hint = if (actorTypeNames.isEmpty()) stringResource(Res.string.cast_no_types) else null,
    face = { onClick -> IconActionButton(icon = Res.drawable.ic_add, label = Res.string.action_new_cast_member, onClick = onClick) },
)

/**
 * The member the editor shows: [selected] while it exists, otherwise the first of [cast] by name.
 */
internal fun shownCastMember(cast: List<CastMemberDefinition>, selected: String?) = cast.firstOrNull { it.name == selected } ?: cast.minByOrNull { it.name }

/**
 * The names of [actorTypes] a member of the cast can be of: those that have Actors.
 */
internal fun typesOfCast(actorTypes: List<ActorTypeDefinition>): List<String> = actorTypes.filterNot { it.isOnlyParent }.map { it.name }.sorted()

private val LIST_TEXTS = NamedItemTexts(
    title = Res.string.cast,
    none = Res.string.cast_none,
    namePlaceholder = Res.string.cast_member_name_placeholder,
    delete = Res.string.action_delete_cast_member,
)
