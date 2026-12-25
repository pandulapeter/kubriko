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

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.platform.LocalWindowInfo
import com.pandulapeter.kubrikoCreator.commands.CommandExecutor
import com.pandulapeter.kubrikoCreator.commands.Invocation
import com.pandulapeter.kubrikoCreator.commands.Rejection
import com.pandulapeter.kubrikoCreator.commands.myBlocks.AddToMyBlocks
import com.pandulapeter.kubrikoCreator.commands.myBlocks.MyBlockStatus
import com.pandulapeter.kubrikoCreator.commands.myBlocks.myBlockStatusOf
import com.pandulapeter.kubrikoCreator.commands.myBlocks.refreshMyBlocks
import com.pandulapeter.kubrikoCreator.myBlocks.MyBlocks

/**
 * The user's own Blocks, as the type editor offers and changes them.
 *
 * @param statusOf How a shared custom Block of the project differs from the one of [library] it is a copy of.
 * @param addingOf What adding a shared custom Block to them would do.
 * @param change Makes a change, or returns why it can't be made.
 */
internal class MyBlocksAccess(
    val library: MyBlocks,
    val statusOf: (customBlock: String) -> MyBlockStatus?,
    val addingOf: (customBlock: String) -> AddToMyBlocks.Preview,
    val change: (Invocation<*>) -> Rejection?,
)

/**
 * The [MyBlocksAccess] of the open project, or null outside one, where there are none.
 */
internal val LocalMyBlocks = staticCompositionLocalOf<MyBlocksAccess?> { null }

/**
 * The [MyBlocksAccess] of the project of [commands], its library read again whenever the window gets the focus back, since another
 * Kubriko Creator may have changed it.
 */
@Composable
internal fun rememberMyBlocksAccess(commands: CommandExecutor): MyBlocksAccess {
    val isWindowFocused = LocalWindowInfo.current.isWindowFocused
    LaunchedEffect(commands, isWindowFocused) { commands.context.refreshMyBlocks() }
    val library = commands.context.myBlocks.state.collectAsState().value
    return remember(commands, library) {
        MyBlocksAccess(
            library = library,
            statusOf = commands.context::myBlockStatusOf,
            addingOf = { AddToMyBlocks.preview(commands.context, it) },
            change = commands::dispatchIfValid,
        )
    }
}
