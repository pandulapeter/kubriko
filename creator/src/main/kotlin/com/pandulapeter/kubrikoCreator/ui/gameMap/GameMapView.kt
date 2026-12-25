/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.ui.gameMap

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyGridScope
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.pandulapeter.kubrikoCreator.actors.KotlinWord
import com.pandulapeter.kubrikoCreator.context.HealthFinding
import com.pandulapeter.kubrikoCreator.context.PageSummary
import com.pandulapeter.kubrikoCreator.context.ProjectDigest
import com.pandulapeter.kubrikoCreator.context.RelationSubject
import com.pandulapeter.kubrikoCreator.ui.HealthFindingPlace
import com.pandulapeter.kubrikoCreator.ui.components.Accent
import com.pandulapeter.kubrikoCreator.ui.components.AccentIcon
import com.pandulapeter.kubrikoCreator.ui.components.LocalIsAiEnabled
import kubriko.creator.generated.resources.Res
import kubriko.creator.generated.resources.block_property_of_manager
import kubriko.creator.generated.resources.custom_block_of_type
import kubriko.creator.generated.resources.game_map_actor_types
import kubriko.creator.generated.resources.game_map_empty
import kubriko.creator.generated.resources.game_map_hint
import kubriko.creator.generated.resources.game_map_hint_ai
import kubriko.creator.generated.resources.game_map_inherits_from
import kubriko.creator.generated.resources.game_map_manager_types
import kubriko.creator.generated.resources.game_map_no_description
import kubriko.creator.generated.resources.game_map_page_title
import kubriko.creator.generated.resources.game_map_pages
import kubriko.creator.generated.resources.game_map_places
import kubriko.creator.generated.resources.game_map_scenes
import kubriko.creator.generated.resources.game_map_title
import kubriko.creator.generated.resources.ic_actor_type
import kubriko.creator.generated.resources.ic_manager_type
import kubriko.creator.generated.resources.ic_map
import kubriko.creator.generated.resources.ic_page
import kubriko.creator.generated.resources.ic_scene
import kubriko.creator.generated.resources.routine_of_type
import kubriko.creator.generated.resources.state_of_type
import kubriko.creator.generated.resources.timer_of_type
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

/**
 * The map of the game: the digest every conversation with the assistant starts from too, shown to the user, with each type
 * and Scene opening on a click, in as many columns as there is room for.
 *
 * @param digest The digest of the open project, or null while it is worked out.
 * @param findings What about the game is wrong or worth a look, shown first.
 * @param pages The screenplay's pages, listed first, since they are the game's design.
 * @param onPageSelected Opens a page.
 * @param onFindingSelected Goes to where a finding is.
 * @param onFindingOwnerSelected Opens what findings are about.
 * @param scroll Where it is scrolled to.
 */
