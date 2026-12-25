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
import com.pandulapeter.kubrikoCreator.commands.PlayTarget
import com.pandulapeter.kubrikoCreator.gradle.EntryPoint
import com.pandulapeter.kubrikoCreator.ui.components.ContextAction
import com.pandulapeter.kubrikoCreator.workspace.EntryPoints
import kubriko.creator.generated.resources.Res
import kubriko.creator.generated.resources.action_choose_entry_point
import kubriko.creator.generated.resources.entry_point_variant
import kubriko.creator.generated.resources.ic_module
import org.jetbrains.compose.resources.stringResource

/**
 * The menu of which of the project's apps is played on each of the platforms among [playable] it has several for (a demo
 * beside the game, or the flavors of an Android app), or null if there is no such choice. The desktop's is chosen beside Play
 * ([GameModuleMenu]), since the Scene editor follows it.
 */
@Composable
internal fun entryPointAction(entryPoints: EntryPoints?, playable: Set<PlayTarget.Kind>, onChosen: (EntryPoint) -> Unit): ContextAction? {
    val choices = entryPoints?.available.orEmpty()
        .groupBy { it.kind.playedOn }
        .filter { (kind, ofKind) -> kind != PlayTarget.Kind.DESKTOP && kind in playable && ofKind.size > 1 }
        .mapValues { (_, ofKind) ->
            ofKind.map { entryPoint ->
                ContextAction(label = entryPointName(entryPoint, ofKind), isCurrent = entryPoint == entryPoints?.chosen?.get(entryPoint.kind), identity = entryPoint.id) { onChosen(entryPoint) }
            }
        }
    if (choices.isEmpty()) return null
    return ContextAction(
        label = stringResource(Res.string.action_choose_entry_point),
        icon = Res.drawable.ic_module,
        isSeparated = true,
        children = choices.map { (kind, actions) -> ContextAction(label = kindText(kind), icon = iconOf(kind), children = actions) },
    )
}

/**
 * How [entryPoint] is told from the others [ofKind]: by the name the user gave it in IntelliJ, or else by its module, with its flavor if it has any, or by the name of its scheme,
 * which is what an iOS app goes by in Xcode, with its module where another has a scheme of that name.
 */
@Composable
internal fun entryPointName(entryPoint: EntryPoint, ofKind: List<EntryPoint> = emptyList()): String {
    entryPoint.name?.let { return it }
    val module = gradleModuleName(entryPoint.modulePath)
    val variant = entryPoint.variant ?: return module
    return when {
        entryPoint.kind != EntryPoint.Kind.IOS -> stringResource(Res.string.entry_point_variant, module, variant)
        ofKind.count { it.variant == variant } > 1 -> stringResource(Res.string.entry_point_variant, variant, module)
        else -> variant
    }
}

internal val EntryPoint.Kind.playedOn
    get() = when (this) {
        EntryPoint.Kind.DESKTOP -> PlayTarget.Kind.DESKTOP
        EntryPoint.Kind.WEB -> PlayTarget.Kind.WEB
        EntryPoint.Kind.ANDROID -> PlayTarget.Kind.ANDROID
        EntryPoint.Kind.IOS -> PlayTarget.Kind.IOS
    }
