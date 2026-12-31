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
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.pandulapeter.kubrikoCreator.commands.PlayTarget
import com.pandulapeter.kubrikoCreator.commands.PlayTargets
import com.pandulapeter.kubrikoCreator.gradle.EntryPoint
import com.pandulapeter.kubrikoCreator.ui.components.ContextAction
import com.pandulapeter.kubrikoCreator.ui.components.RightClickMenu
import com.pandulapeter.kubrikoCreator.ui.components.WithTooltip
import com.pandulapeter.kubrikoCreator.ui.components.rememberMenuAnchor
import com.pandulapeter.kubrikoCreator.ui.components.rememberRightClickMenuState
import com.pandulapeter.kubrikoCreator.workspace.EntryPoints
import kubriko.creator.generated.resources.Res
import kubriko.creator.generated.resources.action_choose_play_target
import kubriko.creator.generated.resources.action_configure_platforms
import kubriko.creator.generated.resources.action_new_ios_simulator
import kubriko.creator.generated.resources.action_play_from_beat
import kubriko.creator.generated.resources.action_set_up_android_emulators
import kubriko.creator.generated.resources.action_show_states
import kubriko.creator.generated.resources.action_show_states_description
import kubriko.creator.generated.resources.ic_android
import kubriko.creator.generated.resources.ic_apple
import kubriko.creator.generated.resources.ic_chevron
import kubriko.creator.generated.resources.ic_desktop
import kubriko.creator.generated.resources.ic_play
import kubriko.creator.generated.resources.ic_settings
import kubriko.creator.generated.resources.ic_web
import kubriko.creator.generated.resources.play_target_android
import kubriko.creator.generated.resources.play_target_desktop
import kubriko.creator.generated.resources.play_target_ios
import kubriko.creator.generated.resources.play_target_web
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource

/**
 * Where Play plays the game: the chosen place, and a menu of every place it can be played now, looked for again each time
 * it opens ([onOpened]), with the way to choose the platforms the game is built for ([onConfigurePlatforms]). Android's and iOS's devices are in menus
 * of their own, ending in the way to set up more emulators or simulators ([onSetUpMore]); only the top level has icons.
 * Which of the project's apps is played on a platform with several of them is chosen there ([entryPoints]).
 * What the game shows of itself as it plays is chosen there too ([statesSetting]), and the game is played from one of its story's
 * [beats] ([onPlayFromBeat]), listed under their storylines where there are several.
 */
@Composable
internal fun PlayTargetMenu(
    targets: PlayTargets,
    onOpened: () -> Unit,
    onChosen: (PlayTarget) -> Unit,
    onConfigurePlatforms: () -> Unit,
    onSetUpMore: (PlayTarget.Kind) -> Unit,
    statesSetting: StatesSetting,
    entryPoints: EntryPoints? = null,
    onEntryPointChosen: (EntryPoint) -> Unit = {},
    beats: Map<String, List<String>> = emptyMap(),
    onPlayFromBeat: (String) -> Unit = {},
    modifier: Modifier = Modifier,
) = Box(modifier) {
    val menu = rememberRightClickMenuState()
    val anchor = rememberMenuAnchor(menu)
    WithTooltip(stringResource(Res.string.action_choose_play_target)) {
        TextButton(
            modifier = anchor.modifier.height(32.dp),
            contentPadding = PaddingValues(start = 8.dp, end = 4.dp),
            onClick = {
                onOpened()
                anchor.open()
            },
        ) {
            Icon(modifier = Modifier.size(16.dp), painter = painterResource(iconOf(targets.chosen.kind)), contentDescription = null)
            Text(
                modifier = Modifier.weight(1f, fill = false).padding(start = 6.dp),
                text = playTargetText(targets.chosen),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Icon(modifier = Modifier.size(16.dp), painter = painterResource(Res.drawable.ic_chevron), contentDescription = null)
        }
    }
    RightClickMenu(
        state = menu,
        actions = PlayTargetMenuEntry.of(targets).map { entry ->
            when (entry) {
                is PlayTargetMenuEntry.Place -> ContextAction(
                    label = playTargetText(entry.target),
                    icon = iconOf(entry.target.kind),
                    isCurrent = entry.target == targets.chosen,
                    identity = entry.target.id,
                ) { onChosen(entry.target) }
                is PlayTargetMenuEntry.Group -> ContextAction(
                    label = kindText(entry.kind),
                    icon = iconOf(entry.kind),
                    isCurrent = targets.chosen in entry.targets,
                    children = entry.targets.map { target ->
                        ContextAction(label = playTargetText(target), isCurrent = target == targets.chosen, identity = target.id) { onChosen(target) }
                    } + ContextAction(label = setUpText(entry.kind), isSeparated = entry.targets.isNotEmpty()) { onSetUpMore(entry.kind) },
                )
            }
        } + listOfNotNull(entryPointAction(entryPoints, targets.configured, onEntryPointChosen)) +
            ContextAction(label = stringResource(Res.string.action_configure_platforms), icon = Res.drawable.ic_settings, isSeparated = true, onClick = onConfigurePlatforms) +
            ContextAction(
                label = stringResource(Res.string.action_show_states),
                description = stringResource(Res.string.action_show_states_description),
                isChecked = statesSetting.isShown,
                isSeparated = true,
            ) { statesSetting.onShownChange(!statesSetting.isShown) } +
            listOfNotNull(
                ContextAction(
                    label = stringResource(Res.string.action_play_from_beat),
                    icon = Res.drawable.ic_play,
                    children = beatActions(beats, onPlayFromBeat),
                ).takeIf { beats.isNotEmpty() },
            ),
    )
}

private fun beatActions(beats: Map<String, List<String>>, onPlayFromBeat: (String) -> Unit): List<ContextAction> {
    fun actionsOf(names: List<String>) = names.map { beat -> ContextAction(label = beat) { onPlayFromBeat(beat) } }
    return beats.values.singleOrNull()?.let(::actionsOf) ?: beats.map { (storyline, names) -> ContextAction(label = storyline, children = actionsOf(names)) }
}

/**
 * How the menu names [target]: by what it calls itself, or by its kind.
 */
@Composable
private fun playTargetText(target: PlayTarget) = target.name ?: kindText(target.kind)

@Composable
internal fun kindText(kind: PlayTarget.Kind) = when (kind) {
    PlayTarget.Kind.DESKTOP -> stringResource(Res.string.play_target_desktop)
    PlayTarget.Kind.WEB -> stringResource(Res.string.play_target_web)
    PlayTarget.Kind.ANDROID -> stringResource(Res.string.play_target_android)
    PlayTarget.Kind.IOS -> stringResource(Res.string.play_target_ios)
}

@Composable
private fun setUpText(kind: PlayTarget.Kind) = stringResource(if (kind == PlayTarget.Kind.IOS) Res.string.action_new_ios_simulator else Res.string.action_set_up_android_emulators)

internal fun iconOf(kind: PlayTarget.Kind) = when (kind) {
    PlayTarget.Kind.DESKTOP -> Res.drawable.ic_desktop
    PlayTarget.Kind.WEB -> Res.drawable.ic_web
    PlayTarget.Kind.ANDROID -> Res.drawable.ic_android
    PlayTarget.Kind.IOS -> Res.drawable.ic_apple
}