@Composable
internal fun GameMapView(
    digest: ProjectDigest?,
    onTypeSelected: (String) -> Unit,
    onSceneSelected: (String) -> Unit,
    modifier: Modifier = Modifier,
    findings: List<HealthFinding> = emptyList(),
    pages: List<PageSummary> = emptyList(),
    onPageSelected: (String) -> Unit = {},
    onFindingSelected: (HealthFinding) -> Unit = {},
    onFindingOwnerSelected: (HealthFindingPlace) -> Unit = {},
    scroll: LazyGridState = rememberLazyGridState(),
) {
    val references = remember(digest) { digest?.let(::referencesByOwner).orEmpty() }
    val managerTypes = remember(digest) { digest?.managerTypes.orEmpty().mapTo(HashSet()) { it.name } }
    val problems = remember(findings, managerTypes) { healthGroupsOf(findings.filter { it.isProblem }, managerTypes) }
    val hints = remember(findings, managerTypes) { healthGroupsOf(findings.filterNot { it.isProblem }, managerTypes) }
    val healthExpansion = remember { HealthSectionExpansion() }
    LazyVerticalGrid(
        modifier = modifier,
        state = scroll,
        columns = GridCells.Adaptive(minSize = COLUMN_WIDTH),
        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        fullWidthItem(key = "title") { Title() }
        fullWidthItem(key = "hint") {
            Text(
                modifier = Modifier.padding(horizontal = ROW_PADDING).padding(bottom = 6.dp).wrapContentWidth(Alignment.Start).widthIn(max = HINT_WIDTH),
                text = listOfNotNull(stringResource(Res.string.game_map_hint), if (LocalIsAiEnabled.current) stringResource(Res.string.game_map_hint_ai) else null).joinToString(" "),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        if (digest == null) return@LazyVerticalGrid
        healthSection(problems, isProblem = true, healthExpansion, onFindingSelected, onFindingOwnerSelected)
        healthSection(hints, isProblem = false, healthExpansion, onFindingSelected, onFindingOwnerSelected)
        if (pages.isEmpty() && digest.actorTypes.isEmpty() && digest.managerTypes.isEmpty() && digest.scenes.isEmpty()) {
            fullWidthItem(key = "empty") { Text(modifier = Modifier.padding(horizontal = ROW_PADDING), text = stringResource(Res.string.game_map_empty), style = MaterialTheme.typography.bodySmall) }
        }
        if (pages.isNotEmpty()) {
            fullWidthItem(key = "pages") { SectionTitle(Res.string.game_map_pages) }
            items(pages, key = { "page:${it.name}" }) { page ->
                MapEntry(
                    icon = Res.drawable.ic_page,
                    accent = Accent.SCREENPLAY,
                    name = page.title?.let { stringResource(Res.string.game_map_page_title, page.name, it) } ?: page.name,
                    description = page.summary,
                    details = emptyList(),
                    onClick = { onPageSelected(page.name) },
                )
            }
        }
        typeSection(Res.string.game_map_actor_types, Res.drawable.ic_actor_type, Accent.CAST, digest.actorTypes, references, onTypeSelected)
        typeSection(Res.string.game_map_manager_types, Res.drawable.ic_manager_type, Accent.CREW, digest.managerTypes, references, onTypeSelected)
        if (digest.scenes.isNotEmpty()) {
            fullWidthItem(key = "scenes") { SectionTitle(Res.string.game_map_scenes) }
            items(digest.scenes, key = { "scene:${it.name}" }) { scene ->
                MapEntry(
                    icon = Res.drawable.ic_scene,
                    accent = Accent.SCENE,
                    name = scene.name,
                    description = scene.description,
                    details = listOfNotNull(
                        scene.actorCounts.takeIf { it.isNotEmpty() }?.let { stringResource(Res.string.game_map_places, placedText(it)) },
                    ),
                    onClick = { onSceneSelected(scene.name) },
                )
            }
        }
    }
}

private fun LazyGridScope.typeSection(
    title: StringResource,
    icon: DrawableResource,
    accent: Accent,
    types: List<ProjectDigest.Type>,
    references: Map<RelationSubject, List<ProjectDigest.RelationLine>>,
    onTypeSelected: (String) -> Unit,
) {
    if (types.isEmpty()) return
    fullWidthItem(key = title.key) { SectionTitle(title) }
    items(types, key = { "type:${it.name}" }) { type ->
        MapEntry(
            icon = icon,
            accent = accent,
            name = if (type.folder.isEmpty()) type.name else "${type.folder}/${type.name}",
            description = type.description,
            details = listOfNotNull(type.parent?.let { stringResource(Res.string.game_map_inherits_from, it) }) +
                references[RelationSubject.Type(type.name)].orEmpty().map { line -> stringResource(line.kind.label, line.subjects.map { subjectText(it) }.joinToString(", ")) },
            onClick = { onTypeSelected(type.name) },
        )
    }
}

/**
 * A row of the map across all of its columns, [key] telling it from the others.
 */
internal fun LazyGridScope.fullWidthItem(key: String, content: @Composable () -> Unit) = item(
    key = key,
    span = { GridItemSpan(maxLineSpan) },
) { content() }

@Composable
private fun Title() = Row(
    modifier = Modifier.padding(horizontal = ROW_PADDING).padding(bottom = 4.dp),
    horizontalArrangement = Arrangement.spacedBy(8.dp),
    verticalAlignment = Alignment.CenterVertically,
) {
    AccentIcon(
        icon = Res.drawable.ic_map,
        accent = Accent.EVENT,
        size = 24.dp,
    )
    Text(
        text = stringResource(Res.string.game_map_title),
        style = MaterialTheme.typography.titleMedium,
    )
}

/**
 * The title of a section of the map.
 */
@Composable
private fun SectionTitle(
    title: StringResource,
) = Text(
    modifier = Modifier.padding(horizontal = ROW_PADDING).padding(top = 10.dp, bottom = 2.dp),
    text = stringResource(title),
    style = MaterialTheme.typography.titleSmall,
)

@Composable
private fun MapEntry(
    icon: DrawableResource,
    accent: Accent,
    name: String,
    description: String?,
    details: List<String>,
    onClick: () -> Unit,
) = Row(
    modifier = Modifier.gameMapRow(onClick),
    horizontalArrangement = Arrangement.spacedBy(8.dp),
    verticalAlignment = Alignment.Top,
) {
    AccentIcon(
        icon = icon,
        accent = accent,
        size = 20.dp,
    )
    Column {
        Text(
            text = name,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.Medium,
        )
        Text(
            text = description ?: stringResource(Res.string.game_map_no_description),
            style = MaterialTheme.typography.bodySmall.let { if (description == null) it.copy(fontStyle = FontStyle.Italic) else it },
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        details.forEach { detail ->
            Text(
                text = detail,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

/**
 * A clickable row of the map, as wide as its column.
 */
@Composable
internal fun Modifier.gameMapRow(onClick: () -> Unit): Modifier = fillMaxWidth()
    .clip(MaterialTheme.shapes.small)
    .clickable(onClick = onClick)
    .padding(horizontal = ROW_PADDING, vertical = 6.dp)

private val ROW_PADDING = 8.dp

/**
 * How narrow a column of the map gets before there is one fewer.
 */
private val COLUMN_WIDTH = 280.dp
private val HINT_WIDTH = 640.dp

@Composable
private fun subjectText(subject: RelationSubject) = when (subject) {
    is RelationSubject.Type -> subject.name
    is RelationSubject.Property -> stringResource(Res.string.block_property_of_manager, subject.name, subject.owner)
    is RelationSubject.Scene -> subject.name
    is RelationSubject.Page -> subject.name
    is RelationSubject.Image -> subject.path
    is RelationSubject.Resource -> subject.path
    is RelationSubject.Folder -> subject.path
    is RelationSubject.Timer -> stringResource(Res.string.timer_of_type, subject.name, subject.owner)
    is RelationSubject.Routine -> stringResource(Res.string.routine_of_type, subject.name, subject.owner)
    is RelationSubject.State -> stringResource(Res.string.state_of_type, subject.name, subject.owner)
    is RelationSubject.CustomBlock -> if (subject.owner == KotlinWord.OWNER) subject.name else stringResource(Res.string.custom_block_of_type, subject.name, subject.owner)
    is RelationSubject.CustomEvent -> subject.name
    is RelationSubject.CastMember -> subject.name
    is RelationSubject.Beat -> subject.name
    is RelationSubject.Conversation -> subject.name
}
